package com.makmirza.addon.engines

import java.util.Calendar
import java.util.Locale

enum class SolarNightPhase { DUHA, ZAWAL, DAYTIME, FIRST_THIRD, MIDDLE_NIGHT, TAHAJJUD }

data class NightSolarSnapshot(
    val duhaStart: String,
    val zawalTime: String,
    val firstThirdStart: String,
    val midnightTime: String,
    val lastThirdStart: String,
    val fajrEnd: String,
    val nightDurationLabelEn: String,
    val nightDurationLabelAr: String,
    val activePhase: SolarNightPhase
) {
    fun activeLabel(isArabic: Boolean): String = when (activePhase) {
        SolarNightPhase.DUHA -> if (isArabic) "وقت صلاة الضحى" else "Duha Prayer Window"
        SolarNightPhase.ZAWAL -> if (isArabic) "زوال الشمس والظهر" else "Solar Noon (Zawal)"
        SolarNightPhase.DAYTIME -> if (isArabic) "فترة النهار" else "Daylight Hours"
        SolarNightPhase.FIRST_THIRD -> if (isArabic) "الثلث الأول من الليل" else "First Third of Night"
        SolarNightPhase.MIDDLE_NIGHT -> if (isArabic) "منتصف الليل" else "Middle of the Night"
        SolarNightPhase.TAHAJJUD -> if (isArabic) "الثلث الأخير — وقت التهجد" else "Last Third — Tahajjud"
    }
}

object NightSolarEngine {
    fun compute(prayer: PrayerSnapshot): NightSolarSnapshot {
        val fajrMin = prayer.fajrMin
        val sunriseMin = prayer.sunriseMin
        val dhuhrMin = prayer.prayerMinutes.getOrElse(1) { 735 }
        val maghribMin = prayer.maghribMin

        val nightDur = ((fajrMin - maghribMin) + 1440) % 1440
        val third = nightDur / 3
        val half = nightDur / 2

        val duhaStartMin = (sunriseMin + 15) % 1440
        val midnightMin = (maghribMin + half) % 1440
        val lastThirdMin = (maghribMin + (nightDur * 2) / 3) % 1440

        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val sinceMaghrib = (nowMin - maghribMin + 1440) % 1440

        val phase = if (sinceMaghrib < nightDur) {
            when {
                sinceMaghrib < third -> SolarNightPhase.FIRST_THIRD
                sinceMaghrib < (nightDur * 2) / 3 -> SolarNightPhase.MIDDLE_NIGHT
                else -> SolarNightPhase.TAHAJJUD
            }
        } else {
            when {
                nowMin in duhaStartMin..(dhuhrMin - 10) -> SolarNightPhase.DUHA
                nowMin in (dhuhrMin - 9)..(dhuhrMin + 20) -> SolarNightPhase.ZAWAL
                else -> SolarNightPhase.DAYTIME
            }
        }

        val h = nightDur / 60
        val m = nightDur % 60
        return NightSolarSnapshot(
            duhaStart = format12h(duhaStartMin),
            zawalTime = format12h(dhuhrMin),
            firstThirdStart = format12h(maghribMin),
            midnightTime = format12h(midnightMin),
            lastThirdStart = format12h(lastThirdMin),
            fajrEnd = format12h(fajrMin),
            nightDurationLabelEn = "${h}h${m}m night",
            nightDurationLabelAr = "طول الليل ${h}س ${m}د",
            activePhase = phase
        )
    }

    private fun format12h(totalMin: Int): String {
        val mNorm = ((totalMin % 1440) + 1440) % 1440
        val h24 = mNorm / 60
        val m = mNorm % 60
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return String.format(Locale.US, "%d:%02d", h12, m)
    }
}
