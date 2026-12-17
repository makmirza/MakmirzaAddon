package com.makmirza.addon.engines

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager

object PrayerRingerManager {
    private const val PREFS_NAME = "makmirza_prayer_ringer_state"
    private const val KEY_CHANGED_BY_APP = "changed_to_vibrate_by_app"

    fun hasPolicyAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return nm?.isNotificationPolicyAccessGranted == true
    }

    fun isManagedVibrateActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CHANGED_BY_APP, false)

    /**
     * Switches phone to VIBRATE only if it is currently NORMAL and DND policy access is granted.
     * If the phone was already on VIBRATE or SILENT, records false so we never turn sound back on.
     */
    fun enterPrayerVibrate(context: Context): Boolean {
        if (!hasPolicyAccess(context)) return false
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return try {
            if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                prefs.edit().putBoolean(KEY_CHANGED_BY_APP, true).apply()
                am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                true
            } else {
                // Already vibrate/silent before prayer — do not override later
                if (!prefs.getBoolean(KEY_CHANGED_BY_APP, false)) {
                    prefs.edit().putBoolean(KEY_CHANGED_BY_APP, false).apply()
                }
                false
            }
        } catch (_: Throwable) {
            prefs.edit().putBoolean(KEY_CHANGED_BY_APP, false).apply()
            false
        }
    }

    /**
     * Restores NORMAL ringer only if this app switched it to VIBRATE at Iqamah time.
     */
    fun restoreSoundIfChangedByApp(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_CHANGED_BY_APP, false)) return false
        prefs.edit().putBoolean(KEY_CHANGED_BY_APP, false).apply()
        if (!hasPolicyAccess(context)) return false
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return try {
            if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }
}
