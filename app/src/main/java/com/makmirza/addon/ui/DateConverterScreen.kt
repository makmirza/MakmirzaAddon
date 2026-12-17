package com.makmirza.addon.ui

import android.graphics.Paint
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.engines.HijriDateEngine
import com.makmirza.addon.renderers.ThuluthFontLoader
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.chrono.HijrahDate
import kotlin.math.abs

@Composable
fun DateConverterTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val thuluthTypeface = remember(context) { ThuluthFontLoader.get(context) }

    var isGregorianToHijri by remember { mutableStateOf(true) }

    val today = remember { LocalDate.now() }
    val todayHijri = remember(settings.hijriDayOffset) {
        HijriDateEngine.gregorianToHijri(today, settings.hijriDayOffset)
    }

    var gYear by remember { mutableIntStateOf(today.year) }
    var gMonth by remember { mutableIntStateOf(today.monthValue) }
    var gDay by remember { mutableIntStateOf(today.dayOfMonth) }

    var hYear by remember { mutableIntStateOf(todayHijri.year) }
    var hMonth by remember { mutableIntStateOf(todayHijri.month) }
    var hDay by remember { mutableIntStateOf(todayHijri.day) }

    val safeGregMaxDay = LocalDate.of(gYear.coerceIn(1900, 2100), gMonth.coerceIn(1, 12), 1).lengthOfMonth()
    val selectedGreg = LocalDate.of(gYear.coerceIn(1900, 2100), gMonth.coerceIn(1, 12), gDay.coerceIn(1, safeGregMaxDay))

    val safeHijriMaxDay = HijrahDate.of(hYear.coerceIn(1350, 1550), hMonth.coerceIn(1, 12), 1).lengthOfMonth()
    val resolvedGreg = if (isGregorianToHijri) {
        selectedGreg
    } else {
        HijriDateEngine.hijriToGregorian(
            hYear.coerceIn(1350, 1550),
            hMonth.coerceIn(1, 12),
            hDay.coerceIn(1, safeHijriMaxDay),
            settings.hijriDayOffset
        )
    }
    val resolvedHijri = HijriDateEngine.gregorianToHijri(resolvedGreg, settings.hijriDayOffset)

    // Hero Result Card with Thuluth Arabic Day Name
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x44D4AF37), RoundedCornerShape(22.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD4AF37.toInt()
                textAlign = Paint.Align.CENTER
                typeface = thuluthTypeface
                textSize = 72f
                setShadowLayer(4f, 0f, 2f, 0xCC000000.toInt())
            }
            val fm = paint.fontMetrics
            val y = size.height * 0.5f - (fm.ascent + fm.descent) * 0.5f
            drawContext.canvas.nativeCanvas.drawText(resolvedHijri.dayNameAr, size.width * 0.5f, y, paint)
        }

        Text(
            text = "${HijriDateEngine.toArabicDigits(resolvedHijri.day.toString())} ${resolvedHijri.monthNameAr} ${HijriDateEngine.toArabicDigits(resolvedHijri.year.toString())}هـ",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${resolvedHijri.day} ${resolvedHijri.monthNameEn} ${resolvedHijri.year}H  •  ${HijriDateEngine.formatGregorian(resolvedGreg, settings.isArabic)} (${resolvedHijri.dayNameEn})",
            color = Color(0xFF38BDF8),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    isGregorianToHijri = !isGregorianToHijri
                    gYear = resolvedGreg.year
                    gMonth = resolvedGreg.monthValue
                    gDay = resolvedGreg.dayOfMonth
                    hYear = resolvedHijri.year
                    hMonth = resolvedHijri.month
                    hDay = resolvedHijri.day
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    text = if (isGregorianToHijri) {
                        if (settings.isArabic) "ميلادي ← هجري" else "Gregorian -> Hijri"
                    } else {
                        if (settings.isArabic) "هجري ← ميلادي" else "Hijri -> Gregorian"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = {
                    val nowG = LocalDate.now()
                    val nowH = HijriDateEngine.gregorianToHijri(nowG, settings.hijriDayOffset)
                    gYear = nowG.year; gMonth = nowG.monthValue; gDay = nowG.dayOfMonth
                    hYear = nowH.year; hMonth = nowH.month; hDay = nowH.day
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0x28FFFFFF), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text(if (settings.isArabic) "اليوم" else "Today", fontSize = 12.sp)
            }
        }
    }

    // Input Stepper Controls
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x18FFFFFF))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isGregorianToHijri) {
                if (settings.isArabic) "اختر التاريخ الميلادي" else "Select Gregorian Date"
            } else {
                if (settings.isArabic) "اختر التاريخ الهجري (أم القرى)" else "Select Hijri Date (Umm Al-Qura)"
            },
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )

        if (isGregorianToHijri) {
            DateStepperRow(
                label = if (settings.isArabic) "السنة" else "Year",
                display = gYear.toString(),
                onMinus = { gYear = (gYear - 1).coerceAtLeast(1900) },
                onPlus = { gYear = (gYear + 1).coerceAtMost(2100) }
            )
            DateStepperRow(
                label = if (settings.isArabic) "الشهر" else "Month",
                display = "$gMonth",
                onMinus = { gMonth = if (gMonth <= 1) 12 else gMonth - 1 },
                onPlus = { gMonth = if (gMonth >= 12) 1 else gMonth + 1 }
            )
            DateStepperRow(
                label = if (settings.isArabic) "اليوم" else "Day",
                display = gDay.coerceIn(1, safeGregMaxDay).toString(),
                onMinus = { gDay = if (gDay <= 1) safeGregMaxDay else gDay - 1 },
                onPlus = { gDay = if (gDay >= safeGregMaxDay) 1 else gDay + 1 }
            )
        } else {
            DateStepperRow(
                label = if (settings.isArabic) "السنة الهجرية" else "Hijri Year",
                display = "${hYear}H",
                onMinus = { hYear = (hYear - 1).coerceAtLeast(1350) },
                onPlus = { hYear = (hYear + 1).coerceAtMost(1550) }
            )
            DateStepperRow(
                label = if (settings.isArabic) "الشهر الهجري" else "Hijri Month",
                display = if (settings.isArabic) "$hMonth - ${HijriDateEngine.monthsAr[hMonth - 1]}"
                          else "$hMonth - ${HijriDateEngine.monthsEn[hMonth - 1]}",
                onMinus = { hMonth = if (hMonth <= 1) 12 else hMonth - 1 },
                onPlus = { hMonth = if (hMonth >= 12) 1 else hMonth + 1 }
            )
            DateStepperRow(
                label = if (settings.isArabic) "اليوم" else "Day",
                display = hDay.coerceIn(1, safeHijriMaxDay).toString(),
                onMinus = { hDay = if (hDay <= 1) safeHijriMaxDay else hDay - 1 },
                onPlus = { hDay = if (hDay >= safeHijriMaxDay) 1 else hDay + 1 }
            )
        }

        // Synced Moon-Sighting Adjustment
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "تعديل رؤية الهلال" else "Moon-Sighting Offset",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(-1, 0, 1).forEach { off ->
                    FilterChip(
                        selected = settings.hijriDayOffset == off,
                        onClick = {
                            scope.launch {
                                AddonPrefsRepository.setHijriOffset(context, off)
                                WidgetRefreshWorker.refreshAllWidgets(context)
                            }
                        },
                        label = { Text("${if (off > 0) "+" else ""}$off", fontSize = 11.sp) }
                    )
                }
            }
        }
    }

    // Days Between Two Dates Calculator
    var targetDate by remember { mutableStateOf(LocalDate.of(2027, 2, 8)) } // 1 Ramadan 1448H
    val diffDays = HijriDateEngine.daysBetween(resolvedGreg, targetDate)
    val absDays = abs(diffDays)
    val weeks = absDays / 7
    val remDays = absDays % 7

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, Color(0x2838BDF8), RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (settings.isArabic) "حاسبة الفرق بين تاريخين" else "Days Between Dates",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${HijriDateEngine.formatGregorian(resolvedGreg, settings.isArabic)}  ↔  ${HijriDateEngine.formatGregorian(targetDate, settings.isArabic)}",
            color = Color(0xFF94A3B8),
            fontSize = 12.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x26000000))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (settings.isArabic) "$absDays يوم" else "$absDays Days",
                    color = Color(0xFFD4AF37),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (settings.isArabic) "$weeks أسبوع و $remDays يوم" else "$weeks weeks, $remDays days",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp
                )
            }
            Text(
                text = when {
                    diffDays > 0 -> if (settings.isArabic) "متبقي" else "Ahead"
                    diffDays < 0 -> if (settings.isArabic) "مضى" else "Ago"
                    else -> if (settings.isArabic) "نفس اليوم" else "Same Day"
                },
                color = Color(0xFF34D399),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Quick Milestone Targets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val presets = listOf(
                Pair(if (settings.isArabic) "اليوم" else "Today", LocalDate.now()),
                Pair(if (settings.isArabic) "رمضان ١٤٤٨" else "Ramadan 1448H", LocalDate.of(2027, 2, 8)),
                Pair(if (settings.isArabic) "عيد الفطر" else "Eid Al-Fitr", LocalDate.of(2027, 3, 9)),
                Pair(if (settings.isArabic) "عيد الأضحى" else "Eid Al-Adha", LocalDate.of(2027, 5, 16))
            )
            presets.forEach { (label, date) ->
                FilterChip(
                    selected = targetDate == date,
                    onClick = { targetDate = date },
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(-30L, -1L, 1L, 30L).forEach { shift ->
                FilterChip(
                    selected = false,
                    onClick = { targetDate = targetDate.plusDays(shift) },
                    label = { Text("${if (shift > 0) "+" else ""}${shift}d", fontSize = 11.sp) }
                )
            }
        }
    }
}

@Composable
private fun DateStepperRow(label: String, display: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x22000000))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 12.5.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0x28FFFFFF))
                    .clickable(onClick = onMinus),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(display, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0x33D4AF37))
                    .clickable(onClick = onPlus),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(18.dp))
            }
        }
    }
}
