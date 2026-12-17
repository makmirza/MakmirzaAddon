package com.makmirza.addon.engines

import com.makmirza.addon.data.AddonSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class HolidayCategory { SCHOOL, GOVERNMENT, ISLAMIC, CUSTOM }

data class ScheduledHolidayItem(
    val id: String,
    val category: HolidayCategory,
    val badge: String,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val daysRemaining: Long,
    val formattedDate: String,
    val formattedHijri: String,
    val isOngoing: Boolean,
    val pinnedPod: Int = -1
)

private data class FixedEvent(
    val titleEn: String,
    val titleAr: String,
    val category: HolidayCategory,
    val year: Int,
    val month: Int,
    val day: Int,
    val endYear: Int = year,
    val endMonth: Int = month,
    val endDay: Int = day
)

private data class HijriOccasionDef(
    val titleEn: String,
    val titleAr: String,
    val hMonth: Int,
    val hDay: Int,
    val durationDays: Int = 1
)

data class PodDisplayInfo(
    val badge: String,
    val title: String,
    val daysRemaining: Long,
    val progressFraction: Float,
    val formattedDate: String,
    val isOngoing: Boolean
)

object HolidayEngine {

    // Built-in 1448H-1449H (2026-2028) Gharbiah / Western Region (Makkah, Jeddah, Madinah, Taif)
    private val gharbiahSchoolEvents = listOf(
        FixedEvent("Extended Weekend (Gharbiah)", "إجازة نهاية أسبوع مطولة", HolidayCategory.SCHOOL, 2026, 10, 25),
        FixedEvent("Autumn Break (9d)", "إجازة الخريف", HolidayCategory.SCHOOL, 2026, 11, 20, 2026, 11, 28),
        FixedEvent("Mid-Year Break (1448H)", "إجازة منتصف العام الدراسي", HolidayCategory.SCHOOL, 2027, 1, 8, 2027, 1, 16),
        FixedEvent("Founding Day School Break", "إجازة يوم التأسيس", HolidayCategory.SCHOOL, 2027, 2, 19, 2027, 2, 22),
        FixedEvent("Eid Al-Fitr School Break", "إجازة عيد الفطر المبارك", HolidayCategory.SCHOOL, 2027, 2, 26, 2027, 3, 13),
        FixedEvent("Eid Al-Adha Break (Gharbiah 23d)", "إجازة عيد الأضحى (الغربية ٢٣ يوماً)", HolidayCategory.SCHOOL, 2027, 4, 30, 2027, 5, 22),
        FixedEvent("Summer Break (Gharbiah)", "إجازة نهاية العام الدراسي", HolidayCategory.SCHOOL, 2027, 7, 1, 2027, 8, 28),
        FixedEvent("1449H School Year Begins (Gharbiah)", "بداية العام الدراسي ١٤٤٩هـ (الغربية)", HolidayCategory.SCHOOL, 2027, 8, 29),
        FixedEvent("Saudi National Day 97 Break", "إجازة اليوم الوطني ٩٧", HolidayCategory.SCHOOL, 2027, 9, 23, 2027, 9, 25),
        FixedEvent("1449H End of Academic Year", "إجازة نهاية العام الدراسي ١٤٤٩هـ", HolidayCategory.SCHOOL, 2028, 6, 22, 2028, 8, 20)
    )

