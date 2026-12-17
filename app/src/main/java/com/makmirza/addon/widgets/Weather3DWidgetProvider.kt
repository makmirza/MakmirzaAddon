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
import com.makmirza.addon.engines.WeatherSnapshot
import com.makmirza.addon.renderers.Weather3DBitmapRenderer
import com.makmirza.addon.renderers.WeatherMotionOverlayRenderer
import com.makmirza.addon.ui.MainActivity
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.runBlocking

class Weather3DWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
        WidgetRefreshWorker.triggerImmediate(context)
    }

    companion object {
        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, Weather3DWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val wx = WeatherSnapshot.fromSettings(settings)
            val bmp = Weather3DBitmapRenderer.render(
                weather = wx,
                cityName = settings.activeCityName(),
                isArabic = settings.isArabic,
                glassOpacity = settings.glassOpacity()
            )
            val motionFrames = WeatherMotionOverlayRenderer.renderFrames(
                wmoCode = wx.wmoCode,
                isDay = wx.isDay,
                widthPx = 220,
                heightPx = 110
            )
            val launchIntent = PendingIntent.getActivity(
                context, 102,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_WEATHER"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 1)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_weather_3d).apply {
                    setImageViewBitmap(R.id.widget_weather_image, bmp)
                    setImageViewBitmap(R.id.iv_wx_frame_0, motionFrames[0])
                    setImageViewBitmap(R.id.iv_wx_frame_1, motionFrames[1])
                    setImageViewBitmap(R.id.iv_wx_frame_2, motionFrames[2])
                    setImageViewBitmap(R.id.iv_wx_frame_3, motionFrames[3])
                    setOnClickPendingIntent(R.id.widget_weather_root, launchIntent)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
