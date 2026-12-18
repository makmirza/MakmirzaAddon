package com.makmirza.addon.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.engines.MoeCalendarSyncEngine
import com.makmirza.addon.engines.WeatherEngine
import com.makmirza.addon.receivers.MedicationAlarmReceiver
import com.makmirza.addon.receivers.QuranReminderReceiver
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
import java.util.concurrent.TimeUnit

class WidgetRefreshWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val settings = AddonPrefsRepository.getSnapshot(applicationContext)
        val freshWx = WeatherEngine.fetch(settings.lat, settings.lon)
        if (freshWx != null) {
            AddonPrefsRepository.cacheWeather(
                context = applicationContext,
                tempC = freshWx.tempC,
                feelsLikeC = freshWx.feelsLikeC,
                highC = freshWx.highC,
                lowC = freshWx.lowC,
                humidity = freshWx.humidity,
                pressure = freshWx.pressureHpa,
                wind = freshWx.windKmh,
                windDir = freshWx.windDirDeg,
                cloud = freshWx.cloudCover,
                rainProb = freshWx.rainProb,
                precipMm = freshWx.precipMm,
                uvIndex = freshWx.uvIndex,
                sunrise = freshWx.sunrise,
                sunset = freshWx.sunset,
                aqi = freshWx.aqi,
                wmo = freshWx.wmoCode,
                isDay = freshWx.isDay
            )
        }
        val weekMs = 7L * 24L * 60L * 60L * 1000L
        if (System.currentTimeMillis() - settings.schoolCalendarLastSyncMs > weekMs) {
            try { MoeCalendarSyncEngine.sync(applicationContext, settings.moeCalendarUrl) } catch (_: Throwable) { }
        }
        try { QuranReminderReceiver.scheduleAll(applicationContext) } catch (_: Throwable) { }
        try { MedicationAlarmReceiver.scheduleNext(applicationContext) } catch (_: Throwable) { }
        refreshAllWidgets(applicationContext)
        return Result.success()
    }

    companion object {
        fun refreshAllWidgets(context: Context) {
            SwissWatchWidgetProvider.updateAll(context)
            Weather3DWidgetProvider.updateAll(context)
            PrayerQiblahWidgetProvider.updateAll(context)
            SchoolHolidayWidgetProvider.updateAll(context)
            IslamicHolidayWidgetProvider.updateAll(context)
            TasbeehWidgetProvider.updateAll(context)
            AthkarWidgetProvider.updateAll(context)
            NightSolarWidgetProvider.updateAll(context)
            FastingWidgetProvider.updateAll(context)
            MedicationWidgetProvider.updateAll(context)
            QuranWidgetProvider.updateAll(context)
            WisdomWidgetProvider.updateAll(context)
            TelemetryWidgetProvider.updateAll(context)
        }

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "makmirza_addon_periodic",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun triggerImmediate(context: Context) {
            val req = OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "makmirza_addon_immediate",
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
