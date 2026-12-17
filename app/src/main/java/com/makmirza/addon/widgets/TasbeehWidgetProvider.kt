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
import com.makmirza.addon.data.TasbeehStore
import com.makmirza.addon.renderers.TasbeehBitmapRenderer
import com.makmirza.addon.ui.TasbeehBlackActivity
import kotlinx.coroutines.runBlocking

class TasbeehWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, TasbeehWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val state = runBlocking { TasbeehStore.getSnapshot(context) }
            val bmp = TasbeehBitmapRenderer.render(
                zikr = state.activeItem(),
                isArabic = settings.isArabic,
                glassOpacity = settings.glassOpacity()
            )
            val launchOled = PendingIntent.getActivity(
                context, 108,
                Intent(context, TasbeehBlackActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_TASBEEH_OLED"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_tasbeeh).apply {
                    setImageViewBitmap(R.id.widget_tasbeeh_image, bmp)
                    setOnClickPendingIntent(R.id.widget_tasbeeh_root, launchOled)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
