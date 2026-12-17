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
import com.makmirza.addon.data.QuranStore
import com.makmirza.addon.ui.MainActivity
import com.makmirza.addon.widgets.QuranWidgetProvider
import kotlinx.coroutines.runBlocking
import java.util.Calendar

class QuranReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val act = intent?.action ?: return
        if (act == ACTION_MARK_SESSION_DONE) {
            val slot = intent.getIntExtra("slot", 1)
            val pages = intent.getIntExtra("pages", 1).coerceAtLeast(1)
            runBlocking { QuranStore.advancePages(context, slot, pages) }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIF_ID)
            QuranWidgetProvider.updateAll(context)
            return
        }

        if (act == ACTION_FIRE_REMINDER) {
            val remIdx = intent.getIntExtra("remIdx", 0).coerceIn(0, 3)
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val state = runBlocking { QuranStore.getSnapshot(context) }
            if (state.remindersEnabled) {
                showGentleNotification(context, settings.isArabic, state.activeKhatmah(), remIdx)
                scheduleSlot(context, remIdx, state.reminderMinutes.getOrElse(remIdx) { 360 }, forceTomorrow = true)
            }
        }
    }

    private fun showGentleNotification(
        context: Context,
        isArabic: Boolean,
        khatmah: com.makmirza.addon.data.KhatmahSlot,
        remIdx: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(
            CHANNEL_ID,
            if (isArabic) "تذكير ورد القرآن الكريم" else "Gentle Quran Khatmah Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = if (isArabic) "٤ تذكيرات لطيفة لمتابعة ورد الختمة اليومي"
                          else "4 gentle daily reminders for your Quran Khatmah reading"
        }
        nm.createNotificationChannel(ch)

        val surah = khatmah.surah()
        val sessionPages = khatmah.pagesPerReminder().coerceAtLeast(1)
        val openPi = PendingIntent.getActivity(
            context, 810,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("tab", 8)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val donePi = PendingIntent.getBroadcast(
            context, 820 + remIdx,
            Intent(context, QuranReminderReceiver::class.java).apply {
                action = ACTION_MARK_SESSION_DONE
                putExtra("slot", khatmah.slotNumber)
                putExtra("pages", sessionPages)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isArabic) {
            "📖 تذكير الورد (${remIdx + 1}/4) — ختمة ${khatmah.slotNumber}"
        } else {
            "📖 Gentle Quran Reminder (${remIdx + 1}/4) — Khatmah ${khatmah.slotNumber}"
        }
        val body = if (isArabic) {
            "توقفت عند سورة ${surah.nameAr} (آية ${khatmah.ayahNum} • ص ${khatmah.currentPage}) • برواية ${khatmah.qiraah().riwayahAr}. ورد الجلسة: $sessionPages صفحات."
        } else {
            "Stopped at Surah ${surah.nameEn} (Ayah ${khatmah.ayahNum} • p.${khatmah.currentPage}) • ${khatmah.qiraah().labelEn}. Session goal: $sessionPages pages."
        }
        val actionLabel = if (isArabic) "✓ أتممت الجلسة (+$sessionPages ص)" else "✓ Mark Done (+$sessionPages p)"

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPi)
            .addAction(0, actionLabel, donePi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        nm.notify(NOTIF_ID, notif)
    }

    companion object {
        const val CHANNEL_ID = "makmirza_quran_gentle_reminders"
        const val NOTIF_ID = 9044
        const val ACTION_FIRE_REMINDER = "com.makmirza.addon.QURAN_REMINDER_FIRE"
        const val ACTION_MARK_SESSION_DONE = "com.makmirza.addon.QURAN_REMINDER_DONE"

        fun scheduleAll(context: Context) {
            val state = runBlocking { QuranStore.getSnapshot(context) }
            if (!state.remindersEnabled) {
                cancelAll(context)
                return
            }
            state.reminderMinutes.forEachIndexed { idx, mins ->
                scheduleSlot(context, idx, mins, forceTomorrow = false)
            }
        }

        fun cancelAll(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            for (idx in 0..3) {
                val pi = reminderPi(context, idx)
                try { am.cancel(pi) } catch (_: Throwable) { }
            }
        }

        private fun scheduleSlot(context: Context, idx: Int, minsOfDay: Int, forceTomorrow: Boolean) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, (minsOfDay / 60).coerceIn(0, 23))
                set(Calendar.MINUTE, (minsOfDay % 60).coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (forceTomorrow || timeInMillis <= System.currentTimeMillis() + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, reminderPi(context, idx))
            } catch (_: Throwable) { }
        }

        private fun reminderPi(context: Context, idx: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, 840 + idx,
                Intent(context, QuranReminderReceiver::class.java).apply {
                    action = ACTION_FIRE_REMINDER
                    putExtra("remIdx", idx)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
