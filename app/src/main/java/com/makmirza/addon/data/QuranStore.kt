package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.ceil

private val Context.quranDataStore by preferencesDataStore(name = "makmirza_quran_prefs")

data class KhatmahSlot(
    val slotNumber: Int = 1,
    val surahNum: Int = 1,
    val ayahNum: Int = 1,
    val currentPage: Int = 1,
    val targetDays: Int = 30,
    val startEpochDay: Long = LocalDate.now().toEpochDay(),
    val qiraahId: String = "hafs_asim",
    val completedCount: Int = 0
) {
    fun surah(): SurahInfo = QuranCatalog.surah(surahNum)
    fun qiraah(): QiraahRiwayah = QuranCatalog.qiraahById(qiraahId)
    fun juz(): Int = QuranCatalog.juzForPage(currentPage)
    fun progressFraction(): Float = (currentPage.toFloat() / QuranCatalog.TOTAL_PAGES.toFloat()).coerceIn(0f, 1f)
    fun remainingPages(): Int = (QuranCatalog.TOTAL_PAGES - currentPage).coerceAtLeast(0)

    fun daysLeft(): Int {
        val elapsed = (LocalDate.now().toEpochDay() - startEpochDay).toInt().coerceAtLeast(0)
        return (targetDays - elapsed).coerceAtLeast(1)
    }

    fun pagesPerDay(): Int =
        if (remainingPages() <= 0) 0 else ceil(remainingPages().toDouble() / daysLeft().toDouble()).toInt().coerceAtLeast(1)

    fun pagesPerReminder(): Int =
        if (pagesPerDay() <= 0) 0 else ceil(pagesPerDay().toDouble() / 4.0).toInt().coerceAtLeast(1)
}

data class HifzLogEntry(
    val fromSurah: Int,
    val fromAyah: Int,
    val toSurah: Int,
    val toAyah: Int,
    val dateStr: String,
    val pages: Float
)

data class HifzState(
    val fromSurah: Int = 78, // Surah An-Naba default
    val fromAyah: Int = 1,
    val toSurah: Int = 78,
    val toAyah: Int = 10,
    val repeatCount: Int = 0,
    val step1NewDone: Boolean = false,
    val step2LinkDone: Boolean = false,
    val step3ReviewDone: Boolean = false,
    val totalPagesMemorized: Float = 0f,
    val logs: List<HifzLogEntry> = emptyList()
)

data class QuranState(
    val activeKhatmahSlot: Int = 1,
    val khatmah1: KhatmahSlot = KhatmahSlot(slotNumber = 1),
    val khatmah2: KhatmahSlot = KhatmahSlot(slotNumber = 2, targetDays = 60, qiraahId = "warsh_nafi"),
    val remindersEnabled: Boolean = false,
    val reminderMinutes: List<Int> = listOf(360, 780, 990, 1260), // 06:00, 13:00, 16:30, 21:00
    val hifz: HifzState = HifzState()
) {
    fun activeKhatmah(): KhatmahSlot = if (activeKhatmahSlot == 2) khatmah2 else khatmah1
    fun slot(num: Int): KhatmahSlot = if (num == 2) khatmah2 else khatmah1
}

object QuranStore {
    private val KEY_ACTIVE_SLOT = intPreferencesKey("quran_active_slot")
    private val KEY_K1_JSON = stringPreferencesKey("quran_khatmah_1")
    private val KEY_K2_JSON = stringPreferencesKey("quran_khatmah_2")
    private val KEY_REM_ENABLED = booleanPreferencesKey("quran_rem_enabled")
    private val KEY_REM_TIMES = stringPreferencesKey("quran_rem_times")
    private val KEY_HIFZ_JSON = stringPreferencesKey("quran_hifz_json")

    fun flow(context: Context): Flow<QuranState> = context.quranDataStore.data.map { p ->
        val k1 = parseSlot(p[KEY_K1_JSON] ?: "", 1, 30, "hafs_asim")
        val k2 = parseSlot(p[KEY_K2_JSON] ?: "", 2, 60, "hafs_asim")
        val remTimes = parseRemTimes(p[KEY_REM_TIMES] ?: "")
        val hifz = parseHifz(p[KEY_HIFZ_JSON] ?: "")
        QuranState(
            activeKhatmahSlot = if (p[KEY_ACTIVE_SLOT] == 2) 2 else 1,
            khatmah1 = k1,
            khatmah2 = k2,
            remindersEnabled = p[KEY_REM_ENABLED] ?: false,
            reminderMinutes = remTimes,
            hifz = hifz
        )
    }

    suspend fun getSnapshot(context: Context): QuranState = flow(context).first()

    suspend fun setActiveSlot(context: Context, slotNum: Int) {
        context.quranDataStore.edit { it[KEY_ACTIVE_SLOT] = if (slotNum == 2) 2 else 1 }
    }

    suspend fun toggleActiveSlot(context: Context) {
        context.quranDataStore.edit { p ->
            p[KEY_ACTIVE_SLOT] = if (p[KEY_ACTIVE_SLOT] == 2) 1 else 2
        }
    }

