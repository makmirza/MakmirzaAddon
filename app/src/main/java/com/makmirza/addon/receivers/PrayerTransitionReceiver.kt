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
import com.makmirza.addon.data.PrayerReminderStore
import com.makmirza.addon.engines.PrayerAudioEngine
import com.makmirza.addon.engines.PrayerPhase
import com.makmirza.addon.engines.PrayerPhaseEngine
import com.makmirza.addon.engines.PrayerPhaseSnapshot
import com.makmirza.addon.engines.PrayerRingerManager
import com.makmirza.addon.engines.PrayerSoundMode
import com.makmirza.addon.ui.MainActivity
import com.makmirza.addon.widgets.PrayerQiblahWidgetProvider
import kotlinx.coroutines.runBlocking
import java.util.Calendar

class PrayerTransitionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val act = intent?.action ?: ACTION_PRAYER_PHASE
        when (act) {
            ACTION_STOP_AUDIO -> {
                PrayerAudioEngine.stopAll()
                return
            }
            ACTION_DUHA_REMINDER -> {
                handleDuhaReminder(context)
                return
            }
            else -> {
                val eventType = intent?.getStringExtra(EXTRA_EVENT_TYPE) ?: ""
                val prayerIdx = intent?.getIntExtra(EXTRA_PRAYER_IDX, -1) ?: -1
                handlePhaseEvent(context, eventType, prayerIdx)
                PrayerQiblahWidgetProvider.updateAll(context)
            }
        }
    }

    private fun handlePhaseEvent(context: Context, eventType: String, prayerIdx: Int) {
        val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
        val rem = runBlocking { PrayerReminderStore.getSnapshot(context) }
        val mode = rem.soundMode()

        when (eventType) {
            EVENT_ADHAN_START -> {
                if (prayerIdx in 0..4 && rem.isPrayerEnabled(prayerIdx) && mode != PrayerSoundMode.OFF) {
                    val title = PrayerPhaseEngine.adhanBanner(prayerIdx, settings.isArabic)
                    val iqMin = PrayerPhaseEngine.iqamahMinutesFor(prayerIdx, rem.iqamahDefaultMin, rem.iqamahMaghribMin)
                    val body = if (settings.isArabic) {
                        "تُقام الصلاة بعد $iqMin دقيقة — ${settings.activeCityName()}"
                    } else {
                        "Iqamah in $iqMin min — ${settings.activeCityName()}"
                    }
                    postPrayerNotification(
                        context = context,
                        notifId = NOTIF_ID_ADHAN,
                        title = title,
                        body = body,
                        isArabic = settings.isArabic,
                        useSystemAlertSound = (mode == PrayerSoundMode.ALERT),
                        showStopAction = (mode == PrayerSoundMode.MP3_AUDIO || mode == PrayerSoundMode.VOICE_MALE || mode == PrayerSoundMode.VOICE_FEMALE)
                    )
                    PrayerAudioEngine.playPrayerReminder(
                        context = context,
                        mode = mode,
                        prayerIndex = prayerIdx,
                        isIqamah = false,
                        isArabic = settings.isArabic
                    )
                }
            }

            EVENT_IQAMAH_START -> {
                val shouldVibrate = rem.autoVibrateDuringPrayer && (prayerIdx !in 0..4 || rem.isPrayerEnabled(prayerIdx))
                val shouldNotify = prayerIdx in 0..4 && rem.isPrayerEnabled(prayerIdx) && rem.iqamahReminderEnabled && mode != PrayerSoundMode.OFF

                if (shouldNotify) {
                    val pName = if (settings.isArabic) PrayerPhaseEngine.prayerNameAr(prayerIdx) else PrayerPhaseEngine.prayerNameEn(prayerIdx)
                    val title = PrayerPhaseEngine.iqamahBanner(settings.isArabic)
                    val body = if (settings.isArabic) {
                        "ستقام صلاة $pName الآن" + if (shouldVibrate) " • تم تحويل الهاتف إلى الاهتزاز لمدة ١٥ دقيقة" else ""
                    } else {
                        "Iqamah for $pName is now" + if (shouldVibrate) " • Phone set to vibrate for 15 min" else ""
                    }
                    postPrayerNotification(
                        context = context,
                        notifId = NOTIF_ID_IQAMAH,
                        title = title,
                        body = body,
                        isArabic = settings.isArabic,
                        useSystemAlertSound = (mode == PrayerSoundMode.ALERT),
                        showStopAction = (mode == PrayerSoundMode.MP3_AUDIO || mode == PrayerSoundMode.VOICE_MALE || mode == PrayerSoundMode.VOICE_FEMALE)
                    )
                    PrayerAudioEngine.playPrayerReminder(
                        context = context,
                        mode = mode,
                        prayerIndex = prayerIdx,
                        isIqamah = true,
                        isArabic = settings.isArabic,
                        onFinished = {
                            if (shouldVibrate) {
                                PrayerRingerManager.enterPrayerVibrate(context)
                            }
                        }
                    )
                } else if (shouldVibrate) {
                    PrayerRingerManager.enterPrayerVibrate(context)
                }
            }

            EVENT_IQAMAH_END -> {
                PrayerRingerManager.restoreSoundIfChangedByApp(context)
            }
        }
    }

    private fun handleDuhaReminder(context: Context) {
        val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
        val rem = runBlocking { PrayerReminderStore.getSnapshot(context) }
        if (!rem.duhaReminderEnabled) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, nm, settings.isArabic)

        val openPi = openPrayerTabPi(context, 712)
        val title = if (settings.isArabic) "☀️ دخل وقت صلاة الضحى" else "☀️ Duha Prayer Time"
        val body = if (settings.isArabic) {
            "صلاة الأوابين — ركعتان على الأقل في وقت الضحى المبارك."
        } else {
            "Time for Duha prayer — even two rak'ahs carry immense reward."
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_DUHA)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        nm.notify(NOTIF_ID_DUHA, notif)

        // Reschedule for tomorrow
        PrayerQiblahWidgetProvider.updateAll(context)
    }

    private fun postPrayerNotification(
        context: Context,
        notifId: Int,
        title: String,
        body: String,
        isArabic: Boolean,
        useSystemAlertSound: Boolean,
        showStopAction: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, nm, isArabic)

        val channelId = if (useSystemAlertSound) CHANNEL_PRAYER_ALERT else CHANNEL_PRAYER_VOICE
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPrayerTabPi(context, 710 + notifId % 10))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        if (showStopAction) {
            val stopPi = PendingIntent.getBroadcast(
                context, 709,
                Intent(context, PrayerTransitionReceiver::class.java).apply { action = ACTION_STOP_AUDIO },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, if (isArabic) "إيقاف الصوت" else "Stop Audio", stopPi)
        }
        nm.notify(notifId, builder.build())
    }

    private fun openPrayerTabPi(context: Context, reqCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context, reqCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("tab", 2)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        const val CHANNEL_PRAYER_ALERT = "makmirza_prayer_alert_ch"
        const val CHANNEL_PRAYER_VOICE = "makmirza_prayer_voice_ch"
        const val CHANNEL_DUHA = "makmirza_duha_reminder_ch"

        private const val NOTIF_ID_ADHAN = 9101
        private const val NOTIF_ID_IQAMAH = 9102
        private const val NOTIF_ID_DUHA = 9103

        const val ACTION_PRAYER_PHASE = "com.makmirza.addon.PRAYER_TRANSITION"
        const val ACTION_DUHA_REMINDER = "com.makmirza.addon.DUHA_REMINDER"
        const val ACTION_STOP_AUDIO = "com.makmirza.addon.STOP_PRAYER_AUDIO"

        private const val EXTRA_EVENT_TYPE = "event_type"
        private const val EXTRA_PRAYER_IDX = "prayer_idx"

        private const val EVENT_ADHAN_START = "ADHAN_START"
        private const val EVENT_IQAMAH_COUNTDOWN = "IQAMAH_COUNTDOWN"
        private const val EVENT_IQAMAH_START = "IQAMAH_START"
        private const val EVENT_IQAMAH_END = "IQAMAH_END"

        fun ensureChannels(context: Context, nm: NotificationManager, isArabic: Boolean) {
            val alertCh = NotificationChannel(
                CHANNEL_PRAYER_ALERT,
                if (isArabic) "تنبيهات الصلاة والإقامة" else "Prayer & Iqamah Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = if (isArabic) "إشعارات الصلاة والإقامة بنغمة النظام" else "Prayer & Iqamah notifications with system alert tone"
            }
            val voiceCh = NotificationChannel(
                CHANNEL_PRAYER_VOICE,
                if (isArabic) "تذكير الصلاة الصوتي / MP3" else "Prayer Voice & Audio Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null)
                description = if (isArabic) "إشعارات الأذان والإقامة بالصوت المدمج أو النطق" else "Silent banner paired with voice TTS or bundled MP3 audio"
            }
            val duhaCh = NotificationChannel(
                CHANNEL_DUHA,
                if (isArabic) "تذكير صلاة الضحى" else "Duha Prayer Reminder",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = if (isArabic) "تنبيه دخول وقت صلاة الضحى بنغمة النظام" else "Duha prayer notification with customizable system sound"
            }
            nm.createNotificationChannel(alertCh)
            nm.createNotificationChannel(voiceCh)
            nm.createNotificationChannel(duhaCh)
        }

        fun schedulePhaseTransition(context: Context, snap: PrayerPhaseSnapshot) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val nextEvent = when (snap.phase) {
                PrayerPhase.NEXT_PRAYER -> EVENT_ADHAN_START
                PrayerPhase.ADHAN_NOW -> EVENT_IQAMAH_COUNTDOWN
                PrayerPhase.IQAMAH_COUNTDOWN -> EVENT_IQAMAH_START
                PrayerPhase.IQAMAH_NOW -> EVENT_IQAMAH_END
            }
            val intent = Intent(context, PrayerTransitionReceiver::class.java).apply {
                action = ACTION_PRAYER_PHASE
                putExtra(EXTRA_EVENT_TYPE, nextEvent)
                putExtra(EXTRA_PRAYER_IDX, snap.prayerIndex)
            }
            val pi = PendingIntent.getBroadcast(
                context, 707, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = (snap.nextTransitionMs + 1000L).coerceAtLeast(System.currentTimeMillis() + 5000L)
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } catch (_: Throwable) { }
        }

        fun scheduleDuha(context: Context, duhaMinOfDay: Int, enabled: Boolean) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                context, 708,
                Intent(context, PrayerTransitionReceiver::class.java).apply { action = ACTION_DUHA_REMINDER },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (!enabled) {
                try { am.cancel(pi) } catch (_: Throwable) { }
                return
            }
            val safeMin = duhaMinOfDay.coerceIn(240, 660)
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, safeMin / 60)
                set(Calendar.MINUTE, safeMin % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis() + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } catch (_: Throwable) { }
        }

        // Kept for backward compatibility
        fun scheduleNext(context: Context, remainingMillis: Long) {
            if (remainingMillis <= 0L) return
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                context, 707,
                Intent(context, PrayerTransitionReceiver::class.java).apply { action = ACTION_PRAYER_PHASE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + remainingMillis + 2500L, pi)
            } catch (_: Throwable) { }
        }
    }
}