    // Built-in 1448H-1449H (2026-2028) Whole Saudi Arabia (Rest of KSA)
    private val wholeSaudiSchoolEvents = listOf(
        FixedEvent("Autumn Break + Extra Day (10d)", "إجازة الخريف والإجازة الإضافية", HolidayCategory.SCHOOL, 2026, 11, 20, 2026, 11, 29),
        FixedEvent("Extended Day + Mid-Year Break", "إجازة إضافية ومنتصف العام", HolidayCategory.SCHOOL, 2027, 1, 7, 2027, 1, 16),
        FixedEvent("Founding Day School Break", "إجازة يوم التأسيس", HolidayCategory.SCHOOL, 2027, 2, 19, 2027, 2, 22),
        FixedEvent("Eid Al-Fitr School Break", "إجازة عيد الفطر المبارك", HolidayCategory.SCHOOL, 2027, 2, 26, 2027, 3, 13),
        FixedEvent("Extended Weekend (3d)", "إجازة نهاية أسبوع مطولة", HolidayCategory.SCHOOL, 2027, 4, 9, 2027, 4, 11),
        FixedEvent("Eid Al-Adha School Break (16d)", "إجازة عيد الأضحى المبارك", HolidayCategory.SCHOOL, 2027, 5, 7, 2027, 5, 22),
        FixedEvent("Summer Break (1448H)", "إجازة نهاية العام الدراسي", HolidayCategory.SCHOOL, 2027, 6, 24, 2027, 8, 21),
        FixedEvent("1449H School Year Begins", "بداية العام الدراسي ١٤٤٩هـ", HolidayCategory.SCHOOL, 2027, 8, 22),
        FixedEvent("Saudi National Day 97 Break", "إجازة اليوم الوطني ٩٧", HolidayCategory.SCHOOL, 2027, 9, 23, 2027, 9, 25),
        FixedEvent("1449H End of Academic Year", "إجازة نهاية العام الدراسي ١٤٤٩هـ", HolidayCategory.SCHOOL, 2028, 6, 22, 2028, 8, 20)
    )

    // Perpetual Islamic Occasions
    private val islamicOccasions = listOf(
        HijriOccasionDef("Islamic New Year", "رأس السنة الهجرية", 1, 1, 1),
        HijriOccasionDef("Day of Ashura", "يوم عاشوراء", 1, 10, 1),
        HijriOccasionDef("Mawlid al-Nabi ﷺ", "المولد النبوي ﷺ", 3, 12, 1),
        HijriOccasionDef("Isra & Mi'raj", "الإسراء والمعراج", 7, 27, 1),
        HijriOccasionDef("15th of Sha'ban Night", "ليلة النصف من شعبان", 8, 15, 1),
        HijriOccasionDef("Ramadan", "شهر رمضان المبارك", 9, 1, 1),
        HijriOccasionDef("Laylat al-Qadr", "ليلة القدر (٢٧ رمضان)", 9, 27, 1),
        HijriOccasionDef("Eid Al-Fitr", "عيد الفطر المبارك", 10, 1, 3),
        HijriOccasionDef("Eid Al-Adha", "عيد الأضحى المبارك", 12, 10, 4)
    )

    fun getUpcomingSchoolEvents(settings: AddonSettings, today: LocalDate = LocalDate.now()): List<ScheduledHolidayItem> {
        val regionBadge = if (settings.moeWesternRegion) {
            if (settings.isArabic) "مدارس الغربية" else "GHARBIAH SCHOOL"
        } else {
            if (settings.isArabic) "مدارس المملكة" else "KSA SCHOOL"
        }

        // Prefer live-synced MOE / Cloud JSON cache if valid upcoming items exist
        val syncedRaw = MoeCalendarSyncEngine.parseCachedEvents(settings.cachedSchoolEventsJson)
        if (syncedRaw.isNotEmpty()) {
            val targetTag = if (settings.moeWesternRegion) "WESTERN" else "GENERAL"
            val regionFiltered = syncedRaw.filter { it.region == targetTag || it.region == "BOTH" }
            val usable = if (regionFiltered.isNotEmpty()) regionFiltered else syncedRaw
            val mapped = usable.mapNotNull { ev ->
                val start = try { LocalDate.parse(ev.startIso) } catch (_: Throwable) { return@mapNotNull null }
                val end = try { LocalDate.parse(ev.endIso) } catch (_: Throwable) { start }
                buildItem(
                    id = "sync_${ev.startIso}_${ev.titleAr.hashCode()}",
                    category = HolidayCategory.SCHOOL,
                    badge = regionBadge,
                    title = if (settings.isArabic) ev.titleAr else ev.titleEn,
                    start = start,
                    end = end,
                    today = today,
                    settings = settings
                )
            }.sortedBy { it.startDate }
            if (mapped.isNotEmpty()) return mapped
        }

        // Built-in 1448H-1449H fallback
        val raw = if (settings.moeWesternRegion) gharbiahSchoolEvents else wholeSaudiSchoolEvents
        return raw.mapNotNull { ev ->
            val start = LocalDate.of(ev.year, ev.month, ev.day)
            val end = LocalDate.of(ev.endYear, ev.endMonth, ev.endDay)
            buildItem("sch_${ev.year}_${ev.month}_${ev.day}", ev.category, regionBadge,
                if (settings.isArabic) ev.titleAr else ev.titleEn, start, end, today, settings)
        }.sortedBy { it.startDate }
    }

