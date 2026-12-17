package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.LocalDate

private val Context.fastingDataStore by preferencesDataStore(name = "makmirza_fasting_prefs")

enum class FastingPreset(val id: String, val labelEn: String, val labelAr: String, val hours: Int) {
    IF_16_8("16_8", "16:8", "١٦:٨", 16),
    IF_18_6("18_6", "18:6", "١٨:٦", 18),
    IF_20_4("20_4", "20:4", "٢٠:٤", 20),
    OMAD("OMAD", "OMAD (23h)", "وجبة واحدة (٢٣س)", 23),
    SUNNAH("SUNNAH", "Sunnah (14h)", "صيام السنة (١٤س)", 14);

    companion object {
        fun fromId(id: String): FastingPreset = entries.firstOrNull { it.id == id } ?: IF_16_8
    }
}

data class FastingState(
    val isFasting: Boolean = false,
    val startTimeMs: Long = 0L,
    val lastFastEndMs: Long = 0L,
    val presetId: String = "16_8",
    val completedCount: Int = 0,
    val streakDays: Int = 0,
    val waterCupsToday: Int = 0,
    val waterGoalCups: Int = 8,
    val morningSuppDone: Boolean = false,
    val eveningSuppDone: Boolean = false,
    val hydrationRemindersEnabled: Boolean = true,
    val healthDayKey: String = LocalDate.now().toString()
) {
    fun preset(): FastingPreset = FastingPreset.fromId(presetId)
    fun targetMillis(): Long = preset().hours * 3_600_000L
    fun waterMlToday(): Int = waterCupsToday * 250
    fun waterGoalMl(): Int = waterGoalCups * 250

    fun elapsedMillis(nowMs: Long = System.currentTimeMillis()): Long =
        if (isFasting && startTimeMs > 0L) (nowMs - startTimeMs).coerceAtLeast(0L) else 0L

    fun progressFraction(nowMs: Long = System.currentTimeMillis()): Float =
        if (!isFasting) 0f else (elapsedMillis(nowMs).toFloat() / targetMillis().toFloat()).coerceIn(0f, 1f)

    fun stageLabel(isArabic: Boolean, nowMs: Long = System.currentTimeMillis()): String {
        if (!isFasting) return if (isArabic) "نافذة الأكل والترطيب" else "Eating & Hydration Window"
        val hrs = elapsedMillis(nowMs) / 3_600_000.0
        return when {
            hrs < 4.0 -> if (isArabic) "الهضم واستقرار السكر" else "Blood Sugar Stabilizing"
            hrs < 12.0 -> if (isArabic) "استنفاد الجليكوجين" else "Glycogen Depletion"
            hrs < 16.0 -> if (isArabic) "حرق الدهون والكيتوزية" else "Fat Burning & Ketosis"
            hrs < 22.0 -> if (isArabic) "الالتهام الذاتي (التجديد)" else "Autophagy & Renewal"
            else -> if (isArabic) "ذروة الصيام العميق" else "Deep Cellular Renewal"
        }
    }
}

object FastingStore {
    private val KEY_IS_FASTING = booleanPreferencesKey("is_fasting")
    private val KEY_START_MS = longPreferencesKey("fast_start_ms")
    private val KEY_LAST_END_MS = longPreferencesKey("fast_last_end_ms")
    private val KEY_PRESET = stringPreferencesKey("fast_preset")
    private val KEY_COMPLETED = intPreferencesKey("fast_completed")
    private val KEY_STREAK = intPreferencesKey("fast_streak")
    private val KEY_WATER_CUPS = intPreferencesKey("water_cups_today")
    private val KEY_WATER_GOAL = intPreferencesKey("water_goal_cups")
    private val KEY_MORN_SUPP = booleanPreferencesKey("morning_supp_done")
    private val KEY_EVE_SUPP = booleanPreferencesKey("evening_supp_done")
    private val KEY_HYDRATION_REM = booleanPreferencesKey("hydration_reminders")
    private val KEY_HEALTH_DAY = stringPreferencesKey("health_day_key")

    fun flow(context: Context): Flow<FastingState> = context.fastingDataStore.data.map { p ->
        val today = LocalDate.now().toString()
        val sameDay = (p[KEY_HEALTH_DAY] ?: today) == today
        FastingState(
            isFasting = p[KEY_IS_FASTING] ?: false,
            startTimeMs = p[KEY_START_MS] ?: 0L,
            lastFastEndMs = p[KEY_LAST_END_MS] ?: 0L,
            presetId = p[KEY_PRESET] ?: "16_8",
            completedCount = p[KEY_COMPLETED] ?: 0,
            streakDays = p[KEY_STREAK] ?: 0,
            waterCupsToday = if (sameDay) (p[KEY_WATER_CUPS] ?: 0) else 0,
            waterGoalCups = (p[KEY_WATER_GOAL] ?: 8).coerceIn(4, 16),
            morningSuppDone = if (sameDay) (p[KEY_MORN_SUPP] ?: false) else false,
            eveningSuppDone = if (sameDay) (p[KEY_EVE_SUPP] ?: false) else false,
            hydrationRemindersEnabled = p[KEY_HYDRATION_REM] ?: true,
            healthDayKey = today
        )
    }

    suspend fun getSnapshot(context: Context): FastingState = flow(context).first()

    suspend fun setPreset(context: Context, preset: FastingPreset) {
        context.fastingDataStore.edit { it[KEY_PRESET] = preset.id }
    }

    suspend fun startFast(context: Context, customStartMs: Long = System.currentTimeMillis()) {
        context.fastingDataStore.edit { p ->
            p[KEY_IS_FASTING] = true
            p[KEY_START_MS] = customStartMs
        }
    }

