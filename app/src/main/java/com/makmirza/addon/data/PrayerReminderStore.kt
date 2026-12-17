package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.makmirza.addon.engines.PrayerSoundMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.prayerRemDataStore by preferencesDataStore(name = "makmirza_prayer_reminders_prefs")

data class PrayerReminderSettings(
    val soundModeId: Int = PrayerSoundMode.OFF.id,
    val fajrEnabled: Boolean = true,
    val dhuhrEnabled: Boolean = true,
    val asrEnabled: Boolean = true,
    val maghribEnabled: Boolean = true,
    val ishaEnabled: Boolean = true,
    val iqamahReminderEnabled: Boolean = true,
    val iqamahDefaultMin: Int = 15,
    val iqamahMaghribMin: Int = 5,
    val autoVibrateDuringPrayer: Boolean = false,
    val duhaReminderEnabled: Boolean = false
) {
    fun soundMode(): PrayerSoundMode = PrayerSoundMode.fromId(soundModeId)

    fun isPrayerEnabled(index: Int): Boolean = when (index) {
        0 -> fajrEnabled
        1 -> dhuhrEnabled
        2 -> asrEnabled
        3 -> maghribEnabled
        4 -> ishaEnabled
        else -> false
    }
}

object PrayerReminderStore {
    private val KEY_SOUND_MODE = intPreferencesKey("prayer_sound_mode")
    private val KEY_FAJR = booleanPreferencesKey("rem_fajr")
    private val KEY_DHUHR = booleanPreferencesKey("rem_dhuhr")
    private val KEY_ASR = booleanPreferencesKey("rem_asr")
    private val KEY_MAGHRIB = booleanPreferencesKey("rem_maghrib")
    private val KEY_ISHA = booleanPreferencesKey("rem_isha")
    private val KEY_IQAMAH_ENABLED = booleanPreferencesKey("rem_iqamah_enabled")
    private val KEY_IQAMAH_DEFAULT = intPreferencesKey("rem_iqamah_default_min")
    private val KEY_IQAMAH_MAGHRIB = intPreferencesKey("rem_iqamah_maghrib_min")
    private val KEY_AUTO_VIBRATE = booleanPreferencesKey("rem_auto_vibrate_prayer")
    private val KEY_DUHA = booleanPreferencesKey("rem_duha_enabled")

    fun flow(context: Context): Flow<PrayerReminderSettings> = context.prayerRemDataStore.data.map { p ->
        PrayerReminderSettings(
            soundModeId = p[KEY_SOUND_MODE] ?: PrayerSoundMode.OFF.id,
            fajrEnabled = p[KEY_FAJR] ?: true,
            dhuhrEnabled = p[KEY_DHUHR] ?: true,
            asrEnabled = p[KEY_ASR] ?: true,
            maghribEnabled = p[KEY_MAGHRIB] ?: true,
            ishaEnabled = p[KEY_ISHA] ?: true,
            iqamahReminderEnabled = p[KEY_IQAMAH_ENABLED] ?: true,
            iqamahDefaultMin = (p[KEY_IQAMAH_DEFAULT] ?: 15).coerceIn(5, 45),
            iqamahMaghribMin = (p[KEY_IQAMAH_MAGHRIB] ?: 5).coerceIn(3, 30),
            autoVibrateDuringPrayer = p[KEY_AUTO_VIBRATE] ?: false,
            duhaReminderEnabled = p[KEY_DUHA] ?: false
        )
    }

    suspend fun getSnapshot(context: Context): PrayerReminderSettings = flow(context).first()

    suspend fun setSoundMode(context: Context, mode: PrayerSoundMode) {
        context.prayerRemDataStore.edit { it[KEY_SOUND_MODE] = mode.id }
    }

    suspend fun setPrayerEnabled(context: Context, index: Int, enabled: Boolean) {
        context.prayerRemDataStore.edit { p ->
            when (index) {
                0 -> p[KEY_FAJR] = enabled
                1 -> p[KEY_DHUHR] = enabled
                2 -> p[KEY_ASR] = enabled
                3 -> p[KEY_MAGHRIB] = enabled
                4 -> p[KEY_ISHA] = enabled
            }
        }
    }

    suspend fun setIqamahReminderEnabled(context: Context, enabled: Boolean) {
        context.prayerRemDataStore.edit { it[KEY_IQAMAH_ENABLED] = enabled }
    }

    suspend fun setAutoVibrateDuringPrayer(context: Context, enabled: Boolean) {
        context.prayerRemDataStore.edit { it[KEY_AUTO_VIBRATE] = enabled }
    }

    suspend fun setDuhaReminderEnabled(context: Context, enabled: Boolean) {
        context.prayerRemDataStore.edit { it[KEY_DUHA] = enabled }
    }
}
