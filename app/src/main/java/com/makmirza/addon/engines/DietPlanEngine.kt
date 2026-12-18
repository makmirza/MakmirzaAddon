package com.makmirza.addon.engines

import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.FastingPreset
import com.makmirza.addon.data.FastingState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

data class DietChoiceItem(val id: String, val labelEn: String, val labelAr: String)

data class DietMetrics(
    val bmi: Double,
    val bmrKcal: Int,
    val tdeeKcal: Int,
    val targetKcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val recommendedWaterMl: Int,
    val recommendedWaterCups: Int,
    val estimatedWeeksToGoal: Int?
)

data class RamadanMaghribWindow(
    val fajrMs: Long,
    val maghribMs: Long,
    val maghribFormatted: String,
    val fajrFormatted: String,
    val remainingMs: Long,
    val progressFraction: Float
)

object DietPlanEngine {

    val FOOD_OPTIONS = listOf(
        DietChoiceItem("meat", "Meat (Beef/Lamb)", "لحوم حمراء"),
        DietChoiceItem("chicken", "Chicken", "دجاج"),
        DietChoiceItem("fish", "Fish & Seafood", "أسماك وبحريات"),
        DietChoiceItem("eggs", "Eggs", "بيض"),
        DietChoiceItem("dairy", "Dairy & Yogurt", "ألبان وزبادي"),
        DietChoiceItem("legumes", "Plant & Legumes", "بقوليات ونباتي")
    )

    val FOOD_STYLES = listOf(
        DietChoiceItem("arab_home", "Home / Arab", "بيتي / عربي"),
        DietChoiceItem("balanced", "Balanced", "متوازن"),
        DietChoiceItem("low_carb", "Low-Carb", "قليل الكربوهيدرات"),
        DietChoiceItem("mediterranean", "Mediterranean", "متوسطي")
    )

    val CHRONIC_CONDITIONS = listOf(
        DietChoiceItem("dm", "Diabetes (DM)", "السكري"),
        DietChoiceItem("htn", "Hypertension (HTN)", "ارتفاع الضغط"),
        DietChoiceItem("chol", "High Cholesterol", "الكوليسترول"),
        DietChoiceItem("ckd", "Kidney Disease (CKD)", "أمراض الكلى"),
        DietChoiceItem("heart", "Heart Disease", "أمراض القلب"),
        DietChoiceItem("gerd", "GERD / Reflux", "ارتجاع المريء"),
        DietChoiceItem("gout", "Gout / Uric Acid", "النقرس"),
        DietChoiceItem("thyroid", "Thyroid", "الغدة الدرقية"),
        DietChoiceItem("preg", "Pregnancy / Nursing", "حمل / رضاعة")
    )

    fun calculateMetrics(state: FastingState): DietMetrics {
        val hM = (state.heightCm.coerceIn(120, 230)) / 100.0
        val w = state.weightKg.toDouble().coerceIn(35.0, 250.0)
        val targetW = state.targetWeightKg.toDouble().coerceIn(35.0, 250.0)
        val bmi = w / (hM * hM)

        // Mifflin-St Jeor equation
        val base = 10.0 * w + 6.25 * state.heightCm - 5.0 * state.age
        val bmr = (if (state.isMale) base + 5.0 else base - 161.0).roundToInt().coerceAtLeast(1000)

        val actMult = when (state.activityLevel) {
            0 -> 1.2
            1 -> 1.375
            2 -> 1.55
            else -> 1.725
        }
        val tdee = (bmr * actMult).roundToInt()

        val floorKcal = if (state.isMale) 1500 else 1200
        val effectiveGoal = if (bmi >= 25.0 && state.dietGoal == 2) 0 else state.dietGoal
        val rawTarget = when (effectiveGoal) {
            0 -> tdee - 450 // steady ~0.4-0.5 kg/week deficit
            2 -> tdee + 250 // lean surplus
            else -> tdee
        }
        val targetKcal = rawTarget.coerceAtLeast(floorKcal)

        // Protein ~1.5g/kg reference weight (moderate cap for CKD)
        val conds = state.conditionsSet()
        val refW = minOf(w, targetW).coerceAtLeast(50.0)
        val proteinFactor = if (conds.contains("ckd")) 0.85 else 1.55
        val proteinG = (refW * proteinFactor).roundToInt().coerceIn(55, 200)

        val lowCarbFocus = conds.contains("dm") || state.foodStyleId == "low_carb"
        val fatPct = if (lowCarbFocus) 0.34 else 0.28
        val fatG = ((targetKcal * fatPct) / 9.0).roundToInt().coerceAtLeast(40)
        val remainingCarbKcal = (targetKcal - proteinG * 4 - fatG * 9).coerceAtLeast(160)
        val carbsG = (remainingCarbKcal / 4.0).roundToInt()

        val waterMl = ((w * 33.0) / 250.0).roundToInt().coerceIn(6, 16) * 250
        val waterCups = (waterMl / 250).coerceIn(6, 16)

        val deltaKg = abs(w - targetW)
        val estWeeks = when {
            effectiveGoal == 1 || deltaKg < 0.5 -> null
            effectiveGoal == 0 && w > targetW -> (deltaKg / 0.45).roundToInt().coerceAtLeast(1)
            effectiveGoal == 2 && targetW > w -> (deltaKg / 0.25).roundToInt().coerceAtLeast(1)
            else -> null
        }

        return DietMetrics(
            bmi = bmi,
            bmrKcal = bmr,
            tdeeKcal = tdee,
            targetKcal = targetKcal,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            recommendedWaterMl = waterMl,
            recommendedWaterCups = waterCups,
            estimatedWeeksToGoal = estWeeks
        )
    }