    suspend fun updateKhatmahPosition(context: Context, slotNum: Int, surahNum: Int, ayahNum: Int) {
        val s = QuranCatalog.surah(surahNum)
        val safeAyah = ayahNum.coerceIn(1, s.ayahCount)
        val page = QuranCatalog.estimatePage(s.number, safeAyah)
        updateSlot(context, slotNum) { it.copy(surahNum = s.number, ayahNum = safeAyah, currentPage = page) }
    }

    suspend fun advancePages(context: Context, slotNum: Int, deltaPages: Int) {
        updateSlot(context, slotNum) { cur ->
            val nextRaw = cur.currentPage + deltaPages
            if (nextRaw > QuranCatalog.TOTAL_PAGES) {
                cur.copy(
                    surahNum = 1,
                    ayahNum = 1,
                    currentPage = 1,
                    startEpochDay = LocalDate.now().toEpochDay(),
                    completedCount = cur.completedCount + 1
                )
            } else {
                val safePage = nextRaw.coerceIn(1, QuranCatalog.TOTAL_PAGES)
                val (sNum, aNum) = QuranCatalog.surahAyahForPage(safePage)
                cur.copy(surahNum = sNum, ayahNum = aNum, currentPage = safePage)
            }
        }
        if (deltaPages > 0) ActivityStatsStore.recordQuranPages(context, deltaPages)
    }

    suspend fun setKhatmahDays(context: Context, slotNum: Int, days: Int) {
        val safeDays = days.coerceIn(3, 365)
        updateSlot(context, slotNum) { it.copy(targetDays = safeDays, startEpochDay = LocalDate.now().toEpochDay()) }
    }

    suspend fun setKhatmahQiraah(context: Context, slotNum: Int, qiraahId: String) {
        updateSlot(context, slotNum) { it.copy(qiraahId = qiraahId) }
    }

    suspend fun setRemindersEnabled(context: Context, enabled: Boolean) {
        context.quranDataStore.edit { it[KEY_REM_ENABLED] = enabled }
    }

    suspend fun setReminderTimes(context: Context, minsList: List<Int>) {
        if (minsList.size != 4) return
        context.quranDataStore.edit { p ->
            p[KEY_REM_TIMES] = minsList.map { ((it % 1440) + 1440) % 1440 }.joinToString(",")
        }
    }

    suspend fun updateHifz(context: Context, transform: (HifzState) -> HifzState) {
        context.quranDataStore.edit { p ->
            val cur = parseHifz(p[KEY_HIFZ_JSON] ?: "")
            p[KEY_HIFZ_JSON] = serializeHifz(transform(cur))
        }
    }

    suspend fun completeHifzLesson(context: Context) {
        var loggedPages = 0f
        updateHifz(context) { cur ->
            val pages = QuranCatalog.estimateRangePages(cur.fromSurah, cur.fromAyah, cur.toSurah, cur.toAyah)
            loggedPages = pages
            val entry = HifzLogEntry(
                fromSurah = cur.fromSurah,
                fromAyah = cur.fromAyah,
                toSurah = cur.toSurah,
                toAyah = cur.toAyah,
                dateStr = LocalDate.now().toString(),
                pages = pages
            )
            // Auto-advance next lesson right after To Surah:To Ayah
            val toS = QuranCatalog.surah(cur.toSurah)
            val (nextFromS, nextFromA) = if (cur.toAyah < toS.ayahCount) {
                cur.toSurah to (cur.toAyah + 1)
            } else if (cur.toSurah < 114) {
                (cur.toSurah + 1) to 1
            } else {
                1 to 1
            }
            val nextSInfo = QuranCatalog.surah(nextFromS)
            val nextToA = (nextFromA + 4).coerceAtMost(nextSInfo.ayahCount)

            cur.copy(
                fromSurah = nextFromS,
                fromAyah = nextFromA,
                toSurah = nextFromS,
                toAyah = nextToA,
                repeatCount = 0,
                step1NewDone = false,
                step2LinkDone = false,
                step3ReviewDone = false,
                totalPagesMemorized = cur.totalPagesMemorized + pages,
                logs = (listOf(entry) + cur.logs).take(30)
            )
        }
        if (loggedPages > 0f) ActivityStatsStore.recordHifz(context, loggedPages)
    }

