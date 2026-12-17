package com.makmirza.addon.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.ActivityStatsState
import com.makmirza.addon.data.ActivityStatsStore
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.BackupManager
import com.makmirza.addon.data.DayActivityStats
import com.makmirza.addon.data.FastingState
import com.makmirza.addon.data.FastingStore
import com.makmirza.addon.data.QuranState
import com.makmirza.addon.data.QuranStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsBackupTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val stats by ActivityStatsStore.flow(context).collectAsState(initial = ActivityStatsState())
    val quran by QuranStore.flow(context).collectAsState(initial = QuranState())
    val fasting by FastingStore.flow(context).collectAsState(initial = FastingState())

    // 0 = Day, 1 = Week (7d), 2 = Month (30d)
    var periodIdx by remember { mutableIntStateOf(1) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val payload = BackupManager.exportAll(context)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
                val msg = if (settings.isArabic) "✓ تم حفظ النسخة الاحتياطية بنجاح" else "✓ Backup file saved successfully"
                backupStatus = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
                val msg = if (settings.isArabic) "تعذّر حفظ ملف النسخة الاحتياطية" else "Could not write backup file"
                backupStatus = msg
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                }
                val res = BackupManager.importAll(context, raw, settings.isArabic)
                val msg = res.getOrElse { it.message ?: "Restore failed" }
                backupStatus = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            } catch (_: Throwable) {
                backupStatus = if (settings.isArabic) "تعذّر فتح الملف المحدد" else "Could not read selected file"
            }
        }
    }

    val windowDays = when (periodIdx) { 0 -> 1; 1 -> 7; else -> 30 }
    val curSum = remember(stats, periodIdx) { stats.summary(windowDays, offsetDays = 0) }
    val prevSum = remember(stats, periodIdx) { stats.summary(windowDays, offsetDays = windowDays) }
    val streak = remember(stats) { stats.currentStreak() }

    val trendPct: Int? = if (prevSum.totalScore > 0) {
        (((curSum.totalScore - prevSum.totalScore).toFloat() / prevSum.totalScore.toFloat()) * 100f).roundToInt()
    } else null

    // 1. Hero Motivational Analytics Card (Day / Week / Month)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2E1A2D4F), Color(0x240C1426), Color(0x32060A14))))
            .border(1.2.dp, Color(0x55D4AF37), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(20.dp))
                Text(
                    text = if (settings.isArabic) "تحليل الإنجاز والتحفيز" else "Progress & Motivation Analytics",
                    color = Color(0xFFFFE082),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Active Streak Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x2EF59E0B))
                    .border(1.dp, Color(0x66FBBF24), RoundedCornerShape(12.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(15.dp))
                Text(
                    text = if (settings.isArabic) "$streak يوم متواصل" else "${streak}d streak",
                    color = Color(0xFFFFE699),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Day / Week / Month Selector
        val pLabels = if (settings.isArabic) listOf("اليوم", "الأسبوع (٧ أيام)", "الشهر (٣٠ يوماً)")
                      else listOf("Today", "Week (7d)", "Month (30d)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pLabels.forEachIndexed { idx, lbl ->
                FilterChip(
                    selected = periodIdx == idx,
                    onClick = { periodIdx = idx },
                    label = { Text(lbl, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Motivational Insight Banner
        val motivationMsg = buildMotivationMessage(curSum.activeDays, windowDays, streak, curSum.quranPages, curSum.tasbeeh, settings.isArabic)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x28000000))
                .border(1.dp, Color(0x4034D399), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (settings.isArabic) {
                        "أيام الالتزام: ${curSum.activeDays} / $windowDays"
                    } else {
                        "Active Consistency: ${curSum.activeDays} / $windowDays days"
                    },
                    color = Color(0xFF34D399),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                if (trendPct != null) {
                    val sign = if (trendPct >= 0) "+" else ""
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(
                            Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = if (trendPct >= 0) Color(0xFF34D399) else Color(0xFFFBBF24),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$sign$trendPct%",
                            color = if (trendPct >= 0) Color(0xFF34D399) else Color(0xFFFBBF24),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Text(motivationMsg, color = Color(0xFFE2E8F0), fontSize = 12.sp, lineHeight = 17.sp)
        }

        // 6 Core Metric Tiles (2x3 Grid)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = if (settings.isArabic) "التسبيح والذكر" else "Tasbeeh",
                value = "${curSum.tasbeeh}",
                accent = Color(0xFFFFE082),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = if (settings.isArabic) "صفحات القرآن" else "Quran Pages",
                value = "${curSum.quranPages}",
                accent = Color(0xFF34D399),
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = if (settings.isArabic) "صفحات الحفظ" else "Hifz Pages",
                value = String.format(Locale.US, "%.1f", curSum.hifzPages),
                accent = Color(0xFF38BDF8),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = if (settings.isArabic) "الأذكار المنجزة" else "Athkar Done",
                value = "${curSum.athkarDone}",
                accent = Color(0xFFA78BFA),
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = if (settings.isArabic) "شرب الماء" else "Hydration",
                value = "${curSum.waterCups * 250} ml",
                accent = Color(0xFF7DD3FC),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = if (settings.isArabic) "صيام مكتمل" else "Fasts Done",
                value = "${curSum.fastsCompleted}",
                accent = Color(0xFFFBBF24),
                modifier = Modifier.weight(1f)
            )
        }
    }

    // 2. Period-Specific Visual Chart Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x3838BDF8), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (periodIdx) {
            0 -> {
                Text(
                    text = if (settings.isArabic) "تقدّم أهداف اليوم" else "Today's Habit Goals",
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                val today = stats.today()
                val dailyQuranGoal = quran.activeKhatmah().pagesPerDay().coerceAtLeast(4)
                GoalProgressRow(
                    label = if (settings.isArabic) "ورد القرآن اليومي (${today.quranPages} / $dailyQuranGoal ص)" else "Daily Quran (${today.quranPages} / $dailyQuranGoal p)",
                    frac = today.quranPages.toFloat() / dailyQuranGoal.toFloat(),
                    accent = Color(0xFF34D399)
                )
                GoalProgressRow(
                    label = if (settings.isArabic) "التسبيح اليومي (${today.tasbeeh} / ١٠٠)" else "Daily Tasbeeh (${today.tasbeeh} / 100)",
                    frac = today.tasbeeh.toFloat() / 100f,
                    accent = Color(0xFFD4AF37)
                )
                GoalProgressRow(
                    label = if (settings.isArabic) "الأذكار (${today.athkarDone} / ١٠)" else "Daily Athkar (${today.athkarDone} / 10)",
                    frac = today.athkarDone.toFloat() / 10f,
                    accent = Color(0xFFA78BFA)
                )
                GoalProgressRow(
                    label = if (settings.isArabic) "الماء (${today.waterCups} / ${fasting.waterGoalCups} أكواب)" else "Water (${today.waterCups} / ${fasting.waterGoalCups} cups)",
                    frac = today.waterCups.toFloat() / fasting.waterGoalCups.coerceAtLeast(1).toFloat(),
                    accent = Color(0xFF38BDF8)
                )
            }

            1 -> {
                val weekDays = remember(stats) { stats.lastNDays(7) }
                Text(
                    text = if (settings.isArabic) "مخطط نشاط آخر ٧ أيام" else "7-Day Activity Momentum",
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                WeeklyBarChart(days = weekDays, isArabic = settings.isArabic)
            }

            else -> {
                val monthDays = remember(stats) { stats.lastNDays(30) }
                val best = remember(stats) { stats.bestDayInLast(30) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (settings.isArabic) "خريطة الالتزام (آخر ٣٠ يوماً)" else "30-Day Consistency Heatmap",
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (best != null) {
                        Text(
                            text = if (settings.isArabic) "أفضل يوم: ${best.date.takeLast(5)}" else "Best: ${best.date.takeLast(5)}",
                            color = Color(0xFFFFE082),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                MonthlyHeatmapGrid(days = monthDays)
            }
        }
    }

    // 3. Portable Local JSON Backup & Restore Card (Zero Permissions, Works Across Any Phone)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x4AD4AF37), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (settings.isArabic) "النسخ الاحتياطي والاستعادة (ملف JSON محلي)" else "Local Backup & Restore (Portable JSON)",
            color = Color(0xFFFFE082),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (settings.isArabic) {
                "يحفظ ختمات القرآن وسجل الحفظ وإحصائيات التسبيح والأذكار والصيام والترطيب والمفضلة في ملف واحد قابل للنقل إلى أي جهاز جديد بدون كلمة مرور."
            } else {
                "Exports your Quran Khatmah 1 & 2, Hifz log, Tasbeeh history, Athkar, Fasting streaks, Hydration, Wisdom bookmarks & daily stats into one portable file that restores cleanly on any device."
            },
            color = Color(0xFFCBD5E1),
            fontSize = 11.5.sp,
            lineHeight = 16.5.sp
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { exportLauncher.launch(BackupManager.defaultFileName()) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (settings.isArabic) "تصدير نسخة" else "Export Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (settings.isArabic) "استعادة نسخة" else "Restore File", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        backupStatus?.let { msg ->
            Text(
                text = msg,
                color = if (msg.startsWith("✓")) Color(0xFF34D399) else Color(0xFFFBBF24),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun buildMotivationMessage(
    activeDays: Int,
    totalDays: Int,
    streak: Int,
    quranPages: Int,
    tasbeeh: Int,
    isArabic: Boolean
): String = when {
    streak >= 7 -> if (isArabic) {
        "🏆 ما شاء الله! سلسلة التزام $streak أيام متواصلة — أحبّ الأعمال إلى الله أدومها وإن قلّ."
    } else {
        "🏆 MashaAllah! $streak consecutive days active — consistency turns small deeds into mountains."
    }
    quranPages >= 20 || tasbeeh >= 300 -> if (isArabic) {
        "🌟 همّة عالية! أنجزت $quranPages صفحة من القرآن و $tasbeeh تسبيحة في هذه الفترة — بارك الله في وقتك."
    } else {
        "🌟 Strong momentum! $quranPages Quran pages and $tasbeeh Tasbeeh recorded in this window."
    }
    activeDays > 0 -> if (isArabic) {
        "✨ بداية مباركة ($activeDays من $totalDays أيام نشطة) — قليلٌ دائم خيرٌ من كثيرٍ منقطع."
    } else {
        "✨ Steady progress ($activeDays of $totalDays active days) — keep your daily rhythm glowing."
    }
    else -> if (isArabic) {
        "🌿 ابدأ اليوم بخطوة يسيرة: صفحة من القرآن أو ٣٣ تسبيحة لتُشعل سلسلتك اليومية."
    } else {
        "🌿 Start small today: 1 Quran page or 33 Tasbeeh will spark your consistency streak."
    }
}

@Composable
private fun StatTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x24050914))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = accent, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GoalProgressRow(label: String, frac: Float, accent: Color) {
    val clamped = frac.coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFE2E8F0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text("${(clamped * 100f).roundToInt()}%", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x24FFFFFF))
        ) {
            if (clamped > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun WeeklyBarChart(days: List<DayActivityStats>, isArabic: Boolean) {
    val maxScore = (days.maxOfOrNull { it.score() } ?: 100).coerceAtLeast(25)
    val locale = if (isArabic) Locale.forLanguageTag("ar-SA") else Locale.US

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
        ) {
            val count = days.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = slotW * 0.48f
            val bottom = size.height - 6f

            days.forEachIndexed { idx, d ->
                val frac = (d.score().toFloat() / maxScore.toFloat()).coerceIn(0.06f, 1f)
                val barH = (bottom - 8f) * frac
                val left = idx * slotW + (slotW - barW) * 0.5f

                // Track pill
                drawRoundRect(
                    color = Color(0x22FFFFFF),
                    topLeft = Offset(left, 6f),
                    size = Size(barW, bottom - 6f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                // Active score bar
                val barColor = when {
                    d.score() >= 65 -> Color(0xFF34D399)
                    d.score() > 0 -> Color(0xFFD4AF37)
                    else -> Color(0x3364748B)
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, bottom - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { d ->
                val dayName = try {
                    LocalDate.parse(d.date).dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                } catch (_: Throwable) {
                    d.date.takeLast(2)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayName, color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
                    Text("${d.score()}", color = if (d.score() > 0) Color(0xFFFFE082) else Color(0xFF475569), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MonthlyHeatmapGrid(days: List<DayActivityStats>) {
    // 5 rows x 6 columns = 30 days
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for (row in 0 until 5) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (col in 0 until 6) {
                    val idx = row * 6 + col
                    val d = days.getOrNull(idx)
                    val sc = d?.score() ?: 0
                    val cellColor = when {
                        sc >= 75 -> Color(0xFF10B981)
                        sc >= 45 -> Color(0xFFD4AF37)
                        sc >= 15 -> Color(0x7AD4AF37)
                        sc > 0 -> Color(0x4538BDF8)
                        else -> Color(0x1EFFFFFF)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.45f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(cellColor)
                            .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = d?.date?.takeLast(2) ?: "",
                            color = if (sc >= 45) Color.Black else Color(0xFFCBD5E1),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
