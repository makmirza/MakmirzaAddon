package com.makmirza.addon.engines

import java.util.Calendar

enum class PrayerPhase {
    NEXT_PRAYER,      // Counting down to next Adhan
    ADHAN_NOW,        // 0..2 min after Adhan: "[Prayer] Time"
    IQAMAH_COUNTDOWN, // 2..IqamahMin after Adhan: countdown to Iqamah
    IQAMAH_NOW        // IqamahMin..(IqamahMin + 10) after Adhan: "Iqamah Now"
}

data class PrayerPhaseSnapshot(
    val phase: PrayerPhase,
    val prayerIndex: Int,       // 0=Fajr, 1=Dhuhr, 2=Asr, 3=Maghrib, 4=Isha
    val targetEpochMs: Long,    // Countdown target (for NEXT_PRAYER & IQAMAH_COUNTDOWN) or phase end
    val nextTransitionMs: Long  // Exact timestamp when the state changes next
)

object PrayerPhaseEngine {
    const val ADHAN_BANNER_MIN = 2
    const val IQAMAH_BANNER_MIN = 15

    fun iqamahMinutesFor(prayerIndex: Int, defaultMin: Int = 15, maghribMin: Int = 5): Int =
        if (prayerIndex == 3) maghribMin.coerceIn(3, 30) else defaultMin.coerceIn(5, 45)

    fun prayerNameAr(idx: Int): String = when (idx) {
        0 -> "الفجر"
        1 -> "الظهر"
        2 -> "العصر"
        3 -> "المغرب"
        4 -> "العشاء"
        else -> "الصلاة"
    }

    fun prayerNameEn(idx: Int): String = when (idx) {
        0 -> "Fajr"
        1 -> "Dhuhr"
        2 -> "Asr"
        3 -> "Maghrib"
        4 -> "Isha"
        else -> "Prayer"
    }

    fun adhanAnnouncement(idx: Int, isArabic: Boolean): String = if (isArabic) {
        "حان وقت صلاة ${prayerNameAr(idx)}"
    } else {
        "It is now time for ${prayerNameEn(idx)} prayer"
    }

    fun iqamahAnnouncement(idx: Int, isArabic: Boolean): String = if (isArabic) {
        "ستقام صلاة ${prayerNameAr(idx)} الآن"
    } else {
        "Iqamah for ${prayerNameEn(idx)} prayer is now"
    }

    fun adhanBanner(idx: Int, isArabic: Boolean): String = if (isArabic) {
        "حان وقت صلاة ${prayerNameAr(idx)}"
    } else {
        "${prayerNameEn(idx)} Prayer Time"
    }

    fun iqamahBanner(isArabic: Boolean): String = if (isArabic) {
        "تقام الصلاة الآن"
    } else {
        "Iqamah Now"
    }

    fun evaluate(
        prayerMinutes: List<Int>,
        nowMs: Long = System.currentTimeMillis(),
        iqamahDefaultMin: Int = 15,
        iqamahMaghribMin: Int = 5
    ): PrayerPhaseSnapshot {
        val safeMins = if (prayerMinutes.size >= 5) prayerMinutes.take(5) else listOf(300, 740, 930, 1080, 1170)
        val dayStartMs = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Check yesterday's Isha (handles late-night Isha crossing midnight) + all 5 prayers today
        val candidates = ArrayList<Pair<Int, Long>>(6)
        candidates.add(4 to (dayStartMs - 86_400_000L + safeMins[4] * 60_000L))
        for (i in 0..4) {
            candidates.add(i to (dayStartMs + safeMins[i] * 60_000L))
        }

        for ((idx, pTime) in candidates) {
            val adhanEnd = pTime + ADHAN_BANNER_MIN * 60_000L
            val iqamahOffset = iqamahMinutesFor(idx, iqamahDefaultMin, iqamahMaghribMin)
            val iqamahTime = pTime + iqamahOffset * 60_000L
            val iqamahEnd = iqamahTime + IQAMAH_BANNER_MIN * 60_000L

            if (nowMs in pTime until adhanEnd) {
                return PrayerPhaseSnapshot(PrayerPhase.ADHAN_NOW, idx, adhanEnd, adhanEnd)
            }
            if (nowMs in adhanEnd until iqamahTime) {
                return PrayerPhaseSnapshot(PrayerPhase.IQAMAH_COUNTDOWN, idx, iqamahTime, iqamahTime)
            }
            if (nowMs in iqamahTime until iqamahEnd) {
                return PrayerPhaseSnapshot(PrayerPhase.IQAMAH_NOW, idx, iqamahEnd, iqamahEnd)
            }
        }

        // Otherwise find next upcoming prayer today, or tomorrow's Fajr
        for (i in 0..4) {
            val pTime = dayStartMs + safeMins[i] * 60_000L
            if (pTime > nowMs) {
                return PrayerPhaseSnapshot(PrayerPhase.NEXT_PRAYER, i, pTime, pTime)
            }
        }
        val tomorrowFajr = dayStartMs + 86_400_000L + safeMins[0] * 60_000L
        return PrayerPhaseSnapshot(PrayerPhase.NEXT_PRAYER, 0, tomorrowFajr, tomorrowFajr)
    }
}
