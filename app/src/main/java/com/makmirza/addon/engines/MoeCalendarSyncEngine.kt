package com.makmirza.addon.engines

import android.content.Context
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SyncedSchoolEvent(
    val titleEn: String,
    val titleAr: String,
    val region: String, // "WESTERN", "GENERAL", or "BOTH"
    val startIso: String,
    val endIso: String
)

data class MoeSyncResult(
    val success: Boolean,
    val count: Int,
    val sourceLabelEn: String,
    val sourceLabelAr: String
)

object MoeCalendarSyncEngine {
    private val OFFICIAL_URLS = listOf(
        "https://www.rcjy.edu.sa/ar/general-education-calendar/" to "Official RCJY/MOE",
        "https://www.moe.gov.sa/ar/education/general-education/Pages/AcademicCalendar.aspx" to "Official MOE"
    )

    private val HOLIDAY_KEYWORDS = listOf(
        "إجازة", "عيد", "التأسيس", "الوطني", "الخريف", "منتصف",
        "نهاية العام", "مطولة", "بداية العام", "الشتاء", "الربيع"
    )
    private val EXCLUDE_KEYWORDS = listOf(
        "المشرفين", "الهيئة الإدارية", "عودة المعلمين", "اختبارات الدور", "تسجيل المستجدين"
    )

    private val GREG_MONTHS_AR = mapOf(
        "يناير" to 1, "فبراير" to 2, "مارس" to 3, "أبريل" to 4, "ابريل" to 4,
        "مايو" to 5, "يونيو" to 6, "يوليو" to 7, "أغسطس" to 8, "اغسطس" to 8,
        "سبتمبر" to 9, "أكتوبر" to 10, "اكتوبر" to 10, "نوفمبر" to 11, "ديسمبر" to 12
    )
    private val HIJRI_MONTHS_AR = mapOf(
        "محرم" to 1, "صفر" to 2, "ربيع الأول" to 3, "ربيع الاول" to 3,
        "ربيع الآخر" to 4, "ربيع الاخر" to 4, "ربيع الثاني" to 4,
        "جمادى الأولى" to 5, "جمادى الاولى" to 5, "جمادى الآخرة" to 6, "جمادى الاخرة" to 6, "جمادى الثانية" to 6,
        "رجب" to 7, "شعبان" to 8, "رمضان" to 9, "شوال" to 10,
        "ذو القعدة" to 11, "ذي القعدة" to 11, "ذو الحجة" to 12, "ذي الحجة" to 12
    )

    suspend fun sync(context: Context, backupJsonUrl: String): MoeSyncResult = withContext(Dispatchers.IO) {
        val today = LocalDate.now()

        // Tier 1: Direct Official Saudi Education Portals
        for ((url, label) in OFFICIAL_URLS) {
            val html = fetchUrl(url) ?: continue
            val parsed = parseOfficialHtml(html, today)
            if (parsed.size >= 3) {
                val json = serializeEvents(parsed)
                AddonPrefsRepository.saveSyncedSchoolCalendar(context, json, label, System.currentTimeMillis())
                WidgetRefreshWorker.refreshAllWidgets(context)
                return@withContext MoeSyncResult(true, parsed.size, label, "المصدر الرسمي ($label)")
            }
        }

        // Tier 2: GitHub Backup school_calendar.json
        if (backupJsonUrl.isNotBlank()) {
            val rawJson = fetchUrl(backupJsonUrl.trim())
            if (rawJson != null) {
                val parsed = parseBackupJson(rawJson, today)
                if (parsed.size >= 3) {
                    val json = serializeEvents(parsed)
                    AddonPrefsRepository.saveSyncedSchoolCalendar(context, json, "Cloud JSON", System.currentTimeMillis())
                    WidgetRefreshWorker.refreshAllWidgets(context)
                    return@withContext MoeSyncResult(true, parsed.size, "Cloud JSON Backup", "ملف السحابة الاحتياطي")
                }
            }
        }

        // Tier 3: Zero-Destruction Guard (keep existing local/built-in calendar intact)
        MoeSyncResult(
            success = false,
            count = 0,
            sourceLabelEn = "Official portals unreachable — kept current calendar",
            sourceLabelAr = "تعذّر التحديث من المصدر — تم الإبقاء على التقويم الحالي"
        )
    }

