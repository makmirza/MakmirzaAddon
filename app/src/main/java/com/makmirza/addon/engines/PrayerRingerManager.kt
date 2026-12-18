package com.makmirza.addon.engines

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class RingerSwitchResult {
    SWITCHED_TO_VIBRATE,
    RESTORED_TO_RING,
    ALREADY_VIBRATE_OR_SILENT,
    BLOCKED_BY_SYSTEM,
    FAILED
}

object PrayerRingerManager {
    private const val PREFS_NAME = "makmirza_prayer_ringer_state"
    private const val KEY_CHANGED_BY_APP = "changed_to_vibrate_by_app"
    private const val KEY_PREV_RING_VOL = "prev_ring_stream_vol"

    fun hasPolicyAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return nm?.isNotificationPolicyAccessGranted == true
    }

    fun getCurrentRingerMode(context: Context): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    }

    fun currentModeLabel(context: Context, isArabic: Boolean): String = when (getCurrentRingerMode(context)) {
        AudioManager.RINGER_MODE_NORMAL -> if (isArabic) "رنين 🔔" else "Ring 🔔"
        AudioManager.RINGER_MODE_VIBRATE -> if (isArabic) "اهتزاز 📳" else "Vibrate 📳"
        else -> if (isArabic) "صامت 🔇" else "Silent 🔇"
    }

    fun isManagedVibrateActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CHANGED_BY_APP, false)

    private fun pulseFeedback(context: Context) {
        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vib?.vibrate(VibrationEffect.createOneShot(70L, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Throwable) { }
    }

    /**
     * Switches system ringer directly from NORMAL (Ring) to VIBRATE (visible Vibrate icon in system bar).
     * Never activates Do Not Disturb. If already on Vibrate or Silent, leaves it untouched.
     */
    fun enterPrayerVibrate(context: Context): RingerSwitchResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return RingerSwitchResult.FAILED
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentMode = am.ringerMode

        if (currentMode != AudioManager.RINGER_MODE_NORMAL) {
            if (!prefs.getBoolean(KEY_CHANGED_BY_APP, false)) {
                prefs.edit().putBoolean(KEY_CHANGED_BY_APP, false).apply()
            }
            return RingerSwitchResult.ALREADY_VIBRATE_OR_SILENT
        }

        val currentVol = am.getStreamVolume(AudioManager.STREAM_RING)
        return try {
            am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                prefs.edit()
                    .putBoolean(KEY_CHANGED_BY_APP, true)
                    .putInt(KEY_PREV_RING_VOL, currentVol)
                    .apply()
                pulseFeedback(context)
                RingerSwitchResult.SWITCHED_TO_VIBRATE
            } else {
                RingerSwitchResult.BLOCKED_BY_SYSTEM
            }
        } catch (_: SecurityException) {
            RingerSwitchResult.BLOCKED_BY_SYSTEM
        } catch (_: Throwable) {
            RingerSwitchResult.FAILED
        }
    }

    /**
     * Restores NORMAL (Ring) mode and exact prior ring volume only if this app switched it to Vibrate.
     */
    fun restoreSoundIfChangedByApp(context: Context): RingerSwitchResult {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_CHANGED_BY_APP, false)) {
            return RingerSwitchResult.ALREADY_VIBRATE_OR_SILENT
        }
        val prevVol = prefs.getInt(KEY_PREV_RING_VOL, -1)
        prefs.edit()
            .putBoolean(KEY_CHANGED_BY_APP, false)
            .remove(KEY_PREV_RING_VOL)
            .apply()

        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return RingerSwitchResult.FAILED
        return try {
            if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                if (prevVol > 0) {
                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_RING)
                    am.setStreamVolume(AudioManager.STREAM_RING, prevVol.coerceAtMost(maxVol), 0)
                }
                if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                    RingerSwitchResult.RESTORED_TO_RING
                } else {
                    RingerSwitchResult.BLOCKED_BY_SYSTEM
                }
            } else {
                RingerSwitchResult.ALREADY_VIBRATE_OR_SILENT
            }
        } catch (_: SecurityException) {
            RingerSwitchResult.BLOCKED_BY_SYSTEM
        } catch (_: Throwable) {
            RingerSwitchResult.FAILED
        }
    }

    /**
     * Manual 1-tap test toggle between Ring and Vibrate so the user can see the system bar icon change live.
     */
    fun testToggleRingVibrate(context: Context): RingerSwitchResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return RingerSwitchResult.FAILED
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return try {
            if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                val curVol = am.getStreamVolume(AudioManager.STREAM_RING)
                prefs.edit().putInt(KEY_PREV_RING_VOL, curVol).apply()
                am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                    pulseFeedback(context)
                    RingerSwitchResult.SWITCHED_TO_VIBRATE
                } else {
                    RingerSwitchResult.BLOCKED_BY_SYSTEM
                }
            } else {
                val prevVol = prefs.getInt(KEY_PREV_RING_VOL, -1)
                am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                if (prevVol > 0) {
                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_RING)
                    am.setStreamVolume(AudioManager.STREAM_RING, prevVol.coerceAtMost(maxVol), 0)
                }
                if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                    RingerSwitchResult.RESTORED_TO_RING
                } else {
                    RingerSwitchResult.BLOCKED_BY_SYSTEM
                }
            }
        } catch (_: SecurityException) {
            RingerSwitchResult.BLOCKED_BY_SYSTEM
        } catch (_: Throwable) {
            RingerSwitchResult.FAILED
        }
    }
}
