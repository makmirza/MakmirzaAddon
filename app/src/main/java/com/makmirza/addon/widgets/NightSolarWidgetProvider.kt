package com.makmirza.addon.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.makmirza.addon.R
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.engines.NightSolarEngine
import com.makmirza.addon.engines.PrayerCalculator
import com.makmirza.addon.renderers.NightSolarBitmapRenderer
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking

class NightSolarWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, NightSolarWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val prayer = PrayerCalculator.compute(
                lat = settings.lat,
                lon = settings.lon,
                methodId = settings.prayerMethodId,
                hanafiAsr = settings.hanafiAsr,
                offsetsMin = settings.offsetsList(),
                highLatRuleId = settings.highLatRuleId
            )
            val solar = NightSolarEngine.compute(prayer)
            val bmp = NightSolarBitmapRenderer.render(
                snap = solar,
                cityName = settings.activeCityName(),
                isArabic = settings.isArabic,
                glassOpacity = settings.glassOpacity()
            )
            val openIntent = PendingIntent.getActivity(
                context, 109,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_NIGHT_SOLAR"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 6)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_night_solar).apply {
                    setImageViewBitmap(R.id.widget_night_solar_image, bmp)
                    setOnClickPendingIntent(R.id.widget_night_solar_root, openIntent)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