    suspend fun adjustStartHours(context: Context, deltaHours: Int) {
        context.fastingDataStore.edit { p ->
            if (p[KEY_IS_FASTING] == true) {
                val cur = p[KEY_START_MS] ?: System.currentTimeMillis()
                val shifted = (cur + deltaHours * 3_600_000L).coerceAtMost(System.currentTimeMillis())
                p[KEY_START_MS] = shifted
            }
        }
    }

    suspend fun endFast(context: Context) {
        val now = System.currentTimeMillis()
        var completedNow = false
        context.fastingDataStore.edit { p ->
            val wasFasting = p[KEY_IS_FASTING] ?: false
            val start = p[KEY_START_MS] ?: now
            val targetHrs = FastingPreset.fromId(p[KEY_PRESET] ?: "16_8").hours
            if (wasFasting && (now - start) >= (targetHrs * 3_600_000L * 0.75).toLong()) {
                p[KEY_COMPLETED] = (p[KEY_COMPLETED] ?: 0) + 1
                p[KEY_STREAK] = (p[KEY_STREAK] ?: 0) + 1
                completedNow = true
            }
            p[KEY_IS_FASTING] = false
            p[KEY_LAST_END_MS] = now
        }
        if (completedNow) ActivityStatsStore.recordFastCompleted(context)
    }

    suspend fun toggleFast(context: Context) {
        val snap = getSnapshot(context)
        if (snap.isFasting) endFast(context) else startFast(context)
    }

    suspend fun adjustWaterCups(context: Context, delta: Int) {
        val today = LocalDate.now().toString()
        var finalCups = 0
        context.fastingDataStore.edit { p ->
            val cur = if (p[KEY_HEALTH_DAY] == today) (p[KEY_WATER_CUPS] ?: 0) else 0
            finalCups = (cur + delta).coerceIn(0, 24)
            p[KEY_HEALTH_DAY] = today
            p[KEY_WATER_CUPS] = finalCups
        }
        ActivityStatsStore.setWaterCupsToday(context, finalCups)
    }

    suspend fun setWaterGoalCups(context: Context, cups: Int) {
        context.fastingDataStore.edit { it[KEY_WATER_GOAL] = cups.coerceIn(4, 16) }
    }

    suspend fun toggleMorningSupp(context: Context) {
        val today = LocalDate.now().toString()
        context.fastingDataStore.edit { p ->
            val cur = if (p[KEY_HEALTH_DAY] == today) (p[KEY_MORN_SUPP] ?: false) else false
            p[KEY_HEALTH_DAY] = today
            p[KEY_MORN_SUPP] = !cur
        }
    }

    suspend fun toggleEveningSupp(context: Context) {
        val today = LocalDate.now().toString()
        context.fastingDataStore.edit { p ->
            val cur = if (p[KEY_HEALTH_DAY] == today) (p[KEY_EVE_SUPP] ?: false) else false
            p[KEY_HEALTH_DAY] = today
            p[KEY_EVE_SUPP] = !cur
        }
    }

    suspend fun setHydrationReminders(context: Context, enabled: Boolean) {
        context.fastingDataStore.edit { it[KEY_HYDRATION_REM] = enabled }
    }

    suspend fun exportJson(context: Context): JSONObject {
        val p = context.fastingDataStore.data.first()
        return JSONObject().apply {
            put("isFasting", p[KEY_IS_FASTING] ?: false)
            put("startMs", p[KEY_START_MS] ?: 0L)
            put("lastEndMs", p[KEY_LAST_END_MS] ?: 0L)
            put("preset", p[KEY_PRESET] ?: "16_8")
            put("completed", p[KEY_COMPLETED] ?: 0)
            put("streak", p[KEY_STREAK] ?: 0)
            put("waterCups", p[KEY_WATER_CUPS] ?: 0)
            put("waterGoal", p[KEY_WATER_GOAL] ?: 8)
            put("mornSupp", p[KEY_MORN_SUPP] ?: false)
            put("eveSupp", p[KEY_EVE_SUPP] ?: false)
            put("hydRem", p[KEY_HYDRATION_REM] ?: true)
            put("healthDay", p[KEY_HEALTH_DAY] ?: "")
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        context.fastingDataStore.edit { p ->
            if (obj.has("isFasting")) p[KEY_IS_FASTING] = obj.optBoolean("isFasting", false)
            if (obj.has("startMs")) p[KEY_START_MS] = obj.optLong("startMs", 0L)
            if (obj.has("lastEndMs")) p[KEY_LAST_END_MS] = obj.optLong("lastEndMs", 0L)
            obj.optString("preset", "").takeIf { it.isNotBlank() }?.let { p[KEY_PRESET] = it }
            if (obj.has("completed")) p[KEY_COMPLETED] = obj.optInt("completed", 0)
            if (obj.has("streak")) p[KEY_STREAK] = obj.optInt("streak", 0)
            if (obj.has("waterCups")) p[KEY_WATER_CUPS] = obj.optInt("waterCups", 0)
            if (obj.has("waterGoal")) p[KEY_WATER_GOAL] = obj.optInt("waterGoal", 8)
            if (obj.has("mornSupp")) p[KEY_MORN_SUPP] = obj.optBoolean("mornSupp", false)
            if (obj.has("eveSupp")) p[KEY_EVE_SUPP] = obj.optBoolean("eveSupp", false)
            if (obj.has("hydRem")) p[KEY_HYDRATION_REM] = obj.optBoolean("hydRem", true)
            obj.optString("healthDay", "").takeIf { it.isNotBlank() }?.let { p[KEY_HEALTH_DAY] = it }
        }
    }
}