    fun getUpcomingGovEvents(settings: AddonSettings, today: LocalDate = LocalDate.now()): List<ScheduledHolidayItem> {
        val badge = if (settings.isArabic) "إجازة حكومية" else "SAUDI GOV"
        val items = ArrayList<ScheduledHolidayItem>()

        for (yr in today.year..(today.year + 1)) {
            val fd = LocalDate.of(yr, 2, 22)
            buildItem("gov_fd_$yr", HolidayCategory.GOVERNMENT, badge,
                if (settings.isArabic) "يوم التأسيس السعودي" else "Saudi Founding Day (Gov)",
                fd, fd, today, settings)?.let { items.add(it) }

            val nd = LocalDate.of(yr, 9, 23)
            buildItem("gov_nd_$yr", HolidayCategory.GOVERNMENT, badge,
                if (settings.isArabic) "اليوم الوطني السعودي" else "Saudi National Day (Gov)",
                nd, nd, today, settings)?.let { items.add(it) }
        }

        val curH = HijriDateEngine.gregorianToHijri(today, settings.hijriDayOffset).year
        for (hy in curH..(curH + 1)) {
            val fitrStart = HijriDateEngine.hijriToGregorian(hy, 9, 25, settings.hijriDayOffset)
            val fitrEnd = HijriDateEngine.hijriToGregorian(hy, 10, 5, settings.hijriDayOffset)
            buildItem("gov_fitr_$hy", HolidayCategory.GOVERNMENT, badge,
                if (settings.isArabic) "إجازة عيد الفطر (القطاع الحكومي)" else "Eid Al-Fitr Gov Holiday",
                fitrStart, fitrEnd, today, settings)?.let { items.add(it) }

            val adhaStart = HijriDateEngine.hijriToGregorian(hy, 12, 5, settings.hijriDayOffset)
            val adhaEnd = HijriDateEngine.hijriToGregorian(hy, 12, 15, settings.hijriDayOffset)
            buildItem("gov_adha_$hy", HolidayCategory.GOVERNMENT, badge,
                if (settings.isArabic) "إجازة عيد الأضحى (القطاع الحكومي)" else "Eid Al-Adha Gov Holiday",
                adhaStart, adhaEnd, today, settings)?.let { items.add(it) }
        }

        return items.sortedBy { it.startDate }.take(6)
    }

    fun getUpcomingIslamicEvents(settings: AddonSettings, today: LocalDate = LocalDate.now()): List<ScheduledHolidayItem> {
        val badge = if (settings.isArabic) "مناسبة إسلامية" else "ISLAMIC EVENTS"
        val curH = HijriDateEngine.gregorianToHijri(today, settings.hijriDayOffset).year
        val items = ArrayList<ScheduledHolidayItem>()
        for (hy in (curH - 1)..(curH + 1)) {
            for (occ in islamicOccasions) {
                val start = HijriDateEngine.hijriToGregorian(hy, occ.hMonth, occ.hDay, settings.hijriDayOffset)
                val end = start.plusDays((occ.durationDays - 1).coerceAtLeast(0).toLong())
                buildItem("isl_${hy}_${occ.hMonth}_${occ.hDay}", HolidayCategory.ISLAMIC, badge,
                    if (settings.isArabic) occ.titleAr else occ.titleEn, start, end, today, settings)?.let { items.add(it) }
            }
        }
        return items.sortedBy { it.startDate }.distinctBy { it.title }.take(9)
    }

