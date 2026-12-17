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
import com.makmirza.addon.engines.HolidayEngine
import com.makmirza.addon.renderers.PodBitmapRenderer
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking

class IslamicHolidayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, IslamicHolidayWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val info = HolidayEngine.resolvePod(1, settings)
            val bmp = PodBitmapRenderer.render(
                info = info,
                isArabic = settings.isArabic,
                accentColor = 0xFFD4AF37.toInt(),
                glassOpacity = settings.glassOpacity()
            )
            val launchIntent = PendingIntent.getActivity(
                context, 105,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_ISLAMIC_POD"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 3)
                    putExtra("podSection", 1)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_countdown_pod).apply {
                    setImageViewBitmap(R.id.widget_pod_image, bmp)
                    setOnClickPendingIntent(R.id.widget_pod_root, launchIntent)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
