package com.makmirza.addon.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.FastingPreset
import com.makmirza.addon.data.FastingState
import com.makmirza.addon.data.FastingStore
import com.makmirza.addon.data.MedicationState
import com.makmirza.addon.data.MedicationStore
import com.makmirza.addon.engines.DietPlanEngine
import com.makmirza.addon.widgets.FastingWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private fun formatDurationHms(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("Makmirza Diet Prompt", text))
}

private fun openGeminiAppOrWeb(context: Context, isArabic: Boolean) {
    try {
        val launch = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            return
        }
    } catch (_: Throwable) { }
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    } catch (_: Throwable) {
        Toast.makeText(
            context,
            if (isArabic) "تم نسخ الطلب — افتح Gemini والصقه هناك" else "Prompt copied — open Gemini and paste it",
            Toast.LENGTH_LONG
        ).show()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FastingHealthTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAr = settings.isArabic
    val state by FastingStore.flow(context).collectAsState(initial = FastingState())
    val medState by MedicationStore.flow(context).collectAsState(initial = MedicationState())

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.isFasting, state.ramadanMode) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(if (state.isFasting) 1000L else 15_000L)
        }
    }

    val metrics = remember(
        state.age, state.isMale, state.heightCm, state.weightKg,
        state.targetWeightKg, state.activityLevel, state.dietGoal,
        state.conditionsCsv, state.foodStyleId
    ) { DietPlanEngine.calculateMetrics(state) }

    val isHighBmi = metrics.bmi >= 25.0
    LaunchedEffect(isHighBmi, state.dietGoal) {
        if (isHighBmi && state.dietGoal == 2) {
            FastingStore.saveDietProfile(
                context = context,
                age = state.age,
                isMale = state.isMale,
                heightCm = state.heightCm,
                weightKg = state.weightKg,
                targetWeightKg = state.targetWeightKg,
                activityLevel = state.activityLevel,
                dietGoal = 0
            )
        }
    }

    val ramadanWin = remember(settings.lat, settings.lon, state.isFasting, state.startTimeMs, nowMs / 30_000L) {
        DietPlanEngine.computeRamadanWindow(settings.lat, settings.lon, state, nowMs)
    }

    // Editable profile fields synced with DataStore
    var ageText by remember(state.age) { mutableStateOf(state.age.toString()) }
    var heightText by remember(state.heightCm) { mutableStateOf(state.heightCm.toString()) }
    var weightText by remember(state.weightKg) { mutableStateOf(String.format(Locale.US, "%.1f", state.weightKg)) }
    var targetText by remember(state.targetWeightKg) { mutableStateOf(String.format(Locale.US, "%.1f", state.targetWeightKg)) }
    var exclusionsText by remember(state.foodExclusions) { mutableStateOf(state.foodExclusions) }
    var otherCondText by remember(state.otherConditionNote) { mutableStateOf(state.otherConditionNote) }
    var savedPlanText by remember(state.savedMealPlan) { mutableStateOf(state.savedMealPlan) }

    var showPromptDialog by remember { mutableStateOf(false) }
    var generatedPrompt by remember { mutableStateOf("") }

    fun persistProfileFromFields(
        isMaleOverride: Boolean = state.isMale,
        activityOverride: Int = state.activityLevel,
        goalOverride: Int = state.dietGoal
    ) {
        val ageVal = ageText.toIntOrNull() ?: state.age
        val hVal = heightText.toIntOrNull() ?: state.heightCm
        val wVal = weightText.replace(",", ".").toFloatOrNull() ?: state.weightKg
        val twVal = targetText.replace(",", ".").toFloatOrNull() ?: state.targetWeightKg
        val hM = (hVal.coerceIn(120, 230)) / 100.0
        val liveBmi = wVal.toDouble().coerceIn(35.0, 250.0) / (hM * hM)
        val safeGoal = if (liveBmi >= 25.0 && goalOverride == 2) 0 else goalOverride
        scope.launch {
            FastingStore.saveDietProfile(
                context = context,
                age = ageVal,
                isMale = isMaleOverride,
                heightCm = hVal,
                weightKg = wVal,
                targetWeightKg = twVal,
                activityLevel = activityOverride,
                dietGoal = safeGoal
            )
        }
    }

    // 1. INTERMITTENT FASTING TIMER & RAMADAN MODE CARD
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2A1A2847), Color(0x200B1120))))
            .border(1.1.dp, Color(0x55D4AF37), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(20.dp))
                Text(
                    text = if (isAr) "مؤقّت الصيام والدايت" else "Fasting & Diet Timer",
                    color = Color(0xFFFFE082),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isAr) "السلسلة: ${state.streakDays} يوم" else "Streak: ${state.streakDays}d",
                color = Color(0xFF34D399),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Active Timer Display
        val progress = if (state.ramadanMode) ramadanWin.progressFraction else state.progressFraction(nowMs)
        val mainClock = when {
            !state.isFasting -> if (state.ramadanMode) {
                if (isAr) "المغرب ${ramadanWin.maghribFormatted}" else "Maghrib ${ramadanWin.maghribFormatted}"
            } else {
                if (isAr) "جاهز للصيام (${state.effectiveTargetHours()} ساعة)" else "Ready (${state.effectiveTargetHours()}h Goal)"
            }
            state.ramadanMode -> formatDurationHms(ramadanWin.remainingMs)
            else -> formatDurationHms(state.elapsedMillis(nowMs))
        }
        val subClock = when {
            state.ramadanMode && state.isFasting ->
                if (isAr) "المتبقي حتى أذان المغرب (${ramadanWin.maghribFormatted}) • ${(progress * 100f).roundToInt()}%"
                else "Remaining until Maghrib (${ramadanWin.maghribFormatted}) • ${(progress * 100f).roundToInt()}%"
            state.ramadanMode ->
                if (isAr) "وضع رمضان: ينتهي الصيام تلقائياً عند المغرب في ${settings.activeCityName()}"
                else "Ramadan Mode: Fast automatically targets Maghrib in ${settings.activeCityName()}"
            else -> "${state.stageLabel(isAr, nowMs)} • ${(progress * 100f).roundToInt()}%"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x28000000))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(16.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(mainClock, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(subClock, color = Color(0xFFCBD5E1), fontSize = 11.5.sp)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                color = if (progress >= 1f) Color(0xFF34D399) else Color(0xFFD4AF37),
                trackColor = Color(0x28FFFFFF)
            )
        }

        // Start/End Fast + Adjust Start Hour
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.isFasting && !state.ramadanMode) {
                Button(
                    onClick = {
                        scope.launch {
                            FastingStore.adjustStartHours(context, -1)
                            FastingWidgetProvider.updateAll(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0x28FFFFFF), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.36f)
                ) {
                    Text(if (isAr) "-١ ساعة" else "-1h Start", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = {
                    scope.launch {
                        FastingStore.toggleFast(context)
                        FastingWidgetProvider.updateAll(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isFasting) Color(0xFFEF4444) else Color(0xFFD4AF37),
                    contentColor = if (state.isFasting) Color.White else Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    if (state.isFasting) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (state.isFasting) (if (isAr) "إنهاء الصيام" else "End Fast") else (if (isAr) "بدء الصيام الآن" else "Start Fasting Now"),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Ramadan Mode Switch (Single simple toggle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (state.ramadanMode) Color(0x2A10B981) else Color(0x18FFFFFF))
                .border(1.dp, if (state.ramadanMode) Color(0x6634D399) else Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        text = if (isAr) "وضع رمضان (ينتهي عند المغرب)" else "Ramadan Mode (Ends at Maghrib)",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isAr) {
                            if (state.hasDiabetes()) "يضبط العدّ للمغرب + خطة السكري وتعديل أوقات الأدوية"
                            else "يضبط وقت انتهاء الصيام تلقائياً على أذان المغرب (${ramadanWin.maghribFormatted})"
                        } else {
                            if (state.hasDiabetes()) "Targets Maghrib + switches Gemini prompt to Ramadan DM guidelines"
                            else "Syncs fasting end automatically to Maghrib (${ramadanWin.maghribFormatted})"
                        },
                        color = Color(0xFF94A3B8),
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp
                    )
                }
            }
            Switch(
                checked = state.ramadanMode,
                onCheckedChange = { on ->
                    scope.launch {
                        FastingStore.setRamadanMode(context, on)
                        FastingWidgetProvider.updateAll(context)
                    }
                }
            )
        }

        // Intermittent Fasting Protocol Chips (Shown when Ramadan Mode is OFF)
        if (!state.ramadanMode) {
            Text(
                text = if (isAr) "نظام الصيام المتقطع" else "Intermittent Fasting Protocol",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FastingPreset.entries.forEach { p ->
                    val selected = state.preset() == p
                    DietChip(
                        label = if (p == FastingPreset.CUSTOM) {
                            if (isAr) "مخصّص (${state.customFastHours}س)" else "Custom (${state.customFastHours}h)"
                        } else {
                            if (isAr) p.labelAr else p.labelEn
                        },
                        selected = selected,
                        accent = Color(0xFFD4AF37),
                        onClick = {
                            scope.launch {
                                FastingStore.setPreset(context, p)
                                FastingWidgetProvider.updateAll(context)
                            }
                        }
                    )
                }
            }

            if (state.preset() == FastingPreset.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAr) "عدد ساعات الصيام المخصّصة: ${state.customFastHours} ساعة" else "Custom Fast Hours: ${state.customFastHours}h",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DietChip(label = "-1h", selected = false, accent = Color(0xFF38BDF8)) {
                            scope.launch {
                                FastingStore.setCustomFastHours(context, state.customFastHours - 1)
                                FastingWidgetProvider.updateAll(context)
                            }
                        }
                        DietChip(label = "+1h", selected = false, accent = Color(0xFF38BDF8)) {
                            scope.launch {
                                FastingStore.setCustomFastHours(context, state.customFastHours + 1)
                                FastingWidgetProvider.updateAll(context)
                            }
                        }
                    }
                }
            }
        }

        // Meal Count Selector (1 or 2 recommended for IF; 3 optional)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isAr) {
                    if (state.ramadanMode) "عدد الوجبات بين المغرب والفجر" else "عدد الوجبات اليومية (للصيام المتقطع: ١ أو ٢)"
                } else {
                    if (state.ramadanMode) "Meals Between Maghrib & Fajr" else "Daily Meal Count (1 or 2 recommended for IF)"
                },
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3).forEach { count ->
                    val label = when (count) {
                        1 -> if (isAr) "وجبة واحدة" else "1 Meal"
                        2 -> if (isAr) "وجبتان" else "2 Meals"
                        else -> if (isAr) "٣ وجبات" else "3 Meals"
                    }
                    val selected = state.mealCount == count
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Color(0xFFD4AF37) else Color(0x1CFFFFFF))
                            .border(1.dp, if (selected) Color(0xFFFFE082) else Color(0x2EFFFFFF), RoundedCornerShape(12.dp))
                            .clickable { scope.launch { FastingStore.setMealCount(context, count) } }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (!state.ramadanMode && state.mealCount == 3 && state.preset() != FastingPreset.CUSTOM) {
                Text(
                    text = if (isAr) "ملاحظة: في الصيام المتقطع يُفضّل عادةً وجبة أو وجبتان لسهولة الالتزام بنافذة الأكل."
                    else "Tip: 1 or 2 meals usually fit an intermittent fasting window best.",
                    color = Color(0xFFFBBF24),
                    fontSize = 10.5.sp
                )
            }
        }
    }

    // 2. BODY PROFILE & OFFLINE MACRO CALCULATOR CARD
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isAr) "البيانات الجسدية وحساب السعرات" else "Body Profile & Daily Targets",
            color = Color(0xFF7DD3FC),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        // Sex + Goal Row
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DietChip(if (isAr) "ذكر" else "Male", state.isMale, Color(0xFF38BDF8)) { persistProfileFromFields(isMaleOverride = true) }
            DietChip(if (isAr) "أنثى" else "Female", !state.isMale, Color(0xFF38BDF8)) { persistProfileFromFields(isMaleOverride = false) }
            DietChip(if (isAr) "إنقاص وزن" else "Lose", state.dietGoal == 0, Color(0xFF34D399)) { persistProfileFromFields(goalOverride = 0) }
            DietChip(if (isAr) "تثبيت" else "Maintain", state.dietGoal == 1, Color(0xFF34D399)) { persistProfileFromFields(goalOverride = 1) }
            DietChip(
                label = if (isAr) "زيادة" else "Gain",
                selected = !isHighBmi && state.dietGoal == 2,
                accent = Color(0xFF34D399),
                enabled = !isHighBmi
            ) { persistProfileFromFields(goalOverride = 2) }
        }
        if (isHighBmi) {
            Text(
                text = if (isAr) "تم تعطيل خيار زيادة الوزن لأن مؤشر كتلة الجسم مرتفع (25 أو أعلى)."
                else "Weight Gain is disabled while BMI is elevated (25.0 or higher).",
                color = Color(0xFFFBBF24),
                fontSize = 10.5.sp
            )
        }

        // 2x2 Compact Numeric Inputs (Explicit White Typing Ink)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = ageText,
                onValueChange = { ageText = it.filter { c -> c.isDigit() }.take(3); persistProfileFromFields() },
                label = { Text(if (isAr) "العمر" else "Age") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it.filter { c -> c.isDigit() }.take(3); persistProfileFromFields() },
                label = { Text(if (isAr) "الطول (سم)" else "Height (cm)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' }.take(5); persistProfileFromFields() },
                label = { Text(if (isAr) "الوزن الحالي (كجم)" else "Weight (kg)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it.filter { c -> c.isDigit() || c == '.' }.take(5); persistProfileFromFields() },
                label = { Text(if (isAr) "الوزن المستهدف (كجم)" else "Target (kg)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
        }

        // Activity Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                0 to (if (isAr) "مكتبي" else "Sedentary"),
                1 to (if (isAr) "نشاط خفيف" else "Light"),
                2 to (if (isAr) "نشاط متوسط" else "Moderate"),
                3 to (if (isAr) "نشاط عالٍ" else "Active")
            ).forEach { (idx, lbl) ->
                DietChip(lbl, state.activityLevel == idx, Color(0xFFD4AF37)) {
                    persistProfileFromFields(activityOverride = idx)
                }
            }
        }

        // Calculated Summary Readout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x28000000))
                .border(1.dp, Color(0x3334D399), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricMiniPill(if (isAr) "السعرات" else "Calories", "${metrics.targetKcal}", Color(0xFFFFE082), Modifier.weight(1f))
                MetricMiniPill(if (isAr) "بروتين" else "Protein", "${metrics.proteinG}g", Color(0xFF34D399), Modifier.weight(1f))
                MetricMiniPill(if (isAr) "كارب" else "Carbs", "${metrics.carbsG}g", Color(0xFF38BDF8), Modifier.weight(1f))
                MetricMiniPill(if (isAr) "دهون" else "Fat", "${metrics.fatG}g", Color(0xFFF472B6), Modifier.weight(1f))
            }
            BmiHorizontalGauge(bmi = metrics.bmi, isArabic = isAr)
            val bmiStr = String.format(Locale.US, "%.1f", metrics.bmi)
            val etaStr = metrics.estimatedWeeksToGoal?.let {
                if (isAr) " • المدة التقريبية: ~$it أسبوع" else " • Est. ~$it wks"
            } ?: ""
            Text(
                text = if (isAr) "BMI: $bmiStr • الأيض الأساسي: ${metrics.bmrKcal} • الماء المقترح: ${metrics.recommendedWaterMl} مل$etaStr"
                else "BMI: $bmiStr • BMR: ${metrics.bmrKcal} • Suggested Water: ${metrics.recommendedWaterMl} ml$etaStr",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
            if (state.waterGoalCups != metrics.recommendedWaterCups) {
                TextButton(
                    onClick = {
                        scope.launch {
                            FastingStore.setWaterGoalCups(context, metrics.recommendedWaterCups)
                            Toast.makeText(
                                context,
                                if (isAr) "✓ تم ضبط هدف الماء إلى ${metrics.recommendedWaterCups} أكواب"
                                else "✓ Water goal synced to ${metrics.recommendedWaterCups} cups",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text(
                        text = if (isAr) "مزامنة هدف الماء (${metrics.recommendedWaterCups} أكواب)" else "Sync Water Goal (${metrics.recommendedWaterCups} cups)",
                        color = Color(0xFF38BDF8),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // 3. PREFERRED FOODS & CHRONIC CONDITIONS CARD
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x38D4AF37), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(19.dp))
            Text(
                text = if (isAr) "تفضيلات الطعام والحالة الصحية" else "Food Preferences & Health Profile",
                color = Color(0xFFFFE082),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = if (isAr) "الأطعمة المفضلة (اختر ما يناسبك):" else "Preferred Proteins & Foods:",
            color = Color(0xFFCBD5E1),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        val selFoods = state.preferredFoodsSet()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DietPlanEngine.FOOD_OPTIONS.forEach { item ->
                DietChip(
                    label = if (isAr) item.labelAr else item.labelEn,
                    selected = selFoods.contains(item.id),
                    accent = Color(0xFF34D399),
                    onClick = { scope.launch { FastingStore.togglePreferredFood(context, item.id) } }
                )
            }
        }

        Text(
            text = if (isAr) "أسلوب الوجبات:" else "Meal Style:",
            color = Color(0xFFCBD5E1),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DietPlanEngine.FOOD_STYLES.forEach { item ->
                DietChip(
                    label = if (isAr) item.labelAr else item.labelEn,
                    selected = state.foodStyleId == item.id,
                    accent = Color(0xFF38BDF8),
                    onClick = { scope.launch { FastingStore.setFoodStyle(context, item.id) } }
                )
            }
        }

        OutlinedTextField(
            value = exclusionsText,
            onValueChange = { exclusionsText = it; scope.launch { FastingStore.setFoodExclusions(context, it) } },
            label = { Text(if (isAr) "مستبعدات أو حساسية طعام (اختياري)" else "Exclusions / Allergies (optional)") },
            singleLine = true,
            textStyle = TextStyle(color = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider(color = Color(0x22FFFFFF))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
            Text(
                text = if (isAr) "الأمراض المزمنة (لتخصيص الخطة وتنبيهات السلامة):" else "Chronic Conditions (for tailored safety & meals):",
                color = Color(0xFFFDE68A),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        val selConds = state.conditionsSet()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DietChip(
                label = if (isAr) "لا يوجد" else "None",
                selected = selConds.isEmpty() && state.otherConditionNote.isBlank(),
                accent = Color(0xFF34D399),
                onClick = {
                    otherCondText = ""
                    scope.launch { FastingStore.toggleCondition(context, "none") }
                }
            )
            DietPlanEngine.CHRONIC_CONDITIONS.forEach { item ->
                DietChip(
                    label = if (isAr) item.labelAr else item.labelEn,
                    selected = selConds.contains(item.id),
                    accent = Color(0xFFF59E0B),
                    onClick = { scope.launch { FastingStore.toggleCondition(context, item.id) } }
                )
            }
        }

        OutlinedTextField(
            value = otherCondText,
            onValueChange = { otherCondText = it; scope.launch { FastingStore.setOtherConditionNote(context, it) } },
            label = { Text(if (isAr) "حالة صحية أخرى أو أدوية مهمة (اختياري)" else "Other condition or medication note (optional)") },
            singleLine = true,
            textStyle = TextStyle(color = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        if (state.hasAnyCondition()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x28F59E0B))
                    .border(1.dp, Color(0x66FBBF24), RoundedCornerShape(14.dp))
                    .padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                Text(
                    text = if (isAr) {
                        if (state.hasDiabetes()) {
                            "تنبيه طبي مهم: يرجى مراجعة الطبيب لتعديل أوقات وجرعات أدوية السكري قبل الصيام" +
                                (if (state.ramadanMode) " في رمضان" else "") +
                                "، والحذر من أعراض هبوط السكر (رجفة، تعرق، دوخة) وكسر الصيام فوراً عند حدوثها."
                        } else {
                            "تنبيه طبي: الخطط الغذائية للإرشاد العام فقط — يرجى مراجعة الطبيب المعالج لتعديل أي أدوية بما يتناسب مع الصيام."
                        }
                    } else {
                        if (state.hasDiabetes()) {
                            "Clinical Safety Notice: Consult your physician to adjust diabetes medication/insulin timing before fasting" +
                                (if (state.ramadanMode) " during Ramadan" else "") +
                                ", monitor blood glucose, and break the fast immediately if hypoglycemia occurs."
                        } else {
                            "Medical Notice: Diet plans are general wellness guidance — consult your physician before adjusting any medications."
                        }
                    },
                    color = Color(0xFFFEF3C7),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }

    // 4. ONE-TAP ASK GEMINI (3 MENU OPTIONS) + OFFLINE SAVED PLAN CARD
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0x260F2942), Color(0x220B1120))))
            .border(1.2.dp, Color(0x6638BDF8), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isAr) "مساعد الخطة الغذائية عبر Gemini" else "AI Meal Plan Generator (3 Menu Options)",
            color = Color(0xFF7DD3FC),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isAr) {
                "ينشئ طلباً احترافياً ببياناتك وسعراتك وحالتك الصحية لتحصل من Gemini على ٣ خيارات لقائمة وجبات + المسموح أثناء الصيام (بدون استهلاك بطارية أو اتصال خلفي)."
            } else {
                "Builds a tailored prompt from your exact calories, fasting schedule, foods & conditions so Gemini gives you 3 menu options + fasting allowances (zero background battery drain)."
            },
            color = Color(0xFFCBD5E1),
            fontSize = 11.5.sp,
            lineHeight = 16.5.sp
        )

        // Prominent Raised 3D-Styled Gemini Action Button
        val btnShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, btnShape, ambientColor = Color(0xFF38BDF8), spotColor = Color(0xFF38BDF8))
                .clip(btnShape)
                .background(Color(0xFF073554))
                .padding(bottom = 3.dp)
                .clip(btnShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFFD4AF37), Color(0xFF38BDF8))))
                .border(1.dp, Color(0xCCFFFFFF), btnShape)
                .clickable {
                    persistProfileFromFields()
                    generatedPrompt = DietPlanEngine.buildGeminiPrompt(state, metrics, settings, ramadanWin)
                    copyToClipboard(context, generatedPrompt)
                    showPromptDialog = true
                }
                .padding(vertical = 13.dp, horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                Text(
                    text = if (isAr) "اسأل Gemini: أنشئ ٣ خيارات للوجبات" else "Ask Gemini: Generate 3 Menu Options",
                    color = Color.Black,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        OutlinedTextField(
            value = savedPlanText,
            onValueChange = { savedPlanText = it },
            label = { Text(if (isAr) "الصق خطتك المختارة من Gemini هنا لحفظها بدون إنترنت" else "Paste your chosen Gemini menu here for offline viewing") },
            minLines = 3,
            maxLines = 7,
            textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                scope.launch {
                    FastingStore.setSavedMealPlan(context, savedPlanText)
                    Toast.makeText(
                        context,
                        if (isAr) "✓ تم حفظ خطتك الغذائية محلياً" else "✓ Meal plan saved offline",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0x28FFFFFF), contentColor = Color(0xFFFFE082)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isAr) "حفظ الخطة للمطالعة بدون إنترنت" else "Save Plan Offline", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    // 4b. MEDICATION REMINDERS QUICK LAUNCH CARD
    val medDueCount = remember(medState, nowMs) { medState.dueNowDoses(nowMs).size }
    val medActiveCount = remember(medState, nowMs) { medState.activeCount() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x1EFFFFFF))
            .border(1.1.dp, if (medDueCount > 0) Color(0xFFFBBF24) else Color(0x4438BDF8), RoundedCornerShape(20.dp))
            .clickable {
                context.startActivity(Intent(context, MedicationActivity::class.java))
            }
            .padding(15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.Medication, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(24.dp))
            Column {
                Text(
                    text = if (isAr) "جدول الأدوية والتذكير" else "Medication Schedule & Reminders",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        medDueCount > 0 -> if (isAr) "مستحق الآن: $medDueCount جرعة — اضغط للعرض" else "Due now: $medDueCount dose(s) — tap to view"
                        medActiveCount > 0 -> if (isAr) "أدوية نشطة: $medActiveCount • اضغط للإدارة أو التجديد" else "Active meds: $medActiveCount • tap to manage or renew"
                        else -> if (isAr) "أضف أدويتك ليقسّمها التطبيق يومياً مع ويدجت خاص" else "Add medications for auto-divided schedule & privacy widget"
                    },
                    color = if (medDueCount > 0) Color(0xFFFDE68A) else Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
        }
        Text(
            text = if (isAr) "فتح ←" else "Open →",
            color = Color(0xFF38BDF8),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }

    // 5. HYDRATION (+250 ML) & DAILY SUPPLEMENTS CARD
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.LocalDrink, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(19.dp))
                Text(
                    text = if (isAr) "الترطيب والمكملات اليومية" else "Daily Hydration & Supplements",
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${state.waterMlToday()} / ${state.waterGoalMl()} ml",
                color = Color(0xFF7DD3FC),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        val waterPct = (state.waterCupsToday.toFloat() / state.waterGoalCups.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { waterPct },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
            color = Color(0xFF38BDF8),
            trackColor = Color(0x28FFFFFF)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { scope.launch { FastingStore.adjustWaterCups(context, -1) } },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0x24FFFFFF), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.35f)
            ) {
                Text("-250 ml", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { scope.launch { FastingStore.adjustWaterCups(context, +1) } },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.65f)
            ) {
                Text(if (isAr) "+٢٥٠ مل ماء (${state.waterCupsToday}/${state.waterGoalCups})" else "+250 ml Water (${state.waterCupsToday}/${state.waterGoalCups})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { scope.launch { FastingStore.toggleMorningSupp(context) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.morningSuppDone) Color(0xFF10B981) else Color(0x22FFFFFF),
                    contentColor = if (state.morningSuppDone) Color.Black else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(if (state.morningSuppDone) Icons.Rounded.CheckCircle else Icons.Rounded.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isAr) "مكملات الصباح" else "Morning Supp", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { scope.launch { FastingStore.toggleEveningSupp(context) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.eveningSuppDone) Color(0xFF10B981) else Color(0x22FFFFFF),
                    contentColor = if (state.eveningSuppDone) Color.Black else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(if (state.eveningSuppDone) Icons.Rounded.CheckCircle else Icons.Rounded.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isAr) "مكملات المساء" else "Evening Supp", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // GEMINI PROMPT PREVIEW & LAUNCH DIALOG
    if (showPromptDialog) {
        AlertDialog(
            onDismissRequest = { showPromptDialog = false },
            containerColor = Color(0xFF0E1525),
            titleContentColor = Color(0xFFFFE082),
            textContentColor = Color(0xFFE2E8F0),
            title = {
                Text(
                    text = if (isAr) "تم تجهيز ونسخ طلب Gemini ✓" else "Gemini Prompt Ready & Copied ✓",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isAr) "تم نسخ الطلب تلقائياً. اضغط «فتح Gemini» ثم الصق النص للحصول على ٣ خيارات وجبات مخصّصة لك:"
                        else "Copied to clipboard. Tap \"Open Gemini\" and paste it to receive your 3 tailored menu options:",
                        fontSize = 12.sp,
                        color = Color(0xFF7DD3FC)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x33000000))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(generatedPrompt, color = Color(0xFFE2E8F0), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        copyToClipboard(context, generatedPrompt)
                        showPromptDialog = false
                        openGeminiAppOrWeb(context, isAr)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (isAr) "فتح Gemini" else "Open Gemini", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, generatedPrompt)
                            }
                            context.startActivity(Intent.createChooser(share, if (isAr) "مشاركة الطلب مع" else "Share prompt to"))
                        }
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(if (isAr) "مشاركة" else "Share", color = Color(0xFF38BDF8))
                    }
                    TextButton(
                        onClick = {
                            copyToClipboard(context, generatedPrompt)
                            Toast.makeText(context, if (isAr) "✓ تم النسخ" else "✓ Copied", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(if (isAr) "نسخ" else "Copy", color = Color(0xFF94A3B8))
                    }
                }
            }
        )
    }
}

