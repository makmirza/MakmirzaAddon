package com.makmirza.addon.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.makmirza.addon.R
import com.makmirza.addon.data.ATHKAR_DECK
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AthkarMode
import com.makmirza.addon.data.AthkarPeriod
import com.makmirza.addon.data.AthkarStore
import com.makmirza.addon.engines.PrayerCalculator
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking

class AthkarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in listOf(ACTION_TAP_COUNT, ACTION_PREV, ACTION_NEXT, ACTION_TOGGLE_PERIOD)) return

        runBlocking {
            val settings = AddonPrefsRepository.getSnapshot(context)
            val prayer = PrayerCalculator.compute(
                settings.lat, settings.lon, settings.prayerMethodId,
                settings.hanafiAsr, settings.offsetsList(), settings.highLatRuleId
            )
            val state = AthkarStore.getSnapshot(context)
            val period = state.resolvedPeriod(prayer)

            when (action) {
                ACTION_TAP_COUNT -> {
                    val finished = AthkarStore.tapCurrent(context, period)
                    TasbeehFeedback.trigger(
                        context,
                        if (finished) TasbeehMilestone.STEP_33 else TasbeehMilestone.NONE,
                        vibrate = true,
                        sound = false
                    )
                }
                ACTION_PREV -> AthkarStore.navigate(context, period, -1)
                ACTION_NEXT -> AthkarStore.navigate(context, period, 1)
                ACTION_TOGGLE_PERIOD -> {
                    val nextMode = if (period == AthkarPeriod.MORNING) AthkarMode.EVENING else AthkarMode.MORNING
                    AthkarStore.setMode(context, nextMode)
                }
            }
        }
        updateAll(context)
    }

    companion object {
        const val ACTION_TAP_COUNT = "com.makmirza.addon.ATHKAR_TAP_COUNT"
        const val ACTION_PREV = "com.makmirza.addon.ATHKAR_PREV"
        const val ACTION_NEXT = "com.makmirza.addon.ATHKAR_NEXT"
        const val ACTION_TOGGLE_PERIOD = "com.makmirza.addon.ATHKAR_TOGGLE_PERIOD"

        private fun broadcastPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, AthkarWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, AthkarWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val prayer = PrayerCalculator.compute(
                settings.lat, settings.lon, settings.prayerMethodId,
                settings.hanafiAsr, settings.offsetsList(), settings.highLatRuleId
            )
            val state = runBlocking { AthkarStore.getSnapshot(context) }
            val period = state.resolvedPeriod(prayer)
            val idx = state.currentIndex(period)
            val entry = ATHKAR_DECK[idx]
            val doneCount = state.countFor(period, entry.id)
            val totalDone = state.completedEntries(period)

            val glassBg = when (settings.glassLevel) {
                0 -> R.drawable.bg_prayer_3d_box_clear
                2 -> R.drawable.bg_prayer_3d_box_deep
                else -> R.drawable.bg_prayer_3d_box_smoked
            }

            val openAppIntent = PendingIntent.getActivity(
                context, 110,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_ATHKAR"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 6)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val periodLabel = if (period == AthkarPeriod.MORNING) {
                if (settings.isArabic) "☀️ أذكار الصباح" else "☀️ Morning Athkar"
            } else {
                if (settings.isArabic) "🌙 أذكار المساء" else "🌙 Evening Athkar"
            }
            val switchLabel = if (period == AthkarPeriod.MORNING) {
                if (settings.isArabic) "المساء 🌙" else "Evening 🌙"
            } else {
                if (settings.isArabic) "الصباح ☀️" else "Morning ☀️"
            }
            val countLabel = if (doneCount >= entry.target) {
                if (settings.isArabic) "✓ مكتمل (${entry.target}/${entry.target})" else "✓ Done (${entry.target}/${entry.target})"
            } else {
                if (settings.isArabic) "اضغط للعدّ  •  $doneCount / ${entry.target}" else "Tap Count  •  $doneCount / ${entry.target}"
            }

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_athkar).apply {
                    setInt(R.id.widget_athkar_root, "setBackgroundResource", glassBg)
                    setTextViewText(R.id.tv_athkar_header, "$periodLabel  •  $totalDone/${ATHKAR_DECK.size}")
                    setTextViewText(R.id.tv_athkar_toggle_period, switchLabel)
                    setTextViewText(R.id.tv_athkar_body, entry.textFor(period))
                    setTextViewText(R.id.btn_athkar_count, countLabel)

                    setOnClickPendingIntent(R.id.widget_athkar_root, openAppIntent)
                    setOnClickPendingIntent(R.id.tv_athkar_body, openAppIntent)
                    setOnClickPendingIntent(R.id.tv_athkar_toggle_period, broadcastPi(context, ACTION_TOGGLE_PERIOD, 301))
                    setOnClickPendingIntent(R.id.btn_athkar_prev, broadcastPi(context, ACTION_PREV, 302))
                    setOnClickPendingIntent(R.id.btn_athkar_count, broadcastPi(context, ACTION_TAP_COUNT, 303))
                    setOnClickPendingIntent(R.id.btn_athkar_next, broadcastPi(context, ACTION_NEXT, 304))
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
