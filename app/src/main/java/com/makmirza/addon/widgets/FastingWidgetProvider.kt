package com.makmirza.addon.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.makmirza.addon.R
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.FastingStore
import com.makmirza.addon.engines.DietPlanEngine
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import com.makmirza.addon.renderers.FastingRingRenderer
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt

class FastingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_FAST) {
            runBlocking { FastingStore.toggleFast(context) }
            TasbeehFeedback.trigger(context, TasbeehMilestone.STEP_33, vibrate = true, sound = false)
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_TOGGLE_FAST = "com.makmirza.addon.FASTING_TOGGLE"

        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, FastingWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val state = runBlocking { FastingStore.getSnapshot(context) }
            val ramadanWin = if (state.ramadanMode) {
                DietPlanEngine.computeRamadanWindow(settings.lat, settings.lon, state)
            } else null

            val progress = if (ramadanWin != null) ramadanWin.progressFraction else state.progressFraction()
            val preset = state.preset()
            val hrs = state.effectiveTargetHours()
            val ringBmp = FastingRingRenderer.renderRing(progress, state.isFasting)

            val glassBg = when (settings.glassLevel) {
                0 -> R.drawable.bg_prayer_3d_box_clear
                2 -> R.drawable.bg_prayer_3d_box_deep
                else -> R.drawable.bg_prayer_3d_box_smoked
            }

            val openIntent = PendingIntent.getActivity(
                context, 118,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_FASTING"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 7)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val togglePi = PendingIntent.getBroadcast(
                context, 318,
                Intent(context, FastingWidgetProvider::class.java).apply { action = ACTION_TOGGLE_FAST },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val pctInt = (progress * 100f).roundToInt()

            val badgeText = if (ramadanWin != null) {
                if (settings.isArabic) "رمضان • المغرب ${ramadanWin.maghribFormatted}"
                else "RAMADAN • ${ramadanWin.maghribFormatted}"
            } else {
                if (settings.isArabic) "صيام ${if (preset == com.makmirza.addon.data.FastingPreset.CUSTOM) "${hrs}س" else preset.labelAr}"
                else "IF ${if (preset == com.makmirza.addon.data.FastingPreset.CUSTOM) "${hrs}h" else preset.labelEn}"
            }

            val pctText = if (ramadanWin != null) {
                if (state.isFasting) {
                    if (ramadanWin.remainingMs <= 0L) {
                        if (settings.isArabic) "حان الإفطار!" else "Iftar Time!"
                    } else {
                        "$pctInt% | ${ramadanWin.maghribFormatted}"
                    }
                } else {
                    if (settings.isArabic) "المغرب ${ramadanWin.maghribFormatted}" else "Maghrib ${ramadanWin.maghribFormatted}"
                }
            } else {
                if (state.isFasting) {
                    "$pctInt% | ${hrs}h"
                } else if (settings.isArabic) {
                    "الهدف $hrs س"
                } else {
                    "Goal ${hrs}h"
                }
            }

            val btnText = if (state.isFasting) {
                if (settings.isArabic) "إنهاء الصيام" else "End Fast"
            } else {
                if (settings.isArabic) "بدء الصيام" else "Start Fast"
            }

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_fasting).apply {
                    setInt(R.id.widget_fasting_root, "setBackgroundResource", glassBg)
                    setTextViewText(R.id.tv_fasting_badge, badgeText)
                    setImageViewBitmap(R.id.iv_fasting_ring, ringBmp)
                    setTextViewText(R.id.tv_fasting_pct, pctText)
                    setTextViewText(R.id.btn_fasting_toggle, btnText)

                    if (state.isFasting) {
                        setViewVisibility(R.id.chrono_fasting, View.VISIBLE)
                        setViewVisibility(R.id.tv_fasting_idle, View.GONE)
                        if (ramadanWin != null) {
                            setChronometerCountDown(R.id.chrono_fasting, true)
                            setChronometer(
                                R.id.chrono_fasting,
                                SystemClock.elapsedRealtime() + ramadanWin.remainingMs,
                                "%s",
                                ramadanWin.remainingMs > 0L
                            )
                        } else {
                            val elapsed = state.elapsedMillis()
                            setChronometerCountDown(R.id.chrono_fasting, false)
                            setChronometer(R.id.chrono_fasting, SystemClock.elapsedRealtime() - elapsed, "%s", true)
                        }
                    } else {
                        setViewVisibility(R.id.chrono_fasting, View.GONE)
                        setViewVisibility(R.id.tv_fasting_idle, View.VISIBLE)
                        setTextViewText(R.id.tv_fasting_idle, if (settings.isArabic) "جاهز" else "READY")
                        setChronometer(R.id.chrono_fasting, SystemClock.elapsedRealtime(), "%s", false)
                    }

                    setOnClickPendingIntent(R.id.widget_fasting_root, openIntent)
                    setOnClickPendingIntent(R.id.btn_fasting_toggle, togglePi)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