@Composable
private fun BmiHorizontalGauge(bmi: Double, isArabic: Boolean) {
    val minBmi = 14.0
    val maxBmi = 40.0
    val fraction = ((bmi - minBmi) / (maxBmi - minBmi)).coerceIn(0.0, 1.0).toFloat()

    val (zoneLabel, zoneColor) = when {
        bmi < 16.5 -> (if (isArabic) "نقص وزن شديد" else "Severely Underweight") to Color(0xFFEF4444)
        bmi < 18.5 -> (if (isArabic) "نقص وزن" else "Underweight") to Color(0xFFFBBF24)
        bmi < 25.0 -> (if (isArabic) "الوزن المثالي" else "Ideal Zone") to Color(0xFF10B981)
        bmi < 30.0 -> (if (isArabic) "زيادة وزن" else "Overweight") to Color(0xFFFBBF24)
        else -> (if (isArabic) "سمنة" else "Obese") to Color(0xFFEF4444)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isArabic) "مؤشر كتلة الجسم: ${String.format(Locale.US, "%.1f", bmi)}"
                else "BMI: ${String.format(Locale.US, "%.1f", bmi)}",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = zoneLabel,
                color = zoneColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val barTop = 12.dp.toPx()
            val barHeight = 9.dp.toPx()
            val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

            // Red -> Yellow -> Green (18.5..24.9) -> Yellow -> Red along [14..40]
            val gradient = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFDC2626),
                    0.09f to Color(0xFFEF4444),
                    0.14f to Color(0xFFFBBF24),
                    0.173f to Color(0xFF10B981),
                    0.420f to Color(0xFF10B981),
                    0.475f to Color(0xFFFBBF24),
                    0.595f to Color(0xFFFBBF24),
                    0.645f to Color(0xFFEF4444),
                    1.00f to Color(0xFFDC2626)
                ),
                startX = 0f,
                endX = size.width
            )

            drawRoundRect(
                brush = gradient,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barHeight),
                cornerRadius = radius
            )

            // Subtle boundary ticks at 18.5, 25.0, 30.0
            listOf(18.5, 25.0, 30.0).forEach { mark ->
                val x = (((mark - minBmi) / (maxBmi - minBmi)) * size.width).toFloat()
                drawLine(
                    color = Color(0xCC060A14),
                    start = Offset(x, barTop),
                    end = Offset(x, barTop + barHeight),
                    strokeWidth = 1.6.dp.toPx()
                )
            }

            // Live BMI Marker Pointer + Glowing Dot
            val mx = (fraction * size.width).coerceIn(6.dp.toPx(), size.width - 6.dp.toPx())
            val tri = Path().apply {
                moveTo(mx, barTop - 1.dp.toPx())
                lineTo(mx - 5.dp.toPx(), 2.dp.toPx())
                lineTo(mx + 5.dp.toPx(), 2.dp.toPx())
                close()
            }
            drawPath(path = tri, color = Color.White)
            drawCircle(
                color = Color(0xFF060A14),
                radius = 5.5.dp.toPx(),
                center = Offset(mx, barTop + barHeight / 2f)
            )
            drawCircle(
                color = Color.White,
                radius = 3.6.dp.toPx(),
                center = Offset(mx, barTop + barHeight / 2f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("14", color = Color(0xFF94A3B8), fontSize = 9.5.sp)
            Text(if (isArabic) "18.5 مثالي 24.9" else "18.5 Ideal 24.9", color = Color(0xFF34D399), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
            Text("30+", color = Color(0xFFF87171), fontSize = 9.5.sp)
        }
    }
}

@Composable
private fun DietChip(
    label: String,
    selected: Boolean,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bgColor = when {
        !enabled -> Color(0x0DFFFFFF)
        selected -> accent.copy(alpha = 0.28f)
        else -> Color(0x18FFFFFF)
    }
    val borderColor = when {
        !enabled -> Color(0x1AFFFFFF)
        selected -> accent
        else -> Color(0x2EFFFFFF)
    }
    val textColor = when {
        !enabled -> Color(0x5594A3B8)
        selected -> Color.White
        else -> Color(0xFFCBD5E1)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .border(
                width = if (selected && enabled) 1.3.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.5.sp,
            fontWeight = if (selected && enabled) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun MetricMiniPill(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        Text(title, color = Color(0xFF94A3B8), fontSize = 10.5.sp)
    }
}
