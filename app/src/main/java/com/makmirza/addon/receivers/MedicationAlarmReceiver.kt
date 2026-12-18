package com.makmirza.addon.receivers

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.makmirza.addon.R
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.MedicationStore
import com.makmirza.addon.ui.MedicationActivity
import com.makmirza.addon.widgets.MedicationWidgetProvider
import kotlinx.coroutines.runBlocking

class MedicationAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val nowMs = System.currentTimeMillis()
        val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
        val medState = runBlocking { MedicationStore.getSnapshot(context) }

        val dueJustNow = medState.dueNowDoses(nowMs).filter { dose ->
            val diff = nowMs - dose.triggerAtMs
            diff in -90_000L..(10 * 60_000L)
        }

        if (dueJustNow.isNotEmpty() && shouldNotifyOnce(context, dueJustNow.first().triggerAtMs)) {
            postMedicationNotification(context, dueJustNow, settings.isArabic)
        }

        MedicationWidgetProvider.updateAll(context)
        scheduleNext(context)
    }

    private fun shouldNotifyOnce(context: Context, triggerMs: Long): Boolean {
        val minuteBucket = triggerMs / 60_000L
        val prefs = context.getSharedPreferences("makmirza_med_alarm_dedup", Context.MODE_PRIVATE)
        val lastBucket = prefs.getLong("last_bucket", -1L)
        if (lastBucket == minuteBucket) return false
        prefs.edit().putLong("last_bucket", minuteBucket).apply()
        return true
    }

    private fun postMedicationNotification(
        context: Context,
        doses: List<com.makmirza.addon.data.ScheduledDose>,
        isArabic: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(
            CHANNEL_MEDICATION,
            if (isArabic) "تذكير مواعيد الأدوية" else "Medication Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = if (isArabic) "تنبيهات مواعيد الجرعات الدوائية" else "Scheduled medication dose reminders"
        }
        nm.createNotificationChannel(ch)

        val openPi = PendingIntent.getActivity(
            context, 819,
            Intent(context, MedicationActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isArabic) {
            if (doses.size == 1) "💊 حان موعد دوائك الآن" else "💊 حان موعد ${doses.size} أدوية الآن"
        } else {
            if (doses.size == 1) "💊 Medication Dose Due Now" else "💊 ${doses.size} Medication Doses Due Now"
        }

        val summary = doses.joinToString("\n") { d ->
            val dosePart = if (d.medication.dose.isNotBlank()) " (${d.medication.dose})" else ""
            "• ${d.medication.name}$dosePart — ${d.formattedTime()}"
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_MEDICATION)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(summary.lines().firstOrNull() ?: title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        nm.notify(NOTIF_ID_MEDICATION, notif)
    }

    companion object {
        const val ACTION_MED_REMINDER = "com.makmirza.addon.MEDICATION_REMINDER"
        private const val CHANNEL_MEDICATION = "makmirza_medication_ch"
        private const val NOTIF_ID_MEDICATION = 9210

        fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                context, 820,
                Intent(context, MedicationAlarmReceiver::class.java).apply { action = ACTION_MED_REMINDER },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val state = runBlocking { MedicationStore.getSnapshot(context) }
            val next = state.nextUpcomingDose(System.currentTimeMillis())
            if (next == null) {
                try { am.cancel(pi) } catch (_: Throwable) { }
                return
            }

            val triggerAt = (next.triggerAtMs + 1000L).coerceAtLeast(System.currentTimeMillis() + 5000L)
            try {
                if (PrayerTransitionReceiver.canScheduleExact(context)) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } catch (_: Throwable) {
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } catch (_: Throwable) { }
            }
        }
    }
}
