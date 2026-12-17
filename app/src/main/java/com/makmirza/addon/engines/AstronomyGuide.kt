package com.makmirza.addon.engines

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SkyEvent(
    val titleEn: String,
    val titleAr: String,
    val month: Int,
    val day: Int,
    val rateLabelEn: String,
    val rateLabelAr: String,
    val howToSeeEn: String,
    val howToSeeAr: String
)

data class UpcomingSkyEvent(
    val event: SkyEvent,
    val daysAway: Long,
    val dateLabel: String
)

object AstronomyGuide {
    private val annualEvents = listOf(
        SkyEvent(
            "Geminids Meteor Shower", "زخة شهب التوأميات", 12, 14,
            "Up to 120 meteors/hr", "حتى ١٢٠ شهاب/ساعة",
            "Look east/overhead after 10 PM away from city lights; brightest meteors of the year.",
            "انظر شرقاً وأعلى السماء بعد ١٠ مساءً بعيداً عن أضواء المدينة؛ أغزر زخات العام."
        ),
        SkyEvent(
            "December Solstice", "الانقلاب الشتوي", 12, 21,
            "Longest night of the year", "أطول ليلة في العام",
            "Ideal extended dark window for observing Orion, Sirius, and the Pleiades star cluster.",
            "فرصة ممتازة لرصد كوكبة الجبار ونجم الشعرى اليمانية وعنقود الثريا."
        ),
        SkyEvent(
            "Quadrantids Meteor Shower", "زخة شهب الرباعيات", 1, 4,
            "Up to 80 meteors/hr", "حتى ٨٠ شهاب/ساعة",
            "Look northeast in the final 2 hours before Fajr twilight; sharp 6-hour peak.",
            "انظر شمال شرق قبل الفجر بساعتين؛ ذروتها قصيرة وسريعة الوميض."
        ),
        SkyEvent(
            "Lyrids Meteor Shower", "زخة شهب القيثاريات", 4, 22,
            "15-20 meteors/hr", "١٥-٢٠ شهاب/ساعة",
            "Look northeast toward bright star Vega after midnight under clear skies.",
            "انظر شمال شرق باتجاه نجم النسر الواقع بعد منتصف الليل."
        ),
        SkyEvent(
            "Eta Aquariids Shower", "زخة شهب إيتا الدلويات", 5, 6,
            "Up to 50 meteors/hr", "حتى ٥٠ شهاب/ساعة",
            "Best viewed from Arabia's latitude looking low east in the hour before dawn.",
            "مثالية من خطوط عرض الجزيرة العربية؛ انظر شرقاً قبل الفجر بساعة."
        ),
        SkyEvent(
            "Perseids Meteor Shower", "زخة شهب البرشاويات", 8, 13,
            "60-100 meteors/hr", "٦٠-١٠٠ شهاب/ساعة",
            "Look northeast after midnight; fast, colorful fireballs with persistent trails.",
            "انظر شمال شرق بعد منتصف الليل؛ شهب سريعة تترك ذيولاً مضيئة."
        ),
        SkyEvent(
            "Orionids Meteor Shower", "زخة شهب الجباريات", 10, 21,
            "20 meteors/hr", "٢٠ شهاب/ساعة",
            "Debris from Halley's Comet; look southeast near Orion's belt between 1 AM and Fajr.",
            "من بقايا مذنب هالي؛ انظر جنوب شرق قرب حزام الجبار بين ١ صباحاً والفجر."
        ),
        SkyEvent(
            "Leonids Meteor Shower", "زخة شهب الأسديات", 11, 17,
            "15 meteors/hr", "١٥ شهاب/ساعة",
            "Look east after 1 AM; ultra-fast meteors leaving glowing ionized trains.",
            "انظر شرقاً بعد ١ صباحاً؛ من أسرع الشهب في السماء."
        )
    )

    fun stargazingVerdict(cloudCover: Int, moonIllumPct: Int, isArabic: Boolean): Pair<String, Long> {
        val score = (100 - cloudCover) * 0.72 + (100 - moonIllumPct) * 0.28
        return when {
            score >= 78 -> (if (isArabic) "ممتاز للرصد الفلكي" else "Prime Stargazing") to 0xFF34D399L
            score >= 55 -> (if (isArabic) "جيد لرصد الكواكب والقمر" else "Good for Moon & Planets") to 0xFF38BDF8L
            score >= 35 -> (if (isArabic) "متوسط (سحب أو وهج قمري)" else "Fair (Clouds / Moon Glare)") to 0xFFFBBF24L
            else -> (if (isArabic) "ضعيف للرصد الليلة" else "Poor Sky Visibility") to 0xFFF87171L
        }
    }

    fun nextEvents(today: LocalDate = LocalDate.now(), count: Int = 2, isArabic: Boolean): List<UpcomingSkyEvent> {
        val upcoming = annualEvents.map { ev ->
            var dt = LocalDate.of(today.year, ev.month, ev.day)
            if (dt.isBefore(today)) dt = dt.plusYears(1)
            val days = ChronoUnit.DAYS.between(today, dt)
            UpcomingSkyEvent(ev, days, HijriDateEngine.formatGregorian(dt, isArabic))
        }.sortedBy { it.daysAway }
        return upcoming.take(count)
    }
}
