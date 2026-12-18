package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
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
    CUSTOM("CUSTOM", "Custom", "مخصّص", 16);

    companion object {
        fun fromId(id: String): FastingPreset = entries.firstOrNull { it.id == id } ?: IF_16_8
    }
}

data class FastingState(
    val isFasting: Boolean = false,
    val startTimeMs: Long = 0L,
    val lastFastEndMs: Long = 0L,
    val presetId: String = "16_8",
    val customFastHours: Int = 16,
    val ramadanMode: Boolean = false,
    val mealCount: Int = 2,
    val completedCount: Int = 0,
    val streakDays: Int = 0,
    val waterCupsToday: Int = 0,
    val waterGoalCups: Int = 8,
    val morningSuppDone: Boolean = false,
    val eveningSuppDone: Boolean = false,
    val hydrationRemindersEnabled: Boolean = true,
    val healthDayKey: String = LocalDate.now().toString(),
    // Diet Profile & Preferences
    val age: Int = 35,
    val isMale: Boolean = true,
    val heightCm: Int = 175,
    val weightKg: Float = 82f,
    val targetWeightKg: Float = 75f,
    val activityLevel: Int = 1, // 0=Sedentary, 1=Light, 2=Moderate, 3=Active
    val dietGoal: Int = 0, // 0=Lose, 1=Maintain, 2=Gain
    val preferredFoodsCsv: String = "chicken,fish,eggs",
    val foodStyleId: String = "arab_home",
    val foodExclusions: String = "",
    val conditionsCsv: String = "",
    val otherConditionNote: String = "",
    val savedMealPlan: String = ""
) {
    fun preset(): FastingPreset = FastingPreset.fromId(presetId)

    fun effectiveTargetHours(): Int = when (preset()) {
        FastingPreset.CUSTOM -> customFastHours.coerceIn(12, 24)
        else -> preset().hours
    }

    fun targetMillis(): Long = effectiveTargetHours() * 3_600_000L
    fun waterMlToday(): Int = waterCupsToday * 250
    fun waterGoalMl(): Int = waterGoalCups * 250

    fun preferredFoodsSet(): Set<String> =
        preferredFoodsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun conditionsSet(): Set<String> =
        conditionsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun hasDiabetes(): Boolean = conditionsSet().contains("dm")
    fun hasAnyCondition(): Boolean = conditionsSet().isNotEmpty() || otherConditionNote.isNotBlank()

    fun elapsedMillis(nowMs: Long = System.currentTimeMillis()): Long =
        if (isFasting && startTimeMs > 0L) (nowMs - startTimeMs).coerceAtLeast(0L) else 0L

    fun progressFraction(nowMs: Long = System.currentTimeMillis()): Float =
        if (!isFasting) 0f else (elapsedMillis(nowMs).toFloat() / targetMillis().toFloat()).coerceIn(0f, 1f)

    fun stageLabel(isArabic: Boolean, nowMs: Long = System.currentTimeMillis()): String {
        if (!isFasting) {
            return if (ramadanMode) {
                if (isArabic) "فترة الإفطار والسحور والترطيب" else "Iftar, Suhoor & Hydration Window"
            } else {
                if (isArabic) "نافذة الأكل والترطيب" else "Eating & Hydration Window"
            }
        }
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
    private val KEY_CUSTOM_HOURS = intPreferencesKey("fast_custom_hours")
    private val KEY_RAMADAN_MODE = booleanPreferencesKey("fast_ramadan_mode")
    private val KEY_MEAL_COUNT = intPreferencesKey("diet_meal_count")
    private val KEY_COMPLETED = intPreferencesKey("fast_completed")
    private val KEY_STREAK = intPreferencesKey("fast_streak")
    private val KEY_WATER_CUPS = intPreferencesKey("water_cups_today")
    private val KEY_WATER_GOAL = intPreferencesKey("water_goal_cups")
    private val KEY_MORN_SUPP = booleanPreferencesKey("morning_supp_done")
    private val KEY_EVE_SUPP = booleanPreferencesKey("evening_supp_done")
    private val KEY_HYDRATION_REM = booleanPreferencesKey("hydration_reminders")
    private val KEY_HEALTH_DAY = stringPreferencesKey("health_day_key")

    private val KEY_AGE = intPreferencesKey("diet_age")
    private val KEY_IS_MALE = booleanPreferencesKey("diet_is_male")
    private val KEY_HEIGHT_CM = intPreferencesKey("diet_height_cm")
    private val KEY_WEIGHT_KG = floatPreferencesKey("diet_weight_kg")
    private val KEY_TARGET_KG = floatPreferencesKey("diet_target_kg")
    private val KEY_ACTIVITY = intPreferencesKey("diet_activity")
    private val KEY_GOAL = intPreferencesKey("diet_goal")
    private val KEY_FOODS_CSV = stringPreferencesKey("diet_foods_csv")
    private val KEY_FOOD_STYLE = stringPreferencesKey("diet_food_style")
    private val KEY_EXCLUSIONS = stringPreferencesKey("diet_exclusions")
    private val KEY_CONDITIONS_CSV = stringPreferencesKey("diet_conditions_csv")
    private val KEY_OTHER_COND = stringPreferencesKey("diet_other_cond")
    private val KEY_SAVED_PLAN = stringPreferencesKey("diet_saved_plan")

    fun flow(context: Context): Flow<FastingState> = context.fastingDataStore.data.map { p ->
        val today = LocalDate.now().toString()
        val sameDay = (p[KEY_HEALTH_DAY] ?: today) == today
        FastingState(
            isFasting = p[KEY_IS_FASTING] ?: false,
            startTimeMs = p[KEY_START_MS] ?: 0L,
            lastFastEndMs = p[KEY_LAST_END_MS] ?: 0L,
            presetId = FastingPreset.fromId(p[KEY_PRESET] ?: "16_8").id,
            customFastHours = (p[KEY_CUSTOM_HOURS] ?: 16).coerceIn(12, 24),
            ramadanMode = p[KEY_RAMADAN_MODE] ?: false,
            mealCount = (p[KEY_MEAL_COUNT] ?: 2).coerceIn(1, 3),
            completedCount = p[KEY_COMPLETED] ?: 0,
            streakDays = p[KEY_STREAK] ?: 0,
            waterCupsToday = if (sameDay) (p[KEY_WATER_CUPS] ?: 0) else 0,
            waterGoalCups = (p[KEY_WATER_GOAL] ?: 8).coerceIn(4, 16),
            morningSuppDone = if (sameDay) (p[KEY_MORN_SUPP] ?: false) else false,
            eveningSuppDone = if (sameDay) (p[KEY_EVE_SUPP] ?: false) else false,
            hydrationRemindersEnabled = p[KEY_HYDRATION_REM] ?: true,
            healthDayKey = today,
            age = (p[KEY_AGE] ?: 35).coerceIn(14, 100),
            isMale = p[KEY_IS_MALE] ?: true,
            heightCm = (p[KEY_HEIGHT_CM] ?: 175).coerceIn(120, 230),
            weightKg = (p[KEY_WEIGHT_KG] ?: 82f).coerceIn(35f, 250f),
            targetWeightKg = (p[KEY_TARGET_KG] ?: 75f).coerceIn(35f, 250f),
            activityLevel = (p[KEY_ACTIVITY] ?: 1).coerceIn(0, 3),
            dietGoal = (p[KEY_GOAL] ?: 0).coerceIn(0, 2),
            preferredFoodsCsv = p[KEY_FOODS_CSV] ?: "chicken,fish,eggs",
            foodStyleId = p[KEY_FOOD_STYLE] ?: "arab_home",
            foodExclusions = p[KEY_EXCLUSIONS] ?: "",
            conditionsCsv = p[KEY_CONDITIONS_CSV] ?: "",
            otherConditionNote = p[KEY_OTHER_COND] ?: "",
            savedMealPlan = p[KEY_SAVED_PLAN] ?: ""
        )
    }

    suspend fun getSnapshot(context: Context): FastingState = flow(context).first()

    suspend fun setPreset(context: Context, preset: FastingPreset) {
        context.fastingDataStore.edit { p ->
            p[KEY_PRESET] = preset.id
            // Sensible IF default: OMAD -> 1 meal; 16:8 / 18:6 / 20:4 -> keep 1 or 2 meals
            val curMeals = p[KEY_MEAL_COUNT] ?: 2
            if (preset == FastingPreset.OMAD) {
                p[KEY_MEAL_COUNT] = 1
            } else if (preset != FastingPreset.CUSTOM && curMeals > 2) {
                p[KEY_MEAL_COUNT] = 2
            }
        }
    }

    suspend fun setCustomFastHours(context: Context, hours: Int) {
        context.fastingDataStore.edit {
            it[KEY_PRESET] = FastingPreset.CUSTOM.id
            it[KEY_CUSTOM_HOURS] = hours.coerceIn(12, 24)
        }
    }

    suspend fun setRamadanMode(context: Context, enabled: Boolean) {
        context.fastingDataStore.edit { p ->
            p[KEY_RAMADAN_MODE] = enabled
            if (enabled && (p[KEY_MEAL_COUNT] ?: 2) > 2) {
                p[KEY_MEAL_COUNT] = 2
            }
        }
    }

    suspend fun setMealCount(context: Context, count: Int) {
        context.fastingDataStore.edit { it[KEY_MEAL_COUNT] = count.coerceIn(1, 3) }
    }

    suspend fun saveDietProfile(
        context: Context,
        age: Int,
        isMale: Boolean,
        heightCm: Int,
        weightKg: Float,
        targetWeightKg: Float,
        activityLevel: Int,
        dietGoal: Int
    ) {
        context.fastingDataStore.edit { p ->
            p[KEY_AGE] = age.coerceIn(14, 100)
            p[KEY_IS_MALE] = isMale
            p[KEY_HEIGHT_CM] = heightCm.coerceIn(120, 230)
            p[KEY_WEIGHT_KG] = weightKg.coerceIn(35f, 250f)
            p[KEY_TARGET_KG] = targetWeightKg.coerceIn(35f, 250f)
            p[KEY_ACTIVITY] = activityLevel.coerceIn(0, 3)
            p[KEY_GOAL] = dietGoal.coerceIn(0, 2)
        }
    }

    suspend fun togglePreferredFood(context: Context, foodId: String) {
        context.fastingDataStore.edit { p ->
            val set = (p[KEY_FOODS_CSV] ?: "chicken,fish,eggs")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            if (set.contains(foodId)) set.remove(foodId) else set.add(foodId)
            p[KEY_FOODS_CSV] = set.joinToString(",")
        }
    }

    suspend fun setFoodStyle(context: Context, styleId: String) {
        context.fastingDataStore.edit { it[KEY_FOOD_STYLE] = styleId }
    }

    suspend fun setFoodExclusions(context: Context, text: String) {
        context.fastingDataStore.edit { it[KEY_EXCLUSIONS] = text.take(180) }
    }

    suspend fun toggleCondition(context: Context, condId: String) {
        context.fastingDataStore.edit { p ->
            if (condId == "none") {
                p[KEY_CONDITIONS_CSV] = ""
                p[KEY_OTHER_COND] = ""
                return@edit
            }
            val set = (p[KEY_CONDITIONS_CSV] ?: "")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            if (set.contains(condId)) set.remove(condId) else set.add(condId)
            p[KEY_CONDITIONS_CSV] = set.joinToString(",")
        }
    }

    suspend fun setOtherConditionNote(context: Context, text: String) {
        context.fastingDataStore.edit { it[KEY_OTHER_COND] = text.take(200) }
    }

    suspend fun setSavedMealPlan(context: Context, text: String) {
        context.fastingDataStore.edit { it[KEY_SAVED_PLAN] = text.take(4000) }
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
            val preset = FastingPreset.fromId(p[KEY_PRESET] ?: "16_8")
            val targetHrs = if (preset == FastingPreset.CUSTOM) (p[KEY_CUSTOM_HOURS] ?: 16) else preset.hours
            val minThresholdMs = if (p[KEY_RAMADAN_MODE] == true) 10 * 3_600_000L else (targetHrs * 3_600_000L * 0.75).toLong()
            if (wasFasting && (now - start) >= minThresholdMs) {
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
            put("customHours", p[KEY_CUSTOM_HOURS] ?: 16)
            put("ramadanMode", p[KEY_RAMADAN_MODE] ?: false)
            put("mealCount", p[KEY_MEAL_COUNT] ?: 2)
            put("completed", p[KEY_COMPLETED] ?: 0)
            put("streak", p[KEY_STREAK] ?: 0)
            put("waterCups", p[KEY_WATER_CUPS] ?: 0)
            put("waterGoal", p[KEY_WATER_GOAL] ?: 8)
            put("mornSupp", p[KEY_MORN_SUPP] ?: false)
            put("eveSupp", p[KEY_EVE_SUPP] ?: false)
            put("hydRem", p[KEY_HYDRATION_REM] ?: true)
            put("healthDay", p[KEY_HEALTH_DAY] ?: "")
            put("age", p[KEY_AGE] ?: 35)
            put("isMale", p[KEY_IS_MALE] ?: true)
            put("heightCm", p[KEY_HEIGHT_CM] ?: 175)
            put("weightKg", (p[KEY_WEIGHT_KG] ?: 82f).toDouble())
            put("targetWeightKg", (p[KEY_TARGET_KG] ?: 75f).toDouble())
            put("activityLevel", p[KEY_ACTIVITY] ?: 1)
            put("dietGoal", p[KEY_GOAL] ?: 0)
            put("foodsCsv", p[KEY_FOODS_CSV] ?: "chicken,fish,eggs")
            put("foodStyle", p[KEY_FOOD_STYLE] ?: "arab_home")
            put("exclusions", p[KEY_EXCLUSIONS] ?: "")
            put("conditionsCsv", p[KEY_CONDITIONS_CSV] ?: "")
            put("otherCond", p[KEY_OTHER_COND] ?: "")
            put("savedPlan", p[KEY_SAVED_PLAN] ?: "")
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        context.fastingDataStore.edit { p ->
            if (obj.has("isFasting")) p[KEY_IS_FASTING] = obj.optBoolean("isFasting", false)
            if (obj.has("startMs")) p[KEY_START_MS] = obj.optLong("startMs", 0L)
            if (obj.has("lastEndMs")) p[KEY_LAST_END_MS] = obj.optLong("lastEndMs", 0L)
            obj.optString("preset", "").takeIf { it.isNotBlank() }?.let { p[KEY_PRESET] = FastingPreset.fromId(it).id }
            if (obj.has("customHours")) p[KEY_CUSTOM_HOURS] = obj.optInt("customHours", 16).coerceIn(12, 24)
            if (obj.has("ramadanMode")) p[KEY_RAMADAN_MODE] = obj.optBoolean("ramadanMode", false)
            if (obj.has("mealCount")) p[KEY_MEAL_COUNT] = obj.optInt("mealCount", 2).coerceIn(1, 3)
            if (obj.has("completed")) p[KEY_COMPLETED] = obj.optInt("completed", 0)
            if (obj.has("streak")) p[KEY_STREAK] = obj.optInt("streak", 0)
            if (obj.has("waterCups")) p[KEY_WATER_CUPS] = obj.optInt("waterCups", 0)
            if (obj.has("waterGoal")) p[KEY_WATER_GOAL] = obj.optInt("waterGoal", 8)
            if (obj.has("mornSupp")) p[KEY_MORN_SUPP] = obj.optBoolean("mornSupp", false)
            if (obj.has("eveSupp")) p[KEY_EVE_SUPP] = obj.optBoolean("eveSupp", false)
            if (obj.has("hydRem")) p[KEY_HYDRATION_REM] = obj.optBoolean("hydRem", true)
            obj.optString("healthDay", "").takeIf { it.isNotBlank() }?.let { p[KEY_HEALTH_DAY] = it }
            if (obj.has("age")) p[KEY_AGE] = obj.optInt("age", 35).coerceIn(14, 100)
            if (obj.has("isMale")) p[KEY_IS_MALE] = obj.optBoolean("isMale", true)
            if (obj.has("heightCm")) p[KEY_HEIGHT_CM] = obj.optInt("heightCm", 175).coerceIn(120, 230)
            if (obj.has("weightKg")) p[KEY_WEIGHT_KG] = obj.optDouble("weightKg", 82.0).toFloat().coerceIn(35f, 250f)
            if (obj.has("targetWeightKg")) p[KEY_TARGET_KG] = obj.optDouble("targetWeightKg", 75.0).toFloat().coerceIn(35f, 250f)
            if (obj.has("activityLevel")) p[KEY_ACTIVITY] = obj.optInt("activityLevel", 1).coerceIn(0, 3)
            if (obj.has("dietGoal")) p[KEY_GOAL] = obj.optInt("dietGoal", 0).coerceIn(0, 2)
            if (obj.has("foodsCsv")) p[KEY_FOODS_CSV] = obj.optString("foodsCsv", "chicken,fish,eggs")
            if (obj.has("foodStyle")) p[KEY_FOOD_STYLE] = obj.optString("foodStyle", "arab_home")
            if (obj.has("exclusions")) p[KEY_EXCLUSIONS] = obj.optString("exclusions", "")
            if (obj.has("conditionsCsv")) p[KEY_CONDITIONS_CSV] = obj.optString("conditionsCsv", "")
            if (obj.has("otherCond")) p[KEY_OTHER_COND] = obj.optString("otherCond", "")
            if (obj.has("savedPlan")) p[KEY_SAVED_PLAN] = obj.optString("savedPlan", "")
        }
    }
}
