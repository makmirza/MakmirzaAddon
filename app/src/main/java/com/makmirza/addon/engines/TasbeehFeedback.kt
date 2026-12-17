package com.makmirza.addon.engines

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class TasbeehMilestone { NONE, STEP_33, STEP_66, STEP_99, STEP_100, STEP_1000 }

object TasbeehFeedback {

    fun detectMilestone(sessionCount: Int, lifetimeCount: Long, target: Int): TasbeehMilestone {
        if (sessionCount <= 0) return TasbeehMilestone.NONE
        if (sessionCount % 1000 == 0 || (lifetimeCount > 0L && lifetimeCount % 1000L == 0L)) {
            return TasbeehMilestone.STEP_1000
        }
        if (sessionCount == 100 || (target > 0 && sessionCount % target == 0)) {
            return TasbeehMilestone.STEP_100
        }
        return when (sessionCount % 100) {
            33 -> TasbeehMilestone.STEP_33
            66 -> TasbeehMilestone.STEP_66
            99 -> TasbeehMilestone.STEP_99
            else -> TasbeehMilestone.NONE
        }
    }

    fun milestoneLabel(m: TasbeehMilestone, isArabic: Boolean): String? = when (m) {
        TasbeehMilestone.STEP_33 -> if (isArabic) "✨ أتممت ٣٣ — استمر بارك الله فيك" else "✨ 33 Reached — Keep Going"
        TasbeehMilestone.STEP_66 -> if (isArabic) "✨ أتممت ٦٦ — ما شاء الله" else "✨ 66 Reached — MashaAllah"
        TasbeehMilestone.STEP_99 -> if (isArabic) "✨ أتممت ٩٩ — اقتربت من المائة" else "✨ 99 Reached — Almost 100"
        TasbeehMilestone.STEP_100 -> if (isArabic) "🌟 أتممت ١٠٠ — تقبّل الله ذكرك" else "🌟 100 Completed — TaqabbalAllah"
        TasbeehMilestone.STEP_1000 -> if (isArabic) "🏆 إنجاز ١٠٠٠ تسبيحة — هنيئاً لك هذا الأجر!" else "🏆 1,000 Tasbeeh Milestone Achieved!"
        TasbeehMilestone.NONE -> null
    }

    fun trigger(context: Context, milestone: TasbeehMilestone, vibrate: Boolean, sound: Boolean) {
        if (vibrate) {
            val vib: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vib != null && vib.hasVibrator()) {
                val effect = when (milestone) {
                    TasbeehMilestone.NONE -> VibrationEffect.createOneShot(18L, 80)
                    TasbeehMilestone.STEP_33, TasbeehMilestone.STEP_66, TasbeehMilestone.STEP_99 ->
                        VibrationEffect.createWaveform(longArrayOf(0, 45, 55, 55), intArrayOf(0, 180, 0, 210), -1)
                    TasbeehMilestone.STEP_100 ->
                        VibrationEffect.createWaveform(longArrayOf(0, 65, 55, 65, 55, 130), intArrayOf(0, 200, 0, 220, 0, 255), -1)
                    TasbeehMilestone.STEP_1000 ->
                        VibrationEffect.createWaveform(longArrayOf(0, 90, 55, 90, 55, 90, 60, 240), intArrayOf(0, 220, 0, 230, 0, 240, 0, 255), -1)
                }
                try { vib.vibrate(effect) } catch (_: Throwable) { }
            }
        }

        if (sound) {
            try {
                val tone = when (milestone) {
                    TasbeehMilestone.NONE -> ToneGenerator.TONE_PROP_BEEP
                    TasbeehMilestone.STEP_33, TasbeehMilestone.STEP_66, TasbeehMilestone.STEP_99 -> ToneGenerator.TONE_PROP_ACK
                    TasbeehMilestone.STEP_100 -> ToneGenerator.TONE_PROP_BEEP2
                    TasbeehMilestone.STEP_1000 -> ToneGenerator.TONE_CDMA_CONFIRM
                }
                val dur = when (milestone) {
                    TasbeehMilestone.NONE -> 35
                    TasbeehMilestone.STEP_1000 -> 280
                    else -> 140
                }
                val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, if (milestone == TasbeehMilestone.NONE) 45 else 85)
                tg.startTone(tone, dur)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    try { tg.release() } catch (_: Throwable) { }
                }, dur + 120L)
            } catch (_: Throwable) { }
        }
    }
}