    /**
     * Calculates exact astronomical Fajr (-18.5°) & Maghrib (-0.833° sunset) for the active city
     * so Ramadan Mode ends the fast cleanly at Maghrib with zero extra network calls.
     */
    fun computeRamadanWindow(
        lat: Double,
        lon: Double,
        state: FastingState,
        nowMs: Long = System.currentTimeMillis()
    ): RamadanMaghribWindow {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val todayFajr = computeSolarEventMs(today, lat, lon, 108.5, isEvening = false)
        val todayMaghrib = computeSolarEventMs(today, lat, lon, 90.833, isEvening = true)
        val tomorrow = today.plusDays(1)
        val tomorrowFajr = computeSolarEventMs(tomorrow, lat, lon, 108.5, isEvening = false)
        val tomorrowMaghrib = computeSolarEventMs(tomorrow, lat, lon, 90.833, isEvening = true)

        val targetMaghrib = if (state.isFasting && state.startTimeMs > 0L) {
            if (state.startTimeMs < todayMaghrib) todayMaghrib else tomorrowMaghrib
        } else {
            if (nowMs < todayMaghrib) todayMaghrib else tomorrowMaghrib
        }

        val effectiveStart = if (state.isFasting && state.startTimeMs > 0L) {
            state.startTimeMs
        } else {
            if (targetMaghrib == todayMaghrib) todayFajr else tomorrowFajr
        }

        val totalSpan = (targetMaghrib - effectiveStart).coerceAtLeast(3_600_000L)
        val remaining = (targetMaghrib - nowMs).coerceAtLeast(0L)
        val progress = if (!state.isFasting) {
            0f
        } else {
            ((nowMs - effectiveStart).toFloat() / totalSpan.toFloat()).coerceIn(0f, 1f)
        }

        val fmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        val maghribStr = Instant.ofEpochMilli(targetMaghrib).atZone(zone).format(fmt)
        val fajrStr = Instant.ofEpochMilli(if (targetMaghrib == todayMaghrib) todayFajr else tomorrowFajr).atZone(zone).format(fmt)

        return RamadanMaghribWindow(
            fajrMs = if (targetMaghrib == todayMaghrib) todayFajr else tomorrowFajr,
            maghribMs = targetMaghrib,
            maghribFormatted = maghribStr,
            fajrFormatted = fajrStr,
            remainingMs = remaining,
            progressFraction = progress
        )
    }

    private fun computeSolarEventMs(
        date: LocalDate,
        lat: Double,
        lon: Double,
        zenithDeg: Double,
        isEvening: Boolean
    ): Long {
        val jd = julianDay(date.year, date.monthValue, date.dayOfMonth)
        val t = (jd - 2451545.0) / 36525.0
        val l0 = ((280.46646 + t * (36000.76983 + 0.0003032 * t)) % 360.0 + 360.0) % 360.0
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)

