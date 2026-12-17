package com.makmirza.addon.engines

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.Locale

data class HijriComponents(
    val year: Int,
    val month: Int,
    val day: Int,
    val monthNameAr: String,
    val monthNameEn: String,
    val dayNameAr: String,
    val dayNameEn: String
)

object HijriDateEngine {
    val monthsAr = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    val monthsEn = listOf(
        "Muharram", "Safar", "Rabi' I", "Rabi' II",
        "Jumada I", "Jumada II", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )

    fun dayNameAr(dow: DayOfWeek): String = when (dow) {
        DayOfWeek.SUNDAY -> "الأحد"
        DayOfWeek.MONDAY -> "الإثنين"
        DayOfWeek.TUESDAY -> "الثلاثاء"
        DayOfWeek.WEDNESDAY -> "الأربعاء"
        DayOfWeek.THURSDAY -> "الخميس"
        DayOfWeek.FRIDAY -> "الجمعة"
        DayOfWeek.SATURDAY -> "السبت"
    }

    fun dayNameEn(dow: DayOfWeek): String = when (dow) {
        DayOfWeek.SUNDAY -> "Sunday"
        DayOfWeek.MONDAY -> "Monday"
        DayOfWeek.TUESDAY -> "Tuesday"
        DayOfWeek.WEDNESDAY -> "Wednesday"
        DayOfWeek.THURSDAY -> "Thursday"
        DayOfWeek.FRIDAY -> "Friday"
        DayOfWeek.SATURDAY -> "Saturday"
    }

    fun gregorianToHijri(date: LocalDate = LocalDate.now(), dayOffset: Int = 0): HijriComponents {
        val shifted = date.plusDays(dayOffset.coerceIn(-2, 2).toLong())
        val hd = HijrahDate.from(shifted)
        val y = hd.get(ChronoField.YEAR)
        val m = hd.get(ChronoField.MONTH_OF_YEAR).coerceIn(1, 12)
        val d = hd.get(ChronoField.DAY_OF_MONTH)
        return HijriComponents(
            year = y,
            month = m,
            day = d,
            monthNameAr = monthsAr[m - 1],
            monthNameEn = monthsEn[m - 1],
            dayNameAr = dayNameAr(date.dayOfWeek),
            dayNameEn = dayNameEn(date.dayOfWeek)
        )
    }

    fun hijriToGregorian(hYear: Int, hMonth: Int, hDay: Int, dayOffset: Int = 0): LocalDate {
        val safeYear = hYear.coerceIn(1350, 1550)
        val safeMonth = hMonth.coerceIn(1, 12)
        val maxDay = HijrahDate.of(safeYear, safeMonth, 1).lengthOfMonth()
        val safeDay = hDay.coerceIn(1, maxDay)
        val hd = HijrahDate.of(safeYear, safeMonth, safeDay)
        return LocalDate.from(hd).minusDays(dayOffset.coerceIn(-2, 2).toLong())
    }

    fun daysBetween(start: LocalDate, end: LocalDate): Long = ChronoUnit.DAYS.between(start, end)

    fun toArabicDigits(input: String): String {
        val map = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return buildString(input.length) {
            for (ch in input) {
                if (ch in '0'..'9') append(map[ch - '0']) else append(ch)
            }
        }
    }

    fun formatGregorian(date: LocalDate, isArabic: Boolean): String {
        val loc = if (isArabic) Locale.forLanguageTag("ar-SA-u-nu-latn") else Locale.US
        return date.format(DateTimeFormatter.ofPattern("d MMM yyyy", loc))
    }

    fun formatFullDateBar(date: LocalDate = LocalDate.now(), dayOffset: Int = 0, isArabic: Boolean): String {
        val h = gregorianToHijri(date, dayOffset)
        val gStr = formatGregorian(date, isArabic)
        return if (isArabic) {
            "${h.dayNameAr} ${toArabicDigits(h.day.toString())} ${h.monthNameAr} ${toArabicDigits(h.year.toString())}هـ  •  $gStr"
        } else {
            "${h.day} ${h.monthNameEn} ${h.year}H  •  $gStr"
        }
    }
}
