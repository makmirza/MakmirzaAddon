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
import com.makmirza.addon.data.MedicationStore
import com.makmirza.addon.receivers.MedicationAlarmReceiver
import com.makmirza.addon.ui.MedicationActivity
import kotlinx.coroutines.runBlocking

class MedicationWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
        MedicationAlarmReceiver.scheduleNext(context)
    }

    companion object {
        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, MedicationWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val nowMs = System.currentTimeMillis()
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val medState = runBlocking { MedicationStore.getSnapshot(context) }
            val isAr = settings.isArabic

            val dueNow = medState.dueNowDoses(nowMs)
            val nextDose = medState.nextUpcomingDose(nowMs)

            val glassBg = when (settings.glassLevel) {
                0 -> R.drawable.bg_prayer_3d_box_clear
                2 -> R.drawable.bg_prayer_3d_box_deep
                else -> R.drawable.bg_prayer_3d_box_smoked
            }

            val openPi = PendingIntent.getActivity(
                context, 821,
                Intent(context, MedicationActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_MEDICATIONS"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_medication).apply {
                    setInt(R.id.widget_med_root, "setBackgroundResource", glassBg)
                    setOnClickPendingIntent(R.id.widget_med_root, openPi)
                    setOnClickPendingIntent(R.id.tv_med_cta, openPi)

                    when {
                        dueNow.isNotEmpty() -> {
                            setTextViewText(R.id.tv_med_badge, if (isAr) "💊 حان موعد الدواء" else "💊 DOSE DUE")
                            setViewVisibility(R.id.chrono_med_countdown, View.GONE)
                            setViewVisibility(R.id.tv_med_status_main, View.VISIBLE)
                            setTextViewText(
                                R.id.tv_med_status_main,
                                if (isAr) "مستحق الآن (${dueNow.size})" else "DUE NOW (${dueNow.size})"
                            )
                            setTextColor(R.id.tv_med_status_main, 0xFFFBBF24.toInt())
                            setTextViewText(
                                R.id.tv_med_sub,
                                if (isAr) "اضغط لعرض الجرعات" else "Tap to view due doses"
                            )
                            setTextViewText(R.id.tv_med_cta, if (isAr) "عرض الأدوية" else "View Due")
                        }
                        nextDose != null -> {
                            val remMs = (nextDose.triggerAtMs - nowMs).coerceAtLeast(0L)
                            setTextViewText(R.id.tv_med_badge, if (isAr) "💊 الجرعة القادمة" else "💊 NEXT DOSE")
                            if (remMs <= 24L * 3_600_000L) {
                                setViewVisibility(R.id.chrono_med_countdown, View.VISIBLE)
                                setViewVisibility(R.id.tv_med_status_main, View.GONE)
                                setChronometerCountDown(R.id.chrono_med_countdown, true)
                                setChronometer(
                                    R.id.chrono_med_countdown,
                                    SystemClock.elapsedRealtime() + remMs,
                                    "%s",
                                    true
                                )
                            } else {
                                val hrs = remMs / 3_600_000L
                                setViewVisibility(R.id.chrono_med_countdown, View.GONE)
                                setViewVisibility(R.id.tv_med_status_main, View.VISIBLE)
                                setTextViewText(R.id.tv_med_status_main, if (isAr) "$hrs ساعة" else "${hrs}h")
                                setTextColor(R.id.tv_med_status_main, 0xFFFFFFFF.toInt())
                            }
                            setTextViewText(
                                R.id.tv_med_sub,
                                if (isAr) "الموعد ${nextDose.formattedTime()}" else "At ${nextDose.formattedTime()}"
                            )
                            setTextViewText(R.id.tv_med_cta, if (isAr) "الجدول اليومي" else "Open Schedule")
                        }
                        else -> {
                            setTextViewText(R.id.tv_med_badge, if (isAr) "💊 الأدوية" else "💊 MEDICATIONS")
                            setViewVisibility(R.id.chrono_med_countdown, View.GONE)
                            setViewVisibility(R.id.tv_med_status_main, View.VISIBLE)
                            setTextViewText(R.id.tv_med_status_main, if (isAr) "لا توجد أدوية" else "NONE ACTIVE")
                            setTextColor(R.id.tv_med_status_main, 0xFF7DD3FC.toInt())
                            setTextViewText(R.id.tv_med_sub, if (isAr) "اضغط لإضافة دواء" else "Tap to add meds")
                            setTextViewText(R.id.tv_med_cta, if (isAr) "+ إضافة" else "+ Add Med")
                        }
                    }
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
