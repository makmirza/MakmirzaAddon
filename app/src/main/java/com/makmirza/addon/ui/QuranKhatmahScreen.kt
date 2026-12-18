package com.makmirza.addon.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.QuranCatalog
import com.makmirza.addon.data.QuranState
import com.makmirza.addon.data.QuranStore
import com.makmirza.addon.data.SurahInfo
import com.makmirza.addon.engines.PrayerCalculator
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import com.makmirza.addon.receivers.QuranReminderReceiver
import com.makmirza.addon.widgets.QuranWidgetProvider
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private fun formatMin12h(totalMin: Int): String {
    val norm = ((totalMin % 1440) + 1440) % 1440
    val h24 = norm / 60
    val m = norm % 60
    val ampm = if (h24 < 12) "AM" else "PM"
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    return String.format(Locale.US, "%d:%02d %s", h12, m, ampm)
}

@Composable
fun QuranKhatmahTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by QuranStore.flow(context).collectAsState(initial = QuranState())
    val k = state.activeKhatmah()
    val surah = k.surah()

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch {
            QuranStore.setRemindersEnabled(context, granted)
            QuranReminderReceiver.scheduleAll(context)
        }
    }

    // 1. Khatmah 1 & 2 Planner Card (With 10 Qira'at / 20 Riwayat Dropdown)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2E1A2D4F), Color(0x240C1426), Color(0x32060A14))))
            .border(1.2.dp, Color(0x55D4AF37), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(20.dp))
                Text(
                    text = if (settings.isArabic) "متابعة ختمة القرآن الكريم" else "Quran Khatmah Planner",
                    color = Color(0xFFFFE082),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${(k.progressFraction() * 100f).roundToInt()}% • ${k.currentPage}/604",
                color = Color(0xFF34D399),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Khatmah 1 / Khatmah 2 Switcher
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2).forEach { slotNum ->
                val sel = state.activeKhatmahSlot == slotNum
                val sObj = state.slot(slotNum)
                FilterChip(
                    selected = sel,
                    onClick = {
                        scope.launch {
                            QuranStore.setActiveSlot(context, slotNum)
                            QuranWidgetProvider.updateAll(context)
                        }
                    },
                    label = {
                        Text(
                            text = if (settings.isArabic) "ختمة $slotNum (ص ${sObj.currentPage})"
                                   else "Khatmah $slotNum (p.${sObj.currentPage})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 10 Qira'at / 20 Riwayat Dropdown (Defaults to Hafs 'an Asim)
        var qiraahOpen by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x28050914))
                    .border(1.dp, Color(0x55D4AF37), RoundedCornerShape(14.dp))
                    .clickable { qiraahOpen = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.isArabic) "القراءة والرواية (القراءات العشر)" else "Qira'ah & Riwayah (10 Qira'at)",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.5.sp
                    )
                    Text(
                        text = k.qiraah().display(settings.isArabic),
                        color = Color(0xFFFFF3D1),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = Color(0xFFD4AF37))
            }
            DropdownMenu(
                expanded = qiraahOpen,
                onDismissRequest = { qiraahOpen = false },
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                QuranCatalog.QIRAAT_LIST.forEach { q ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (settings.isArabic) "${q.riwayahAr}  (${q.qiraahAr})" else q.labelEn,
                                fontWeight = if (q.id == k.qiraahId) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            qiraahOpen = false
                            scope.launch {
                                QuranStore.setKhatmahQiraah(context, k.slotNumber, q.id)
                                QuranWidgetProvider.updateAll(context)
                            }
                        }
                    )
                }
            }
        }

        // Stopping Position: Surah Picker + Ayah Input
        var stopAyahStr by remember(k.slotNumber, k.surahNum, k.ayahNum) { mutableStateOf(k.ayahNum.toString()) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SurahDropdownField(
                label = if (settings.isArabic) "توقفت عند سورة" else "Stopped at Surah",
                selectedSurahNum = k.surahNum,
                isArabic = settings.isArabic,
                onSelect = { newS ->
                    scope.launch {
                        QuranStore.updateKhatmahPosition(context, k.slotNumber, newS.number, 1)
                        QuranWidgetProvider.updateAll(context)
                    }
                },
                modifier = Modifier.weight(1.35f)
            )

            OutlinedTextField(
                value = stopAyahStr,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }
                    stopAyahStr = digits
                    val num = digits.toIntOrNull()
                    if (num != null && num >= 1) {
                        scope.launch {
                            QuranStore.updateKhatmahPosition(context, k.slotNumber, k.surahNum, num)
                            QuranWidgetProvider.updateAll(context)
                        }
                    }
                },
                label = { Text(if (settings.isArabic) "آية (1-${surah.ayahCount})" else "Ayah (1-${surah.ayahCount})", fontSize = 10.5.sp) },
                singleLine = true,
                modifier = Modifier.weight(0.85f),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
            )
        }

        // Khatmah Progress Bar + Smart Division Readout
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x28FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(k.progressFraction().coerceAtLeast(0.02f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF34D399), Color(0xFFD4AF37))))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x28000000))
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (settings.isArabic) {
                    "الموقع: سورة ${surah.nameAr} (آية ${k.ayahNum}) • صفحة ${k.currentPage} • الجزء ${k.juz()}"
                } else {
                    "Position: Surah ${surah.nameEn} (Ayah ${k.ayahNum}) • Page ${k.currentPage} • Juz ${k.juz()}"
                },
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (settings.isArabic) {
                    "التقسيم السهل (${k.targetDays} يوم): ${k.pagesPerDay()} صفحة يومياً  •  ${k.pagesPerReminder()} صفحات لكل تذكير (٤ مرات)"
                } else {
                    "Smart Plan (${k.targetDays}d): ${k.pagesPerDay()} pages/day  •  ${k.pagesPerReminder()} pages per reminder (4x)"
                },
                color = Color(0xFF34D399),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Target Days Selector (7, 15, 30, 60 + Custom)
        var customDaysStr by remember(k.slotNumber, k.targetDays) { mutableStateOf(k.targetDays.toString()) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(7, 15, 30, 60).forEach { d ->
                FilterChip(
                    selected = k.targetDays == d,
                    onClick = {
                        scope.launch {
                            QuranStore.setKhatmahDays(context, k.slotNumber, d)
                            QuranWidgetProvider.updateAll(context)
                        }
                    },
                    label = { Text(if (settings.isArabic) "${d}ي" else "${d}d", fontSize = 11.sp) }
                )
            }
            OutlinedTextField(
                value = customDaysStr,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }
                    customDaysStr = digits
                    val d = digits.toIntOrNull()
                    if (d != null && d in 3..365) {
                        scope.launch {
                            QuranStore.setKhatmahDays(context, k.slotNumber, d)
                            QuranWidgetProvider.updateAll(context)
                        }
                    }
                },
                label = { Text(if (settings.isArabic) "أيام" else "Days", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
            )
        }

        // Quick Progress Buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        QuranStore.advancePages(context, k.slotNumber, 1)
                        QuranWidgetProvider.updateAll(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.45f)
            ) {
                Text(if (settings.isArabic) "+١ صفحة" else "+1 Page", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            val sessP = k.pagesPerReminder().coerceAtLeast(1)
            Button(
                onClick = {
                    scope.launch {
                        QuranStore.advancePages(context, k.slotNumber, sessP)
                        TasbeehFeedback.trigger(context, TasbeehMilestone.STEP_33, vibrate = true, sound = false)
                        QuranWidgetProvider.updateAll(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.55f)
            ) {
                Text(if (settings.isArabic) "✓ أتممت ورد الجلسة (+$sessP ص)" else "✓ Complete Session (+${sessP}p)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // 2. Four Gentle Daily Notification Reminders Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(19.dp))
                Text(
                    text = if (settings.isArabic) "تذكيرات القراءة اللطيفة (٤ يومياً)" else "4 Gentle Daily Reminders",
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Switch(
                checked = state.remindersEnabled,
                onCheckedChange = { enable ->
                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        scope.launch {
                            QuranStore.setRemindersEnabled(context, enable)
                            QuranReminderReceiver.scheduleAll(context)
                        }
                    }
                }
            )
        }

        Button(
            onClick = {
                val p = PrayerCalculator.compute(
                    settings.lat, settings.lon, settings.prayerMethodId,
                    settings.hanafiAsr, settings.offsetsList(), settings.highLatRuleId
                )
                val synced = listOf(
                    (p.fajrMin + 25) % 1440,
                    (p.prayerMinutes.getOrElse(1) { 740 } + 25) % 1440,
                    (p.prayerMinutes.getOrElse(2) { 930 } + 25) % 1440,
                    (p.prayerMinutes.getOrElse(4) { 1190 } + 25) % 1440
                )
                scope.launch {
                    QuranStore.setReminderTimes(context, synced)
                    if (state.remindersEnabled) QuranReminderReceiver.scheduleAll(context)
                    Toast.makeText(
                        context,
                        if (settings.isArabic) "تم ضبط الأوقات بعد الفجر والظهر والعصر والعشاء" else "Synced 25m after Fajr, Dhuhr, Asr & Isha",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (settings.isArabic) "ضبط تلقائي بعد الصلوات (الفجر • الظهر • العصر • العشاء)"
                       else "Auto-Sync After Salah (Fajr • Dhuhr • Asr • Isha)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // 4 Custom Time Adjusters (+/- 15 min)
        val slotLabels = if (settings.isArabic) listOf("التذكير ١", "التذكير ٢", "التذكير ٣", "التذكير ٤")
                         else listOf("Reminder 1", "Reminder 2", "Reminder 3", "Reminder 4")
        state.reminderMinutes.forEachIndexed { idx, mins ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x22000000))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(slotLabels[idx], color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val next = state.reminderMinutes.toMutableList()
                            next[idx] = (next[idx] - 15 + 1440) % 1440
                            scope.launch {
                                QuranStore.setReminderTimes(context, next)
                                if (state.remindersEnabled) QuranReminderReceiver.scheduleAll(context)
                            }
                        },
                        modifier = Modifier.size(30.dp)
                    ) { Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }

                    Text(formatMin12h(mins), color = Color(0xFFFFE082), fontSize = 13.sp, fontWeight = FontWeight.Bold)

                    IconButton(
                        onClick = {
                            val next = state.reminderMinutes.toMutableList()
                            next[idx] = (next[idx] + 15) % 1440
                            scope.launch {
                                QuranStore.setReminderTimes(context, next)
                                if (state.remindersEnabled) QuranReminderReceiver.scheduleAll(context)
                            }
                        },
                        modifier = Modifier.size(30.dp)
                    ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
            }
        }
    }

    // 3. Step-by-Step Hifz Tracker (From Surah:Ayah -> To Surah:Ayah with Auto-Matching To Surah)
    val h = state.hifz
    val fromS = QuranCatalog.surah(h.fromSurah)
    val toS = QuranCatalog.surah(h.toSurah)
    var fromAyahStr by remember(h.fromSurah, h.fromAyah) { mutableStateOf(h.fromAyah.toString()) }
    var toAyahStr by remember(h.toSurah, h.toAyah) { mutableStateOf(h.toAyah.toString()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x26142A3A), Color(0x2409111E))))
            .border(1.2.dp, Color(0x5534D399), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Psychology, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(20.dp))
                Text(
                    text = if (settings.isArabic) "حفظ القرآن الكريم (خطوة بخطوة)" else "Step-by-Step Quran Hifz",
                    color = Color(0xFF34D399),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = String.format(Locale.US, "%.1f / 604p", h.totalPagesMemorized),
                color = Color(0xFFFFE082),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // FROM Surah + Ayah (Changing From Surah automatically updates To Surah to match!)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SurahDropdownField(
                label = if (settings.isArabic) "من سورة" else "From Surah",
                selectedSurahNum = h.fromSurah,
                isArabic = settings.isArabic,
                onSelect = { chosen ->
                    scope.launch {
                        QuranStore.updateHifz(context) { cur ->
                            cur.copy(
                                fromSurah = chosen.number,
                                fromAyah = 1,
                                toSurah = chosen.number, // Auto-match To Surah!
                                toAyah = 5.coerceAtMost(chosen.ayahCount)
                            )
                        }
                        QuranWidgetProvider.updateAll(context)
                    }
                },
                modifier = Modifier.weight(1.35f)
            )
            OutlinedTextField(
                value = fromAyahStr,
                onValueChange = { raw ->
                    val d = raw.filter { it.isDigit() }
                    fromAyahStr = d
                    val n = d.toIntOrNull()
                    if (n != null && n >= 1) {
                        scope.launch {
                            QuranStore.updateHifz(context) { cur ->
                                val safe = n.coerceIn(1, fromS.ayahCount)
                                cur.copy(fromAyah = safe, toAyah = if (cur.toSurah == cur.fromSurah) cur.toAyah.coerceAtLeast(safe) else cur.toAyah)
                            }
                            QuranWidgetProvider.updateAll(context)
                        }
                    }
                },
                label = { Text(if (settings.isArabic) "من آية" else "From Ayah", fontSize = 10.5.sp) },
                singleLine = true,
                modifier = Modifier.weight(0.85f),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
            )
        }

        // TO Surah + Ayah (User can freely change To Surah to any other Surah)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SurahDropdownField(
                label = if (settings.isArabic) "إلى سورة" else "To Surah",
                selectedSurahNum = h.toSurah,
                isArabic = settings.isArabic,
                onSelect = { chosen ->
                    scope.launch {
                        QuranStore.updateHifz(context) { cur ->
                            cur.copy(toSurah = chosen.number, toAyah = cur.toAyah.coerceIn(1, chosen.ayahCount))
                        }
                        QuranWidgetProvider.updateAll(context)
                    }
                },
                modifier = Modifier.weight(1.35f)
            )
            OutlinedTextField(
                value = toAyahStr,
                onValueChange = { raw ->
                    val d = raw.filter { it.isDigit() }
                    toAyahStr = d
                    val n = d.toIntOrNull()
                    if (n != null && n >= 1) {
                        scope.launch {
                            QuranStore.updateHifz(context) { cur -> cur.copy(toAyah = n.coerceIn(1, toS.ayahCount)) }
                            QuranWidgetProvider.updateAll(context)
                        }
                    }
                },
                label = { Text(if (settings.isArabic) "إلى آية" else "To Ayah", fontSize = 10.5.sp) },
                singleLine = true,
                modifier = Modifier.weight(0.85f),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
            )
        }

        // Repetition Counter for Memorization
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x28000000))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "تكرار التلاوة: ${h.repeatCount} / ٢٠" else "Recitation Repetitions: ${h.repeatCount} / 20",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = {
                    scope.launch {
                        QuranStore.updateHifz(context) { cur ->
                            val next = cur.repeatCount + 1
                            cur.copy(repeatCount = next, step1NewDone = if (next >= 20) true else cur.step1NewDone)
                        }
                        TasbeehFeedback.trigger(context, TasbeehMilestone.NONE, vibrate = true, sound = false)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34D399), contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("+1", fontWeight = FontWeight.Bold)
            }
        }

        // 3-Step Hifz Method Checklist
        HifzStepRow(
            checked = h.step1NewDone,
            label = if (settings.isArabic) "١. الحفظ الجديد (قراءة وتكرار الآيات الجديدة)" else "1. New Lesson (Memorize & Repeat)",
            onToggle = { scope.launch { QuranStore.updateHifz(context) { it.copy(step1NewDone = !it.step1NewDone) } } }
        )
        HifzStepRow(
            checked = h.step2LinkDone,
            label = if (settings.isArabic) "٢. الربط (تسميع الجديد موصولاً بما قبله)" else "2. Linking (Recite connected to prior lines)",
            onToggle = { scope.launch { QuranStore.updateHifz(context) { it.copy(step2LinkDone = !it.step2LinkDone) } } }
        )
        HifzStepRow(
            checked = h.step3ReviewDone,
            label = if (settings.isArabic) "٣. المراجعة (تثبيت المحفوظ السابق)" else "3. Spaced Review (Consolidate past Surahs)",
            onToggle = { scope.launch { QuranStore.updateHifz(context) { it.copy(step3ReviewDone = !it.step3ReviewDone) } } }
        )

        Button(
            onClick = {
                scope.launch {
                    QuranStore.completeHifzLesson(context)
                    TasbeehFeedback.trigger(context, TasbeehMilestone.STEP_100, vibrate = true, sound = false)
                    QuranWidgetProvider.updateAll(context)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (settings.isArabic) "إتمام درس الحفظ والانتقال للتالي" else "Complete Hifz Lesson & Advance",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (h.logs.isNotEmpty()) {
            HorizontalDivider(color = Color(0x22FFFFFF))
            Text(
                text = if (settings.isArabic) "سجل الحفظ الأخير" else "Recent Hifz Log",
                color = Color(0xFF94A3B8),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            h.logs.take(5).forEach { log ->
                val ls1 = QuranCatalog.surah(log.fromSurah)
                val ls2 = QuranCatalog.surah(log.toSurah)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (settings.isArabic) "${ls1.nameAr} ${log.fromAyah} ← ${ls2.nameAr} ${log.toAyah}"
                               else "${ls1.nameEn} ${log.fromAyah} → ${ls2.nameEn} ${log.toAyah}",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    Text(log.dateStr, color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun SurahDropdownField(
    label: String,
    selectedSurahNum: Int,
    isArabic: Boolean,
    onSelect: (SurahInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    val cur = QuranCatalog.surah(selectedSurahNum)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x26050914))
                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                .clickable { open = true }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, color = Color(0xFF94A3B8), fontSize = 10.sp)
                Text(
                    text = "${cur.number}. ${if (isArabic) cur.nameAr else cur.nameEn}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(20.dp))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 360.dp)
        ) {
            QuranCatalog.SURAHS.forEach { s ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${s.number}. ${if (isArabic) s.nameAr else "${s.nameEn} (${s.nameAr})"} • ${s.ayahCount}",
                            fontWeight = if (s.number == selectedSurahNum) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.5.sp
                        )
                    },
                    onClick = {
                        open = false
                        onSelect(s)
                    }
                )
            }
        }
    }
}

@Composable
private fun HifzStepRow(checked: Boolean, label: String, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked) Color(0x2410B981) else Color(0x18FFFFFF))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(label, color = if (checked) Color(0xFFA7F3D0) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
