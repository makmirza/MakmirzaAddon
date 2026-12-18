package com.makmirza.addon.registry

import android.appwidget.AppWidgetProvider
import com.makmirza.addon.widgets.AthkarWidgetProvider
import com.makmirza.addon.widgets.FastingWidgetProvider
import com.makmirza.addon.widgets.MedicationWidgetProvider
import com.makmirza.addon.widgets.IslamicHolidayWidgetProvider
import com.makmirza.addon.widgets.NightSolarWidgetProvider
import com.makmirza.addon.widgets.PrayerQiblahWidgetProvider
import com.makmirza.addon.widgets.QuranWidgetProvider
import com.makmirza.addon.widgets.SchoolHolidayWidgetProvider
import com.makmirza.addon.widgets.SwissWatchWidgetProvider
import com.makmirza.addon.widgets.TasbeehWidgetProvider
import com.makmirza.addon.widgets.TelemetryWidgetProvider
import com.makmirza.addon.widgets.Weather3DWidgetProvider
import com.makmirza.addon.widgets.WisdomWidgetProvider

data class AddonDescriptor(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val gridSize: String,
    val providerClass: Class<out AppWidgetProvider>
)

object AddonRegistry {
    val activeAddons: List<AddonDescriptor> = listOf(
        AddonDescriptor("swiss_watch", "Luxury Swiss Chronometer", "ساعة سويسرية كرونوميتر",
            "Brushed steel bezel, Arabic calligraphy & twin Hijri/Gregorian windows",
            "إطار فولاذي مصقول، خط عربي ونافذتا التاريخ الهجري والميلادي", "3x3", SwissWatchWidgetProvider::class.java),
        AddonDescriptor("weather_3d", "3D Animated Weather & Moon", "الطقس المتحرك وأطوار القمر",
            "Live forecast, US AQI, UV, sunrise/sunset & 3D textured moon",
            "توقعات الطقس المتحركة وجودة الهواء والشروق والقمر ثلاثي الأبعاد", "4x2", Weather3DWidgetProvider::class.java),
        AddonDescriptor("prayer_qiblah", "Prayer Times & Qiblah", "مواقيت الصلاة والقبلة",
            "3D glass countdown, 12 global authorities & Kaaba bearing",
            "عد تنازلي حي، ١٢ هيئة حساب وزاوية القبلة والمسافة", "4x2", PrayerQiblahWidgetProvider::class.java),
        AddonDescriptor("quran_khatmah", "Quran Khatmah (1 & 2) & Hifz", "ختمة القرآن (١ و ٢) والحفظ",
            "10 Qira'at (Hafs default), 4 gentle daily reminders & step-by-step Hifz",
            "القراءات العشر (حفص افتراضياً)، ٤ تذكيرات يومية ومتابعة الحفظ", "4x2", QuranWidgetProvider::class.java),
        AddonDescriptor("smart_tasbeeh", "Smart Tasbeeh & Zikr", "المسبحة الذكية والذكر",
            "OLED black ring, volume-key counting, milestones & monthly stats",
            "شاشة سوداء موفرة للبطارية، عد بأزرار الصوت وإحصائيات شهرية", "2x2", TasbeehWidgetProvider::class.java),
        AddonDescriptor("athkar_card", "Morning & Evening Athkar", "أذكار الصباح والمساء التفاعلية",
            "Auto-switches by Fajr/Asr with tap-to-count directly on home screen",
            "تبديل تلقائي حسب الوقت مع العدّ المباشر من الشاشة الرئيسية", "4x2", AthkarWidgetProvider::class.java),
        AddonDescriptor("night_solar", "Night Thirds & Tahajjud Strip", "شريط أثلاث الليل والتهجد والضحى",
            "Offline Duha, Zawal, 1st Third, Midnight & Tahajjud timeline",
            "أوقات الضحى والزوال ومنتصف الليل والثلث الأخير بدون إنترنت", "4x1", NightSolarWidgetProvider::class.java),
        AddonDescriptor("thuluth_wisdom", "Arabic Ayah & Wisdom Pod", "آية وحكمة يومية بالخط العربي",
            "Daily Quranic verses & classical wisdom with bookmarks & custom quotes",
            "آيات وحكم مأثورة بالخط العربي مع المفضلة وإضافة مختاراتك", "4x2", WisdomWidgetProvider::class.java),
        AddonDescriptor("school_holidays", "Saudi School & Gov Holidays", "إجازات المدارس والحكومة السعودية",
            "Gharbiah & Whole KSA academic calendars + MOE sync",
            "تقويم الغربية وبقية المملكة مع تحديث وزارة التعليم", "2x2", SchoolHolidayWidgetProvider::class.java),
        AddonDescriptor("islamic_holidays", "Islamic Occasions Pod", "العد التنازلي للمناسبات الإسلامية",
            "Ramadan, Qadr, Eids, Ashura, Isra & Mi'raj, 15 Sha'ban",
            "رمضان والقدر والعيدين وعاشوراء والإسراء والمعراج", "2x2", IslamicHolidayWidgetProvider::class.java),
        AddonDescriptor("fasting_chrono", "Fasting, Hydration & Supps", "حلقة الصيام والترطيب والمكملات",
            "Intermittent fasting, Ramadan Maghrib countdown, smart diet planner & hydration",
            "مؤقّت الصيام المتقطع ووضع رمضان مع خطة الدايت والترطيب اليومي", "2x2", FastingWidgetProvider::class.java),
        AddonDescriptor("device_telemetry", "Device Telemetry Analog Gauges", "عدادات أداء الجهاز السويسرية",
            "Battery, Temp, tap-to-clean Storage & RAM dials + Flashlight Torch",
            "عدادات البطارية والحرارة وتنظيف التخزين والذاكرة بلمسة مع الكشاف", "4x1", TelemetryWidgetProvider::class.java),
        AddonDescriptor("medications", "Medication Dose Countdown", "تذكير وجدول الأدوية",
            "Privacy-safe next-dose timer, day courses, Stop/Renew & exact alerts",
            "عد تنازلي خاص للجرعة القادمة، مدة بالأيام، إيقاف وتجديد وتنبيهات دقيقة", "2x2", MedicationWidgetProvider::class.java)
    )
}