    fun getUpcomingCustomEvents(settings: AddonSettings, today: LocalDate = LocalDate.now()): List<ScheduledHolidayItem> {
        val badge = if (settings.isArabic) "حدث مخصص" else "CUSTOM EVENT"
        return settings.customEvents().mapNotNull { ev ->
            val dt = try { LocalDate.parse(ev.dateIso) } catch (_: Throwable) { return@mapNotNull null }
            buildItem(ev.id, HolidayCategory.CUSTOM, badge, ev.title, dt, dt, today, settings, ev.targetPod)
        }.sortedBy { it.startDate }
    }

    private fun buildItem(
        id: String,
        category: HolidayCategory,
        badge: String,
        title: String,
        start: LocalDate,
        end: LocalDate,
        today: LocalDate,
        settings: AddonSettings,
        pinnedPod: Int = -1
    ): ScheduledHolidayItem? {
        if (end.isBefore(today)) return null
        val ongoing = !today.isBefore(start) && !today.isAfter(end)
        val days = if (ongoing) ChronoUnit.DAYS.between(today, end).coerceAtLeast(0L)
                   else ChronoUnit.DAYS.between(today, start).coerceAtLeast(1L)
        val h = HijriDateEngine.gregorianToHijri(start, settings.hijriDayOffset)
        val hStr = if (settings.isArabic) {
            "${HijriDateEngine.toArabicDigits(h.day.toString())} ${h.monthNameAr}${HijriDateEngine.toArabicDigits(h.year.toString())}هـ"
        } else {
            "${h.day} ${h.monthNameEn}${h.year}H"
        }
        return ScheduledHolidayItem(
            id = id,
            category = category,
            badge = if (ongoing) (if (settings.isArabic) "جاري الآن" else "ONGOING") else badge,
            title = title,
            startDate = start,
            endDate = end,
            daysRemaining = days,
            formattedDate = HijriDateEngine.formatGregorian(start, settings.isArabic),
            formattedHijri = hStr,
            isOngoing = ongoing,
            pinnedPod = pinnedPod
        )
    }

    fun resolvePod(index: Int, settings: AddonSettings, nowMs: Long = System.currentTimeMillis()): PodDisplayInfo {
        val today = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()

        val pinnedCustom = getUpcomingCustomEvents(settings, today).firstOrNull { it.pinnedPod == index }
        if (pinnedCustom != null) {
            return PodDisplayInfo(
                badge = pinnedCustom.badge,
                title = pinnedCustom.title,
                daysRemaining = pinnedCustom.daysRemaining,
                progressFraction = if (pinnedCustom.isOngoing) 1f else (1f - (pinnedCustom.daysRemaining / 60f)).coerceIn(0.10f, 0.96f),
                formattedDate = pinnedCustom.formattedDate,
                isOngoing = pinnedCustom.isOngoing
            )
        }

        val list = if (index == 0) {
            val combined = ArrayList<ScheduledHolidayItem>()
            combined.addAll(getUpcomingSchoolEvents(settings, today))
            if (settings.includeGovHolidays) combined.addAll(getUpcomingGovEvents(settings, today))
            combined.sortedBy { it.startDate }
        } else {
            getUpcomingIslamicEvents(settings, today)
        }

        val next = list.firstOrNull { it.isOngoing } ?: list.firstOrNull()
        if (next != null) {
            return PodDisplayInfo(
                badge = next.badge,
                title = next.title,
                daysRemaining = next.daysRemaining,
                progressFraction = if (next.isOngoing) 1f else (1f - (next.daysRemaining / 90f)).coerceIn(0.10f, 0.96f),
                formattedDate = next.formattedDate,
                isOngoing = next.isOngoing
            )
        }

        return PodDisplayInfo(
            badge = if (settings.isArabic) "التقويم" else "CALENDAR",
            title = if (settings.isArabic) "لا توجد أحداث" else "No Upcoming Events",
            daysRemaining = 0L,
            progressFraction = 0.5f,
            formattedDate = HijriDateEngine.formatGregorian(today, settings.isArabic),
            isOngoing = false
        )
    }
}