    private fun fetchUrl(urlStr: String): String? {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                setRequestProperty("Accept-Language", "ar-SA,ar;q=0.9,en-US;q=0.8")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            body
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseOfficialHtml(html: String, today: LocalDate): List<SyncedSchoolEvent> {
        val cleaned = normalizeDigits(html)
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("\r", " ")
            .replace("\n", " ")

        val results = ArrayList<SyncedSchoolEvent>()
        val tableRegex = Regex("""<table\b[^>]*>(.*?)</table>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val trRegex = Regex("""<tr\b[^>]*>(.*?)</tr>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val tdRegex = Regex("""<t[dh]\b[^>]*>(.*?)</t[dh]>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val tagRegex = Regex("""<[^>]+>""")

        val tables = tableRegex.findAll(cleaned).toList()
        for (tblMatch in tables) {
            val prefixStart = (tblMatch.range.first - 600).coerceAtLeast(0)
            val contextHeader = tagRegex.replace(cleaned.substring(prefixStart, tblMatch.range.first), " ")
            val region = when {
                contextHeader.contains("مكة") || contextHeader.contains("جدة") || contextHeader.contains("الطائف") || contextHeader.contains("الغربية") -> "WESTERN"
                tables.size >= 2 -> "GENERAL"
                else -> "BOTH"
            }

            for (row in trRegex.findAll(tblMatch.groupValues[1])) {
                val cells = tdRegex.findAll(row.groupValues[1]).map {
                    tagRegex.replace(it.groupValues[1], " ").replace(Regex("""\s+"""), " ").trim()
                }.filter { it.isNotBlank() }.toList()
                if (cells.isEmpty()) continue

                val joined = cells.joinToString(" | ")
                if (HOLIDAY_KEYWORDS.none { joined.contains(it) }) continue
                if (EXCLUDE_KEYWORDS.any { joined.contains(it) }) continue

                val dates = extractDates(joined).filter { it.year in 2026..2035 }.sorted()
                if (dates.isEmpty()) continue

                val start = dates.first()
                val end = dates.last().let { last ->
                    if (ChronoUnit.DAYS.between(start, last) in 0..90) last else start
                }
                if (end.isBefore(today.minusDays(14))) continue

                val titleAr = cells.firstOrNull { c -> HOLIDAY_KEYWORDS.any { c.contains(it) } }?.take(64) ?: continue
                results.add(
                    SyncedSchoolEvent(
                        titleEn = translateCommonTitle(titleAr),
                        titleAr = titleAr,
                        region = region,
                        startIso = start.toString(),
                        endIso = end.toString()
                    )
                )
            }
        }
        return results.distinctBy { "${it.region}_${it.startIso}_${it.titleAr}" }
    }

    private fun extractDates(text: String): List<LocalDate> {
        val found = ArrayList<LocalDate>()

        // 1. YYYY/MM/DD or YYYY-MM-DD (Gregorian 2025-2035 or Hijri 1445-1460)
        val ymd = Regex("""\b(\d{4})[-/](\d{1,2})[-/](\d{1,2})\b""")
        for (m in ymd.findAll(text)) {
            parseNumericDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let { found.add(it) }
        }

        // 2. DD/MM/YYYY or DD-MM-YYYY
        val dmy = Regex("""\b(\d{1,2})[-/](\d{1,2})[-/](\d{4})\b""")
        for (m in dmy.findAll(text)) {
            parseNumericDate(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())?.let { found.add(it) }
        }

        // 3. Arabic Named Months (Gregorian or Hijri)
        for ((name, mNum) in GREG_MONTHS_AR) {
            val rx = Regex("""\b(\d{1,2})\s+$name\s+(\d{4})\b""")
            for (m in rx.findAll(text)) {
                parseNumericDate(m.groupValues[2].toInt(), mNum, m.groupValues[1].toInt())?.let { found.add(it) }
            }
        }
        for ((name, mNum) in HIJRI_MONTHS_AR) {
            val rx = Regex("""\b(\d{1,2})\s+$name\s+(\d{4})\b""")
            for (m in rx.findAll(text)) {
                parseNumericDate(m.groupValues[2].toInt(), mNum, m.groupValues[1].toInt())?.let { found.add(it) }
            }
        }
        return found.distinct()
    }

    private fun parseNumericDate(year: Int, month: Int, day: Int): LocalDate? {
        if (month !in 1..12 || day !in 1..31) return null
        return try {
            when (year) {
                in 2025..2035 -> LocalDate.of(year, month, day)
                in 1446..1460 -> HijriDateEngine.hijriToGregorian(year, month, day, 0)
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun translateCommonTitle(ar: String): String = when {
        ar.contains("عيد الفطر") -> "Eid Al-Fitr School Break"
        ar.contains("عيد الأضحى") || ar.contains("الأضحى") -> "Eid Al-Adha School Break"
        ar.contains("التأسيس") -> "Saudi Founding Day Break"
        ar.contains("اليوم الوطني") -> "Saudi National Day Break"
        ar.contains("منتصف") -> "Mid-Year School Break"
        ar.contains("الخريف") -> "Autumn School Break"
        ar.contains("نهاية العام") -> "End of Academic Year Break"
        ar.contains("بداية العام") -> "New Academic Year Begins"
        ar.contains("مطولة") || ar.contains("إضافية") -> "Extended Weekend Break"
        else -> ar
    }

    private fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun parseBackupJson(raw: String, today: LocalDate): List<SyncedSchoolEvent> {
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("events") ?: return emptyList()
            val list = ArrayList<SyncedSchoolEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val startStr = o.optString("start", o.optString("startIso", ""))
                val endStr = o.optString("end", o.optString("endIso", startStr))
                val endDate = try { LocalDate.parse(endStr) } catch (_: Throwable) { continue }
                if (endDate.isBefore(today.minusDays(14))) continue
                val tAr = o.optString("titleAr", "")
                val tEn = o.optString("titleEn", tAr)
                if (tAr.isBlank() && tEn.isBlank()) continue
                list.add(
                    SyncedSchoolEvent(
                        titleEn = tEn.ifBlank { tAr },
                        titleAr = tAr.ifBlank { tEn },
                        region = o.optString("region", "BOTH").uppercase(),
                        startIso = startStr,
                        endIso = endStr
                    )
                )
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun serializeEvents(events: List<SyncedSchoolEvent>): String {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(JSONObject().apply {
                put("titleEn", e.titleEn)
                put("titleAr", e.titleAr)
                put("region", e.region)
                put("startIso", e.startIso)
                put("endIso", e.endIso)
            })
        }
        return arr.toString()
    }

    fun parseCachedEvents(json: String): List<SyncedSchoolEvent> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = ArrayList<SyncedSchoolEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    SyncedSchoolEvent(
                        titleEn = o.optString("titleEn", ""),
                        titleAr = o.optString("titleAr", ""),
                        region = o.optString("region", "BOTH"),
                        startIso = o.optString("startIso", ""),
                        endIso = o.optString("endIso", "")
                    )
                )
            }
            list.filter { it.startIso.length == 10 && it.endIso.length == 10 }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