        val mRad = Math.toRadians(m)
        val l0Rad = Math.toRadians(l0)
        val c = sin(mRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2.0 * mRad) * (0.019993 - 0.000101 * t) +
            sin(3.0 * mRad) * 0.000289
        val trueLong = l0 + c
        val obliq = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val obliqRad = Math.toRadians(obliq)
        val decl = asin(sin(obliqRad) * sin(Math.toRadians(trueLong)))

        val y = tan(obliqRad / 2.0).let { it * it }
        val eqTimeMin = 4.0 * Math.toDegrees(
            y * sin(2.0 * l0Rad) -
                2.0 * e * sin(mRad) +
                4.0 * e * y * sin(mRad) * cos(2.0 * l0Rad) -
                0.5 * y * y * sin(4.0 * l0Rad) -
                1.25 * e * e * sin(2.0 * mRad)
        )

        val solarNoonUtcMin = 720.0 - 4.0 * lon - eqTimeMin
        val latRad = Math.toRadians(lat.coerceIn(-66.0, 66.0))
        val cosH = ((cos(Math.toRadians(zenithDeg)) / (cos(latRad) * cos(decl))) - tan(latRad) * tan(decl))
            .coerceIn(-1.0, 1.0)
        val haDeg = Math.toDegrees(acos(cosH))

