package com.makmirza.addon.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.FastingPreset
import com.makmirza.addon.data.FastingState
import com.makmirza.addon.data.FastingStore
import com.makmirza.addon.widgets.FastingWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FastingHealthTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val fastState by FastingStore.flow(context).collectAsState(initial = FastingState())

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val preset = fastState.preset()
    val progress = fastState.progressFraction(nowMs)
    val elapsedSec = fastState.elapsedMillis(nowMs) / 1000L
    val elapsedH = elapsedSec / 3600
    val elapsedM = (elapsedSec % 3600) / 60
    val elapsedS = elapsedSec % 60
    val remSec = ((fastState.targetMillis() - fastState.elapsedMillis(nowMs)) / 1000L).coerceAtLeast(0L)
    val remH = remSec / 3600
    val remM = (remSec % 3600) / 60
    val ringColor = when {
        !fastState.isFasting -> Color(0xFF38BDF8)
        progress >= 1f -> Color(0xFF34D399)
        else -> Color(0xFFD4AF37)
    }

    // 1. Luxury Fasting Chrono-Ring Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2E1A2C4E), Color(0x240C1426), Color(0x32060A14))))
            .border(1.2.dp, ringColor.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(19.dp))
                Text(
                    text = if (settings.isArabic) "حلقة الصيام الذكية" else "Fasting Chrono-Ring",
                    color = Color(0xFFFFE082),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (settings.isArabic) "سلسلة: ${fastState.streakDays} • مكتمل: ${fastState.completedCount}"
                       else "Streak: ${fastState.streakDays} • Done: ${fastState.completedCount}",
                color = Color(0xFF34D399),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FastingPreset.entries.forEach { p ->
                FilterChip(
                    selected = fastState.presetId == p.id,
                    onClick = {
                        scope.launch {
                            FastingStore.setPreset(context, p)
                            FastingWidgetProvider.updateAll(context)
                        }
                    },
                    label = { Text(if (settings.isArabic) p.labelAr else p.labelEn, fontSize = 11.5.sp) }
                )
            }
        }

        Box(modifier = Modifier.size(205.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(205.dp)) {
                val sw = 13.dp.toPx()
                val pad = sw
                val sz = Size(size.width - pad * 2, size.height - pad * 2)
                drawArc(Color(0x28FFFFFF), 0f, 360f, false, Offset(pad, pad), sz, style = Stroke(sw))
                if (fastState.isFasting) {
                    drawArc(
                        ringColor, -90f, 360f * progress.coerceIn(0.02f, 1f), false,
                        Offset(pad, pad), sz, style = Stroke(sw, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (fastState.isFasting) String.format(Locale.US, "%02d:%02d:%02d", elapsedH, elapsedM, elapsedS)
                           else "${preset.hours}:00:00",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (fastState.isFasting) {
                        if (remSec > 0L) {
                            if (settings.isArabic) "متبقي ${remH}س ${remM}د (${(progress * 100f).roundToInt()}%)"
                            else "Left ${remH}h ${remM}m (${(progress * 100f).roundToInt()}%)"
                        } else {
                            if (settings.isArabic) "✓ أتممت الهدف!" else "✓ Target Reached!"
                        }
                    } else {
                        if (settings.isArabic) "جاهز للبدء" else "Ready to Fast"
                    },
                    color = ringColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = fastState.stageLabel(settings.isArabic, nowMs),
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (fastState.isFasting) {
                FilterChip(
                    selected = false,
                    onClick = {
                        scope.launch {
                            FastingStore.adjustStartHours(context, -1)
                            FastingWidgetProvider.updateAll(context)
                        }
                    },
                    label = { Text(if (settings.isArabic) "قبل ساعة" else "-1h Start", fontSize = 11.sp) }
                )
            }
            Button(
                onClick = {
                    scope.launch {
                        FastingStore.toggleFast(context)
                        FastingWidgetProvider.updateAll(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (fastState.isFasting) Color(0xFFEF4444) else Color(0xFFD4AF37),
                    contentColor = if (fastState.isFasting) Color.White else Color.Black
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    if (fastState.isFasting) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (fastState.isFasting) {
                        if (settings.isArabic) "إنهاء الصيام" else "End Fast"
                    } else {
                        if (settings.isArabic) "بدء الصيام الآن" else "Start Fast Now"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // 2. Smart Hydration (+250 ml) & Morning/Evening Supplement Check-in (Auto-Paused While Fasting)
    val waterFrac = (fastState.waterCupsToday.toFloat() / fastState.waterGoalCups.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                Text(
                    text = if (settings.isArabic) "الترطيب والمكملات اليومية" else "Smart Hydration & Supplements",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${fastState.waterMlToday()} / ${fastState.waterGoalMl()} ml",
                color = Color(0xFF7DD3FC),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Fasting-aware reminder status pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (fastState.isFasting) Color(0x28FBBF24) else Color(0x2210B981))
                .border(1.dp, if (fastState.isFasting) Color(0x66FBBF24) else Color(0x5534D399), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = if (fastState.isFasting) {
                    if (settings.isArabic) "⏸ تذكيرات الماء متوقفة تلقائياً أثناء الصيام — ستُستأنف عند الإفطار"
                    else "⏸ Hydration alerts auto-paused while fasting — resumes when you break fast"
                } else {
                    if (settings.isArabic) "✓ نافذة الأكل مفتوحة — حافظ على شرب الماء والمكملات"
                    else "✓ Eating window open — stay hydrated and log supplements"
                },
                color = if (fastState.isFasting) Color(0xFFFDE68A) else Color(0xFFA7F3D0),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x26FFFFFF))
        ) {
            if (waterFrac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(waterFrac)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF34D399))))
                )
            }
        }

        // +250 ml / -250 ml Controls + Goal Presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { scope.launch { FastingStore.adjustWaterCups(context, -1) } },
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x24FFFFFF))
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White)
            }

            Button(
                onClick = { scope.launch { FastingStore.adjustWaterCups(context, +1) } },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (settings.isArabic) "إضافة كوب ماء (+٢٥٠ مل)" else "Add Cup (+250 ml)",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(6, 8, 10, 12).forEach { cups ->
                FilterChip(
                    selected = fastState.waterGoalCups == cups,
                    onClick = { scope.launch { FastingStore.setWaterGoalCups(context, cups) } },
                    label = { Text("${cups * 250 / 1000.0}L", fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Morning & Evening Supplement Check-in
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SupplementPill(
                label = if (settings.isArabic) "مكملات الصباح" else "Morning Supps",
                checked = fastState.morningSuppDone,
                onClick = { scope.launch { FastingStore.toggleMorningSupp(context) } },
                modifier = Modifier.weight(1f)
            )
            SupplementPill(
                label = if (settings.isArabic) "مكملات المساء" else "Evening Supps",
                checked = fastState.eveningSuppDone,
                onClick = { scope.launch { FastingStore.toggleEveningSupp(context) } },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "تفعيل تذكير الترطيب خارج وقت الصيام" else "Sync Hydration Alerts Outside Fast",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp
            )
            Switch(
                checked = fastState.hydrationRemindersEnabled,
                onCheckedChange = { scope.launch { FastingStore.setHydrationReminders(context, it) } }
            )
        }
    }
}

@Composable
private fun SupplementPill(label: String, checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (checked) Color(0x2E10B981) else Color(0x22000000))
            .border(1.dp, if (checked) Color(0xFF34D399) else Color(0x33FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.Medication,
            contentDescription = null,
            tint = if (checked) Color(0xFF34D399) else Color(0xFF94A3B8),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, color = if (checked) Color(0xFFA7F3D0) else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}
