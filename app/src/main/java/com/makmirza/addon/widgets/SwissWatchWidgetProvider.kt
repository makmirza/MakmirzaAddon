package com.makmirza.addon.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.makmirza.addon.R
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.engines.HijriDateEngine
import com.makmirza.addon.renderers.WatchBitmapRenderer
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking

class SwissWatchWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private fun secondHandResFor(accentColor: Int): Int = when (accentColor) {
            0xFFD4AF37.toInt() -> R.drawable.watch_hand_second_gold
            0xFF10B981.toInt() -> R.drawable.watch_hand_second_emerald
            0xFF38BDF8.toInt() -> R.drawable.watch_hand_second_sky
            0xFFE2E8F0.toInt() -> R.drawable.watch_hand_second_silver
            else -> R.drawable.watch_hand_second_crimson
        }

        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, SwissWatchWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val dialBmp = WatchBitmapRenderer.render(
                context = context,
                sizePx = 540,
                accentColor = settings.watchAccentColor,
                hijriDayOffset = settings.hijriDayOffset,
                showHijriWindow = settings.watchShowHijriWindow,
                glassOpacity = settings.glassOpacity(),
                drawHands = false,
                bezelStyleId = settings.watchBezelStyle,
                dialStyleId = settings.watchDialStyle
            )

            val watchIntent = PendingIntent.getActivity(
                context, 101,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_WATCH"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 0)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val converterIntent = PendingIntent.getActivity(
                context, 114,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_CONVERTER_WATCH"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 4)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val datePillText = HijriDateEngine.formatFullDateBar(
                dayOffset = settings.hijriDayOffset,
                isArabic = settings.isArabic
            )

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_swiss_watch).apply {
                    setImageViewBitmap(R.id.widget_watch_image, dialBmp)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val secIcon: Icon? = if (settings.watchLiveSecondsEnabled) {
                            Icon.createWithResource(context, secondHandResFor(settings.watchAccentColor))
                        } else {
                            null
                        }
                        setIcon(R.id.analog_watch_hands, "setSecondHand", secIcon)
                    }
                    setOnClickPendingIntent(R.id.widget_watch_root, watchIntent)
                    setOnClickPendingIntent(R.id.watch_tap_center_zone, watchIntent)
                    setOnClickPendingIntent(R.id.watch_tap_greg_zone, converterIntent)
                    setOnClickPendingIntent(
                        R.id.watch_tap_hijri_zone,
                        if (settings.watchShowHijriWindow) converterIntent else watchIntent
                    )
                    setViewVisibility(
                        R.id.tv_watch_date_pill,
                        if (settings.watchShowBottomDatePill) View.VISIBLE else View.GONE
                    )
                    setTextViewText(R.id.tv_watch_date_pill, datePillText)
                    setOnClickPendingIntent(R.id.tv_watch_date_pill, converterIntent)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