    suspend fun exportJson(context: Context): JSONObject {
        val p = context.quranDataStore.data.first()
        return JSONObject().apply {
            put("activeSlot", p[KEY_ACTIVE_SLOT] ?: 1)
            put("k1", p[KEY_K1_JSON] ?: "")
            put("k2", p[KEY_K2_JSON] ?: "")
            put("remEnabled", p[KEY_REM_ENABLED] ?: false)
            put("remTimes", p[KEY_REM_TIMES] ?: "")
            put("hifz", p[KEY_HIFZ_JSON] ?: "")
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        context.quranDataStore.edit { p ->
            if (obj.has("activeSlot")) p[KEY_ACTIVE_SLOT] = obj.optInt("activeSlot", 1)
            obj.optString("k1", "").takeIf { it.isNotBlank() }?.let { p[KEY_K1_JSON] = it }
            obj.optString("k2", "").takeIf { it.isNotBlank() }?.let { p[KEY_K2_JSON] = it }
            if (obj.has("remEnabled")) p[KEY_REM_ENABLED] = obj.optBoolean("remEnabled", false)
            obj.optString("remTimes", "").takeIf { it.isNotBlank() }?.let { p[KEY_REM_TIMES] = it }
            obj.optString("hifz", "").takeIf { it.isNotBlank() }?.let { p[KEY_HIFZ_JSON] = it }
        }
    }

    private suspend fun updateSlot(context: Context, slotNum: Int, transform: (KhatmahSlot) -> KhatmahSlot) {
        val key = if (slotNum == 2) KEY_K2_JSON else KEY_K1_JSON
        val defDays = if (slotNum == 2) 60 else 30
        context.quranDataStore.edit { p ->
            val cur = parseSlot(p[key] ?: "", slotNum, defDays, "hafs_asim")
            p[key] = serializeSlot(transform(cur))
        }
    }

    private fun serializeSlot(s: KhatmahSlot): String = JSONObject().apply {
        put("surah", s.surahNum)
        put("ayah", s.ayahNum)
        put("page", s.currentPage)
        put("days", s.targetDays)
        put("startDay", s.startEpochDay)
        put("qiraah", s.qiraahId)
        put("completed", s.completedCount)
    }.toString()

    private fun parseSlot(json: String, slotNum: Int, defDays: Int, defQiraah: String): KhatmahSlot {
        if (json.isBlank()) return KhatmahSlot(slotNumber = slotNum, targetDays = defDays, qiraahId = defQiraah)
        return try {
            val o = JSONObject(json)
            KhatmahSlot(
                slotNumber = slotNum,
                surahNum = o.optInt("surah", 1).coerceIn(1, 114),
                ayahNum = o.optInt("ayah", 1).coerceAtLeast(1),
                currentPage = o.optInt("page", 1).coerceIn(1, QuranCatalog.TOTAL_PAGES),
                targetDays = o.optInt("days", defDays).coerceIn(3, 365),
                startEpochDay = o.optLong("startDay", LocalDate.now().toEpochDay()),
                qiraahId = o.optString("qiraah", defQiraah),
                completedCount = o.optInt("completed", 0).coerceAtLeast(0)
            )
        } catch (_: Throwable) {
            KhatmahSlot(slotNumber = slotNum, targetDays = defDays, qiraahId = defQiraah)
        }
    }

    private fun parseRemTimes(raw: String): List<Int> {
        val parts = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
        return if (parts.size == 4) parts else listOf(360, 780, 990, 1260)
    }

    private fun serializeHifz(h: HifzState): String = JSONObject().apply {
        put("fs", h.fromSurah); put("fa", h.fromAyah)
        put("ts", h.toSurah); put("ta", h.toAyah)
        put("rep", h.repeatCount)
        put("s1", h.step1NewDone); put("s2", h.step2LinkDone); put("s3", h.step3ReviewDone)
        put("tot", h.totalPagesMemorized.toDouble())
        val arr = JSONArray()
        h.logs.forEach { l ->
            arr.put(JSONObject().apply {
                put("fs", l.fromSurah); put("fa", l.fromAyah)
                put("ts", l.toSurah); put("ta", l.toAyah)
                put("d", l.dateStr); put("p", l.pages.toDouble())
            })
        }
        put("logs", arr)
    }.toString()

    private fun parseHifz(json: String): HifzState {
        if (json.isBlank()) return HifzState()
        return try {
            val o = JSONObject(json)
            val arr = o.optJSONArray("logs") ?: JSONArray()
            val logs = ArrayList<HifzLogEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val lo = arr.getJSONObject(i)
                logs.add(
                    HifzLogEntry(
                        fromSurah = lo.optInt("fs", 78).coerceIn(1, 114),
                        fromAyah = lo.optInt("fa", 1).coerceAtLeast(1),
                        toSurah = lo.optInt("ts", 78).coerceIn(1, 114),
                        toAyah = lo.optInt("ta", 1).coerceAtLeast(1),
                        dateStr = lo.optString("d", ""),
                        pages = lo.optDouble("p", 0.5).toFloat()
                    )
                )
            }
            HifzState(
                fromSurah = o.optInt("fs", 78).coerceIn(1, 114),
                fromAyah = o.optInt("fa", 1).coerceAtLeast(1),
                toSurah = o.optInt("ts", 78).coerceIn(1, 114),
                toAyah = o.optInt("ta", 10).coerceAtLeast(1),
                repeatCount = o.optInt("rep", 0).coerceAtLeast(0),
                step1NewDone = o.optBoolean("s1", false),
                step2LinkDone = o.optBoolean("s2", false),
                step3ReviewDone = o.optBoolean("s3", false),
                totalPagesMemorized = o.optDouble("tot", 0.0).toFloat(),
                logs = logs
            )
        } catch (_: Throwable) {
            HifzState()
        }
    }
}