        val eventUtcMin = if (isEvening) solarNoonUtcMin + 4.0 * haDeg else solarNoonUtcMin - 4.0 * haDeg
        val midnightUtcMs = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return midnightUtcMs + (eventUtcMin * 60_000.0).roundToLong()
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + (a / 4)
        return kotlin.math.floor(365.25 * (y + 4716)) + kotlin.math.floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    fun buildGeminiPrompt(
        state: FastingState,
        metrics: DietMetrics,
        settings: AddonSettings,
        ramadanWindow: RamadanMaghribWindow
    ): String {
        val isAr = settings.isArabic
        val foods = state.preferredFoodsSet()
        val conds = state.conditionsSet()
        val hasDm = state.hasDiabetes()
        val hasAnyCond = state.hasAnyCondition()
        val isRamadan = state.ramadanMode
        val fastHours = state.effectiveTargetHours()
        val eatHours = (24 - fastHours).coerceAtLeast(1)

        val foodLabels = FOOD_OPTIONS.filter { foods.contains(it.id) }
            .joinToString(", ") { if (isAr) it.labelAr else it.labelEn }
            .ifBlank { if (isAr) "متنوع (دجاج، لحم، سمك، بيض)" else "Mixed (Chicken, Meat, Fish, Eggs)" }

        val styleLabel = FOOD_STYLES.firstOrNull { it.id == state.foodStyleId }
            ?.let { if (isAr) it.labelAr else it.labelEn }
            ?: if (isAr) "بيتي / عربي" else "Home / Arab"

        val condLabels = buildList {
            CHRONIC_CONDITIONS.filter { conds.contains(it.id) }.forEach {
                add(if (isAr) it.labelAr else it.labelEn)
            }
            if (state.otherConditionNote.isNotBlank()) add(state.otherConditionNote.trim())
        }.joinToString(", ")

        val goalLabel = when (state.dietGoal) {
            0 -> if (isAr) "إنقاص الوزن تدريجياً" else "Steady Weight Loss"
            2 -> if (isAr) "زيادة الوزن الصحية" else "Healthy Weight Gain"
            else -> if (isAr) "تثبيت الوزن والتحكم فيه" else "Weight Maintenance & Control"
        }

        val actLabel = when (state.activityLevel) {
            0 -> if (isAr) "خامل / مكتبي" else "Sedentary"
            1 -> if (isAr) "نشاط خفيف" else "Lightly Active"
            2 -> if (isAr) "نشاط متوسط" else "Moderately Active"
            else -> if (isAr) "نشاط عالٍ" else "Very Active"
        }

        val mealText = when (state.mealCount) {
            1 -> if (isAr) "وجبة واحدة رئيسية يومياً" else "1 main meal per day"
            2 -> if (isAr) "وجبتين يومياً" else "2 meals per day"
            else -> if (isAr) "٣ وجبات يومياً" else "3 meals per day"
        }

        return if (isAr) {
            buildString {
                appendLine("أنت أخصائي تغذية علاجية محترف. يرجى إعداد خطة غذائية عملية وواضحة باللغة العربية بناءً على بياناتي التالية:")
                appendLine()
                appendLine("【البيانات الشخصية والأهداف المحسوبة】")
                appendLine("- الجنس: ${if (state.isMale) "ذكر" else "أنثى"} | العمر: ${state.age} سنة | الطول: ${state.heightCm} سم")
                appendLine("- الوزن الحالي: ${String.format(Locale.US, "%.1f", state.weightKg)} كجم | الوزن المستهدف: ${String.format(Locale.US, "%.1f", state.targetWeightKg)} كجم | مؤشر كتلة الجسم (BMI): ${String.format(Locale.US, "%.1f", metrics.bmi)}")
                appendLine("- مستوى النشاط: $actLabel | الهدف: $goalLabel")
                appendLine("- الاحتياج اليومي المقترح: ${metrics.targetKcal} سعرة حرارية | البروتين: ${metrics.proteinG} جم | الكربوهيدرات: ${metrics.carbsG} جم | الدهون: ${metrics.fatG} جم | الماء: ${metrics.recommendedWaterMl} مل (${metrics.recommendedWaterCups} أكواب)")
                appendLine()
                appendLine("【نظام الصيام والوجبات】")
                if (isRamadan) {
                    appendLine("- الوضع النشط: صيام رمضان المبارك (الإمساك عند الفجر ${ramadanWindow.fajrFormatted} والإفطار عند المغرب ${ramadanWindow.maghribFormatted} في ${settings.activeCityName()}).")
                    appendLine("- توزيع الوجبات المطلوب بين المغرب والفجر: $mealText (مثل الإفطار والسحور).")
                } else {
                    appendLine("- نظام الصيام المتقطع: ${state.preset().labelAr} ($fastHours ساعة صيام / $eatHours ساعات نافذة أكل).")
                    appendLine("- عدد الوجبات المطلوب داخل نافذة الأكل: $mealText.")
                }
                appendLine("- مصادر البروتين والطعام المفضلة: $foodLabels")
                appendLine("- أسلوب الطعام المفضل: $styleLabel")
                if (state.foodExclusions.isNotBlank()) {
                    appendLine("- أطعمة مستبعدة أو حساسية: ${state.foodExclusions.trim()}")
                }
                appendLine("- الأمراض المزمنة أو الحالات الصحية: ${condLabels.ifBlank { "لا يوجد" }}")
                appendLine()
                appendLine("【المطلوب في التقرير بدقة】")
                appendLine("1. قدّم ٣ خيارات مختلفة لقائمة وجبات يومية (الخيار ١، الخيار ٢، الخيار ٣) تطابق عدد الوجبات المحدد ($mealText) وتقترب من السعرات والبروتين المستهدفين، مع توضيح الكميات والسعرات التقريبية لكل وجبة.")
                if (isRamadan) {
                    appendLine("2. وضّح خطة السوائل والترطيب بين الإفطار والسحور، وما يُفضّل تجنبه لتفادي العطش والهبوط نهاراً.")
                } else {
                    appendLine("2. أدرج قسماً واضحاً بعنوان «ما المسموح تناوله أثناء ساعات الصيام المتقطع» (مثل الماء، القهوة السوداء، الشاي بدون سكر أو حليب، الماء الفوار، والأملاح/الإلكترولايت عند الحاجة) وما يكسر الصيام.")
                }
                if (hasDm && isRamadan) {
                    appendLine("3. نظراً لاختيار (السكري + وضع رمضان): صمّم وجبتي الإفطار والسحور بحيث تعتمدان على كربوهيدرات بطيئة الامتصاص مع بروتين وألياف لمنع هبوط السكر (نقص السكر) نهاراً وتفادي الارتفاع الحاد بعد الإفطار، واشرح التوجيهات العامة لتعديل توقيت أدوية السكري والأنسولين في رمضان وفق أحدث الإرشادات العالمية (مثل إرشادات IDF-DAR)، مع التشديد على علامات هبوط السكر ومتى يجب كسر الصيام فوراً.")
                } else if (hasDm) {
                    appendLine("3. نظراً لوجود (السكري): صمّم وجبات الصيام المتقطع بحيث تمنع حدوث هبوط السكر (Hypoglycemia) عبر موازنة الكربوهيدرات المعقدة مع البروتين والدهون الصحية والألياف، وحدّد إرشادات مراقبة السكر وعلامات الهبوط التي تستوجب كسر الصيام فوراً.")
                }
                if (hasAnyCond) {
                    appendLine("4. أضف تنبيهاً طبياً واضحاً ومخصّصاً للحالات الصحية المحددة ($condLabels) بضرورة مراجعة الطبيب المعالج لتعديل جرعات أو أوقات الأدوية قبل البدء بالخطة الغذائية أو الصيام، خاصةً لتفادي هبوط السكر لمرضى السكري.")
                }
            }
        } else {
            buildString {
                appendLine("Act as a clinical nutritionist. Please build a clear, practical diet report based on my observed profile and fasting settings:")
                appendLine()
                appendLine("[Profile & Calculated Daily Targets]")
                appendLine("- Sex: ${if (state.isMale) "Male" else "Female"} | Age: ${state.age} | Height: ${state.heightCm} cm")
                appendLine("- Current Weight: ${String.format(Locale.US, "%.1f", state.weightKg)} kg | Target Weight: ${String.format(Locale.US, "%.1f", state.targetWeightKg)} kg | BMI: ${String.format(Locale.US, "%.1f", metrics.bmi)}")
                appendLine("- Activity Level: $actLabel | Goal: $goalLabel")
                appendLine("- Target Intake: ${metrics.targetKcal} kcal/day | Protein: ${metrics.proteinG} g | Carbs: ${metrics.carbsG} g | Fat: ${metrics.fatG} g | Water: ${metrics.recommendedWaterMl} ml (${metrics.recommendedWaterCups} cups)")
                appendLine()
                appendLine("[Fasting Schedule & Food Preferences]")
                if (isRamadan) {
                    appendLine("- Active Mode: Ramadan Fasting (Fajr ${ramadanWindow.fajrFormatted} to Maghrib ${ramadanWindow.maghribFormatted} in ${settings.activeCityName()}).")
                    appendLine("- Requested Meals Between Maghrib and Fajr: $mealText (e.g., Iftar & Suhoor).")
                } else {
                    appendLine("- Intermittent Fasting Protocol: ${state.preset().labelEn} (${fastHours}h fast / ${eatHours}h eating window).")
                    appendLine("- Requested Meals Inside Eating Window: $mealText.")
                }
                appendLine("- Preferred Proteins/Foods: $foodLabels")
                appendLine("- Preferred Cuisine Style: $styleLabel")
                if (state.foodExclusions.isNotBlank()) {
                    appendLine("- Exclusions / Allergies: ${state.foodExclusions.trim()}")
                }
                appendLine("- Chronic Conditions: ${condLabels.ifBlank { "None" }}")
                appendLine()
                appendLine("[Required Report Sections]")
                appendLine("1. Provide 3 distinct daily menu options (Option 1, Option 2, Option 3) matching my exact meal count ($mealText) and daily calorie/protein targets, listing practical portions and approximate calories/protein per meal.")
                if (isRamadan) {
                    appendLine("2. Include a clear hydration strategy between Iftar and Suhoor and what to limit to prevent daytime dehydration or energy crashes.")
                } else {
                    appendLine("2. Include a dedicated section on what is permitted during fasting hours (plain water, black coffee, unsweetened tea, sparkling water, electrolytes/pinch of salt if needed) and what breaks the fast.")
                }
                if (hasDm && isRamadan) {
                    appendLine("3. Because both Diabetes (DM) and Ramadan Mode are selected: design Suhoor and Iftar specifically to prevent daytime hypoglycemia and post-Iftar spikes (slow-digesting complex carbs paired with protein, healthy fats, and fiber), AND summarize general DM medication/insulin timing adjustments for Ramadan according to the latest clinical guidelines (such as IDF-DAR), including glucose-monitoring checks and immediate fast-breaking thresholds for hypoglycemia.")
                } else if (hasDm) {
                    appendLine("3. Because Diabetes (DM) is selected: design the intermittent fasting meals specifically to prevent hypoglycemia using balanced slow-release carbs, protein, fiber, and healthy fats, and list hypoglycemia warning signs and when to break the fast immediately.")
                }
                if (hasAnyCond) {
                    appendLine("4. Include a clear clinical safety notice tailored to my selected condition(s) ($condLabels) advising me to consult my physician for medication adjustments before starting, with explicit caution regarding hypoglycemia for diabetic patients.")
                }
            }
        }
    }
}
