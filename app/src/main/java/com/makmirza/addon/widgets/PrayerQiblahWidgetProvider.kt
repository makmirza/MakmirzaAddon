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
import com.makmirza.addon.data.PrayerReminderStore
import com.makmirza.addon.engines.PrayerCalculator
import com.makmirza.addon.engines.PrayerPhase
import com.makmirza.addon.engines.PrayerPhaseEngine
import com.makmirza.addon.engines.PrayerRingerManager
import com.makmirza.addon.engines.QiblaEngine
import com.makmirza.addon.receivers.PrayerTransitionReceiver
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking
import java.util.Locale
import kotlin.math.roundToInt

class PrayerQiblahWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private fun parseMorningMinutes(timeText: String, fallback: Int = 390): Int {
            val cleaned = timeText.trim().takeWhile { it.isDigit() || it == ':' }
            val parts = cleaned.split(":")
            if (parts.size < 2) return fallback
            val h = parts[0].toIntOrNull() ?: return fallback
            val m = parts[1].toIntOrNull() ?: return fallback
            return (h * 60 + m).coerceIn(240, 600)
        }

        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, PrayerQiblahWidgetProvider::class.java))
        ) {
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val rem = runBlocking { PrayerReminderStore.getSnapshot(context) }
            val snap = PrayerCalculator.compute(
                lat = settings.lat,
                lon = settings.lon,
                methodId = settings.prayerMethodId,
                hanafiAsr = settings.hanafiAsr,
                offsetsMin = settings.offsetsList(),
                highLatRuleId = settings.highLatRuleId
            )

            val nowMs = System.currentTimeMillis()
            val phaseSnap = PrayerPhaseEngine.evaluate(
                prayerMinutes = snap.prayerMinutes,
                nowMs = nowMs,
                iqamahDefaultMin = rem.iqamahDefaultMin,
                iqamahMaghribMin = rem.iqamahMaghribMin
            )

            // Safety-net: ensure ringer is restored if we are back in NEXT_PRAYER phase
            if (phaseSnap.phase == PrayerPhase.NEXT_PRAYER) {
                PrayerRingerManager.restoreSoundIfChangedByApp(context)
            }

            // Always schedule next phase transition & Duha alarm (even if widget not placed yet)
            PrayerTransitionReceiver.schedulePhaseTransition(context, phaseSnap)
            val sunriseMin = parseMorningMinutes(snap.sunriseText, fallback = 390)
            PrayerTransitionReceiver.scheduleDuha(context, sunriseMin + 20, rem.duhaReminderEnabled)

            if (ids.isEmpty()) return

            val qiblaDeg = QiblaEngine.bearingDegrees(settings.lat, settings.lon).roundToInt()
            val distKm = QiblaEngine.distanceKm(settings.lat, settings.lon).roundToInt()

            val prayerIntent = PendingIntent.getActivity(
                context, 103,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_PRAYER"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 2)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val qiblaIntent = PendingIntent.getActivity(
                context, 112,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_QIBLAH"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 2)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val colIds = intArrayOf(R.id.col_fajr, R.id.col_dhuhr, R.id.col_asr, R.id.col_maghrib, R.id.col_isha)
            val lblIds = intArrayOf(R.id.lbl_fajr, R.id.lbl_dhuhr, R.id.lbl_asr, R.id.lbl_maghrib, R.id.lbl_isha)
            val timeIds = intArrayOf(R.id.tv_fajr_time, R.id.tv_dhuhr_time, R.id.tv_asr_time, R.id.tv_maghrib_time, R.id.tv_isha_time)
            val labels = if (settings.isArabic) PrayerCalculator.namesAr else PrayerCalculator.namesEn
            val glassBg = when (settings.glassLevel) {
                0 -> R.drawable.bg_prayer_3d_box_clear
                2 -> R.drawable.bg_prayer_3d_box_deep
                else -> R.drawable.bg_prayer_3d_box_smoked
            }

            val activePName = if (settings.isArabic) {
                PrayerPhaseEngine.prayerNameAr(phaseSnap.prayerIndex)
            } else {
                PrayerPhaseEngine.prayerNameEn(phaseSnap.prayerIndex)
            }

            val remainingMs = (phaseSnap.targetEpochMs - nowMs).coerceAtLeast(1000L)
            val isCountdown = phaseSnap.phase == PrayerPhase.NEXT_PRAYER || phaseSnap.phase == PrayerPhase.IQAMAH_COUNTDOWN

            val heroLabel = when (phaseSnap.phase) {
                PrayerPhase.NEXT_PRAYER -> if (settings.isArabic) "الصلاة القادمة: $activePName" else "Next Prayer: $activePName"
                PrayerPhase.ADHAN_NOW -> PrayerPhaseEngine.adhanBanner(phaseSnap.prayerIndex, settings.isArabic)
                PrayerPhase.IQAMAH_COUNTDOWN -> if (settings.isArabic) "الإقامة ($activePName):" else "Iqamah ($activePName):"
                PrayerPhase.IQAMAH_NOW -> PrayerPhaseEngine.iqamahBanner(settings.isArabic)
            }

            val badgeText = when (phaseSnap.phase) {
                PrayerPhase.ADHAN_NOW -> if (settings.isArabic) "🕌 الآن" else "🕌 Now"
                PrayerPhase.IQAMAH_NOW -> {
                    val vib = PrayerRingerManager.isManagedVibrateActive(context)
                    if (vib) (if (settings.isArabic) "🔇 اهتزاز" else "🔇 Vibrate")
                    else (if (settings.isArabic) "🕌 إقامة" else "🕌 Iqamah")
                }
                else -> ""
            }

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_prayer_qiblah).apply {
                    setInt(R.id.widget_prayer_root, "setBackgroundResource", glassBg)
                    setTextViewText(R.id.tv_prayer_city, "📍 ${settings.activeCityName()}")
                    val qiblaText = if (settings.isArabic) "🕋 ${qiblaDeg}° • ${distKm} كم"
                                    else String.format(Locale.US, "🕋 %d° • %d km", qiblaDeg, distKm)
                    setTextViewText(R.id.tv_qibla_badge, qiblaText)

                    setTextViewText(R.id.tv_next_prayer_label, heroLabel)
                    if (isCountdown) {
                        setViewVisibility(R.id.chrono_next_prayer, View.VISIBLE)
                        setViewVisibility(R.id.tv_phase_badge, View.GONE)
                        val targetBase = SystemClock.elapsedRealtime() + remainingMs
                        setChronometerCountDown(R.id.chrono_next_prayer, true)
                        setChronometer(R.id.chrono_next_prayer, targetBase, "%s", true)
                        setTextColor(
                            R.id.chrono_next_prayer,
                            if (phaseSnap.phase == PrayerPhase.IQAMAH_COUNTDOWN) 0xFF34D399.toInt() else 0xFFFFDF6B.toInt()
                        )
                    } else {
                        setViewVisibility(R.id.chrono_next_prayer, View.GONE)
                        setChronometer(R.id.chrono_next_prayer, SystemClock.elapsedRealtime(), "%s", false)
                        setViewVisibility(R.id.tv_phase_badge, View.VISIBLE)
                        setTextViewText(R.id.tv_phase_badge, badgeText)
                    }

                    for (i in 0..4) {
                        setTextViewText(lblIds[i], labels[i])
                        setTextViewText(timeIds[i], snap.times[i])
                        val isHighlighted = i == phaseSnap.prayerIndex
                        setInt(colIds[i], "setBackgroundResource", if (isHighlighted) R.drawable.bg_prayer_tile_3d_active else R.drawable.bg_prayer_tile_3d)
                        setTextColor(lblIds[i], if (isHighlighted) 0xFFFFEA94.toInt() else 0xFFD8E2EF.toInt())
                        setTextColor(timeIds[i], 0xFFFFFFFF.toInt())
                    }

                    setOnClickPendingIntent(R.id.widget_prayer_root, prayerIntent)
                    setOnClickPendingIntent(R.id.tv_qibla_badge, qiblaIntent)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
