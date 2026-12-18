package com.makmirza.addon.engines

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.makmirza.addon.R
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

enum class PrayerSoundMode(val id: Int, val labelEn: String, val labelAr: String) {
    OFF(0, "No Reminder", "بدون تذكير"),
    ALERT(1, "Alert Tone", "تنبيه عادي"),
    VOICE_MALE(2, "Male Voice", "صوت رجل"),
    VOICE_FEMALE(3, "Female Voice", "صوت امرأة"),
    MP3_AUDIO(4, "Adhan / Iqamah MP3", "تكبيرات الأذان والإقامة");

    companion object {
        fun fromId(id: Int): PrayerSoundMode = entries.firstOrNull { it.id == id } ?: OFF
    }
}

object PrayerAudioEngine {
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null

    private fun resolveAudioAttributes(context: Context, playThroughVibrate: Boolean): AudioAttributes {
        val usage = if (playThroughVibrate) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val mediaVol = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
            if (mediaVol > 0) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_NOTIFICATION
        }
        return AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    fun playPrayerReminder(
        context: Context,
        mode: PrayerSoundMode,
        prayerIndex: Int,
        isIqamah: Boolean,
        isArabic: Boolean,
        playThroughVibrate: Boolean = false,
        onFinished: () -> Unit = {}
    ) {
        val fired = AtomicBoolean(false)
        fun finishOnce() {
            if (fired.compareAndSet(false, true)) {
                mainHandler.post { onFinished() }
            }
        }

        when (mode) {
            PrayerSoundMode.OFF -> finishOnce()
            PrayerSoundMode.ALERT -> mainHandler.postDelayed({ finishOnce() }, 1200L)
            PrayerSoundMode.VOICE_MALE -> {
                val text = if (isIqamah) {
                    PrayerPhaseEngine.iqamahAnnouncement(prayerIndex, isArabic)
                } else {
                    PrayerPhaseEngine.adhanAnnouncement(prayerIndex, isArabic)
                }
                mainHandler.postDelayed({ finishOnce() }, 8500L)
                speakTts(context, text, isArabic, female = false, playThroughVibrate = playThroughVibrate, onFinished = ::finishOnce)
            }
            PrayerSoundMode.VOICE_FEMALE -> {
                val text = if (isIqamah) {
                    PrayerPhaseEngine.iqamahAnnouncement(prayerIndex, isArabic)
                } else {
                    PrayerPhaseEngine.adhanAnnouncement(prayerIndex, isArabic)
                }
                mainHandler.postDelayed({ finishOnce() }, 8500L)
                speakTts(context, text, isArabic, female = true, playThroughVibrate = playThroughVibrate, onFinished = ::finishOnce)
            }
            PrayerSoundMode.MP3_AUDIO -> {
                val resId = if (isIqamah) R.raw.iqamah else R.raw.azan_takbir
                mainHandler.postDelayed({ finishOnce() }, 8500L)
                playRawMp3(context, resId, playThroughVibrate = playThroughVibrate, onFinished = ::finishOnce)
            }
        }
    }

    fun playRawMp3(
        context: Context,
        rawResId: Int,
        playThroughVibrate: Boolean = false,
        onFinished: () -> Unit = {}
    ) {
        stopAll()
        val appCtx = context.applicationContext
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(resolveAudioAttributes(appCtx, playThroughVibrate))
            }
            appCtx.resources.openRawResourceFd(rawResId)?.use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.setOnCompletionListener { player ->
                synchronized(lock) {
                    if (mediaPlayer === player) mediaPlayer = null
                }
                try { player.release() } catch (_: Throwable) { }
                onFinished()
            }
            mp.setOnErrorListener { player, _, _ ->
                synchronized(lock) {
                    if (mediaPlayer === player) mediaPlayer = null
                }
                try { player.release() } catch (_: Throwable) { }
                onFinished()
                true
            }
            mp.prepare()
            synchronized(lock) { mediaPlayer = mp }
            mp.start()
        } catch (_: Throwable) {
            stopAll()
            onFinished()
        }
    }

    fun speakTts(
        context: Context,
        text: String,
        isArabic: Boolean,
        female: Boolean,
        playThroughVibrate: Boolean = false,
        onFinished: () -> Unit = {}
    ) {
        stopAll()
        val appCtx = context.applicationContext
        var engineRef: TextToSpeech? = null
        val engine = TextToSpeech(appCtx) { status ->
            val active = engineRef ?: return@TextToSpeech
            if (status != TextToSpeech.SUCCESS) {
                try { active.shutdown() } catch (_: Throwable) { }
                onFinished()
                return@TextToSpeech
            }
            try {
                val targetLocale = if (isArabic) Locale.forLanguageTag("ar-SA") else Locale.US
                active.language = targetLocale

                val voices = active.voices?.filter {
                    it.locale?.language.equals(targetLocale.language, ignoreCase = true)
                }.orEmpty()

                val preferred = if (female) {
                    voices.firstOrNull { v ->
                        val n = v.name.lowercase(Locale.US)
                        n.contains("female") || n.contains("wavenet-a") || n.contains("wavenet-d") ||
                            n.contains("arc") || n.contains("ard") || n.contains("-f-") || n.contains("#female")
                    }
                } else {
                    voices.firstOrNull { v ->
                        val n = v.name.lowercase(Locale.US)
                        (n.contains("male") && !n.contains("female")) || n.contains("wavenet-b") ||
                            n.contains("wavenet-c") || n.contains("arb") || n.contains("-m-") || n.contains("#male")
                    }
                }

                if (preferred != null) {
                    active.voice = preferred
                    active.setPitch(1.0f)
                } else {
                    active.setPitch(if (female) 1.15f else 0.88f)
                }
                active.setSpeechRate(0.95f)
                active.setAudioAttributes(resolveAudioAttributes(appCtx, playThroughVibrate))
                active.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        shutdownTts(active)
                        onFinished()
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        shutdownTts(active)
                        onFinished()
                    }
                })
                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "makmirza_prayer_tts")
                }
                active.speak(text, TextToSpeech.QUEUE_FLUSH, params, "makmirza_prayer_tts")
            } catch (_: Throwable) {
                shutdownTts(active)
                onFinished()
            }
        }
        engineRef = engine
        synchronized(lock) { tts = engine }
    }

    private fun shutdownTts(instance: TextToSpeech) {
        synchronized(lock) {
            if (tts === instance) tts = null
        }
        try { instance.stop() } catch (_: Throwable) { }
        try { instance.shutdown() } catch (_: Throwable) { }
    }

    fun stopAll() {
        synchronized(lock) {
            try { mediaPlayer?.stop() } catch (_: Throwable) { }
            try { mediaPlayer?.release() } catch (_: Throwable) { }
            mediaPlayer = null

            try { tts?.stop() } catch (_: Throwable) { }
            try { tts?.shutdown() } catch (_: Throwable) { }
            tts = null
        }
    }
}
