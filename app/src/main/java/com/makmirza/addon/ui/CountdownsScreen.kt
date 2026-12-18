package com.makmirza.addon.ui

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.engines.HolidayEngine
import com.makmirza.addon.engines.MoeCalendarSyncEngine
import com.makmirza.addon.engines.ScheduledHolidayItem
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@Composable
fun CountdownsFullTab(settings: AddonSettings, initialSection: Int = 0) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSection by remember { mutableIntStateOf(if (initialSection == 1) 2 else 0) }
    LaunchedEffect(initialSection) {
        if (initialSection == 1) activeSection = 2 else if (initialSection == 0) activeSection = 0
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var syncingMoe by remember { mutableStateOf(false) }

    val pod0 = remember(settings) { HolidayEngine.resolvePod(0, settings) }
    val pod1 = remember(settings) { HolidayEngine.resolvePod(1, settings) }

    // 1. Live Active Pods Banner
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniPodPreview(
            title = pod0.title,
            badge = pod0.badge,
            days = pod0.daysRemaining,
            accent = Color(0xFF38BDF8),
            isArabic = settings.isArabic,
            onClick = { activeSection = 0 },
            modifier = Modifier.weight(1f)
        )
        MiniPodPreview(
            title = pod1.title,
            badge = pod1.badge,
            days = pod1.daysRemaining,
            accent = Color(0xFFD4AF37),
            isArabic = settings.isArabic,
            onClick = { activeSection = 2 },
            modifier = Modifier.weight(1f)
        )
    }

    // 2. Category Tabs + Add New Entry Button
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val secLabels = if (settings.isArabic) {
            listOf("المدارس", "الحكومية", "الإسلامية", "مخصصة")
        } else {
            listOf("School", "Saudi Gov", "Islamic", "Custom")
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            secLabels.forEachIndexed { idx, lbl ->
                FilterChip(
                    selected = activeSection == idx,
                    onClick = { activeSection = idx },
                    label = { Text(lbl, fontSize = 11.5.sp) }
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Button(
            onClick = { showAddDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text(if (settings.isArabic) "جديد" else "Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    // 3. Regional, Gov Toggle & Live MOE Update Button
    if (activeSection == 0 || activeSection == 1) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0x1AFFFFFF))
                .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (settings.isArabic) "التقويم الدراسي السعودي" else "Saudi MOE Academic Calendar",
                    color = Color(0xFF7DD3FC),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                if (settings.cachedSchoolEventsJson.isNotBlank()) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                AddonPrefsRepository.clearSyncedSchoolCalendar(context)
                                WidgetRefreshWorker.refreshAllWidgets(context)
                                Toast.makeText(
                                    context,
                                    if (settings.isArabic) "تمت العودة للتقويم المدمج" else "Restored built-in 1448H calendar",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.moeWesternRegion,
                    onClick = {
                        scope.launch {
                            AddonPrefsRepository.setMoeWestern(context, true)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    },
                    label = {
                        Text(
                            if (settings.isArabic) "الغربية (مكة، جدة، الطائف، المدينة)" else "Gharbiah (Makkah, Jeddah, Taif)",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !settings.moeWesternRegion,
                    onClick = {
                        scope.launch {
                            AddonPrefsRepository.setMoeWestern(context, false)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    },
                    label = {
                        Text(
                            if (settings.isArabic) "بقية مناطق المملكة" else "Whole Saudi (Rest of KSA)",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (settings.isArabic) "دمج الإجازات الحكومية مع ويدجت المدارس" else "Include Saudi Gov Holidays in School Pod",
                    color = Color.White,
                    fontSize = 12.sp
                )
                Switch(
                    checked = settings.includeGovHolidays,
                    onCheckedChange = {
                        scope.launch {
                            AddonPrefsRepository.setIncludeGovHolidays(context, it)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    }
                )
            }

            // Live 3-Tier Update from MOE Button
            Button(
                onClick = {
                    if (syncingMoe) return@Button
                    scope.launch {
                        syncingMoe = true
                        val res = MoeCalendarSyncEngine.sync(context, settings.moeCalendarUrl)
                        syncingMoe = false
                        val msg = if (res.success) {
                            if (settings.isArabic) "✓ تم تحديث ${res.count} إجازة من ${res.sourceLabelAr}"
                            else "✓ Synced ${res.count} dates from ${res.sourceLabelEn}"
                        } else {
                            if (settings.isArabic) res.sourceLabelAr else res.sourceLabelEn
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (syncingMoe) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF7DD3FC))
                    Spacer(Modifier.width(8.dp))
                    Text(if (settings.isArabic) "جاري الاتصال بوزارة التعليم..." else "Syncing with MOE...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (settings.isArabic) "تحديث التقويم الدراسي من وزارة التعليم (MOE)" else "Update School Calendar from MOE",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            val syncBadge = if (settings.schoolCalendarLastSyncMs > 0L && settings.schoolCalendarSource.isNotBlank()) {
                val df = SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(settings.schoolCalendarLastSyncMs))
                if (settings.isArabic) "المصدر النشط: ${settings.schoolCalendarSource} ($df)"
                else "Active source: ${settings.schoolCalendarSource} ($df)"
            } else {
                if (settings.isArabic) "المصدر النشط: التقويم المدمج ١٤٤٨-١٤٤٩هـ (يعمل بدون إنترنت)"
                else "Active source: Built-in 1448H-1449H (Offline Ready)"
            }
            Text(syncBadge, color = Color(0xFF94A3B8), fontSize = 10.5.sp)
        }
    } else if (activeSection == 2) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x1AFFFFFF))
                .border(1.dp, Color(0x33D4AF37), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "تعديل رؤية الهلال (${settings.hijriDayOffset} يوم)" else "Hijri Moon Offset (${settings.hijriDayOffset}d)",
                color = Color.White,
                fontSize = 12.5.sp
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

    // 4. Upcoming Events List with Remaining Days
    val listItems = remember(settings, activeSection) {
        when (activeSection) {
            0 -> HolidayEngine.getUpcomingSchoolEvents(settings)
            1 -> HolidayEngine.getUpcomingGovEvents(settings)
            2 -> HolidayEngine.getUpcomingIslamicEvents(settings)
            else -> HolidayEngine.getUpcomingCustomEvents(settings)
        }
    }

    val accentColor = when (activeSection) {
        0 -> Color(0xFF38BDF8)
        1 -> Color(0xFF34D399)
        2 -> Color(0xFFD4AF37)
        else -> Color(0xFFF472B6)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (listItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0x18FFFFFF))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (settings.isArabic) "لا توجد مناسبات مخصصة بعد — اضغط (+ جديد) لإضافة عد تنازلي"
                           else "No custom countdowns yet — tap (+ Add) to create one",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.5.sp
                )
            }
        } else {
            listItems.forEach { item ->
                UpcomingEventRow(
                    item = item,
                    accent = accentColor,
                    isArabic = settings.isArabic,
                    isCustom = activeSection == 3,
                    onPinPod0 = {
                        scope.launch {
                            AddonPrefsRepository.pinCustomEvent(context, item.id, if (item.pinnedPod == 0) -1 else 0)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    },
                    onPinPod1 = {
                        scope.launch {
                            AddonPrefsRepository.pinCustomEvent(context, item.id, if (item.pinnedPod == 1) -1 else 1)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    },
                    onDelete = {
                        scope.launch {
                            AddonPrefsRepository.removeCustomEvent(context, item.id)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    }
                )
            }
        }
    }

    if (showAddDialog) {
        AddCustomEventDialog(
            isArabic = settings.isArabic,
            onDismiss = { showAddDialog = false },
            onSave = { title, dateIso, targetPod ->
                showAddDialog = false
                activeSection = 3
                scope.launch {
                    AddonPrefsRepository.addCustomEvent(context, title, dateIso, targetPod)
                    WidgetRefreshWorker.refreshAllWidgets(context)
                }
            }
        )
    }
}

@Composable
private fun MiniPodPreview(
    title: String,
    badge: String,
    days: Long,
    accent: Color,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0x281B2C4E), Color(0x220B1120))))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(badge, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            text = if (isArabic) "$days يوم متبقي" else "$days days left",
            color = Color(0xFFFFE082),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun UpcomingEventRow(
    item: ScheduledHolidayItem,
    accent: Color,
    isArabic: Boolean,
    isCustom: Boolean,
    onPinPod0: () -> Unit,
    onPinPod1: () -> Unit,
    onDelete: () -> Unit
) {
    val wks = item.daysRemaining / 7
    val rem = item.daysRemaining % 7
    val breakdown = if (wks > 0) {
        if (isArabic) "${wks} أسبوع • ${rem} يوم" else "${wks}w ${rem}d"
    } else {
        if (isArabic) "أقل من أسبوع" else "This week"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, if (item.isOngoing) Color(0xFF34D399) else Color(0x28FFFFFF), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "${item.formattedDate}  •  ${item.formattedHijri}",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${item.daysRemaining}",
                    color = if (item.isOngoing) Color(0xFF34D399) else accent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(breakdown, color = Color(0xFFCBD5E1), fontSize = 10.sp)
            }
        }

        if (isCustom) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = item.pinnedPod == 0,
                        onClick = onPinPod0,
                        leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        label = { Text(if (isArabic) "ويدجت ١" else "Pin Pod 1", fontSize = 10.5.sp) }
                    )
                    FilterChip(
                        selected = item.pinnedPod == 1,
                        onClick = onPinPod1,
                        leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        label = { Text(if (isArabic) "ويدجت ٢" else "Pin Pod 2", fontSize = 10.5.sp) }
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun AddCustomEventDialog(
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, dateIso: String, targetPod: Int) -> Unit
) {
    val defaultDate = remember { LocalDate.now().plusDays(14) }
    var title by remember { mutableStateOf("") }
    var year by remember { mutableIntStateOf(defaultDate.year) }
    var month by remember { mutableIntStateOf(defaultDate.monthValue) }
    var day by remember { mutableIntStateOf(defaultDate.dayOfMonth) }
    var targetPod by remember { mutableIntStateOf(0) }

    val maxDay = LocalDate.of(year, month, 1).lengthOfMonth()
    val safeDay = day.coerceIn(1, maxDay)
    val dateIso = String.format(Locale.US, "%04d-%02d-%02d", year, month, safeDay)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isArabic) "إضافة عد تنازلي جديد" else "Add New Countdown Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isArabic) "اسم الحدث أو المناسبة" else "Event Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
                )

                DialogStepper(if (isArabic) "السنة" else "Year", "$year",
                    onMinus = { year = (year - 1).coerceAtLeast(2026) },
                    onPlus = { year = (year + 1).coerceAtMost(2035) })
                DialogStepper(if (isArabic) "الشهر" else "Month", "$month",
                    onMinus = { month = if (month <= 1) 12 else month - 1 },
                    onPlus = { month = if (month >= 12) 1 else month + 1 })
                DialogStepper(if (isArabic) "اليوم" else "Day", "$safeDay",
                    onMinus = { day = if (safeDay <= 1) maxDay else safeDay - 1 },
                    onPlus = { day = if (safeDay >= maxDay) 1 else safeDay + 1 })

                Text(
                    text = if (isArabic) "عرض في الويدجت:" else "Show on Home Widget:",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = targetPod == 0,
                        onClick = { targetPod = 0 },
                        label = { Text(if (isArabic) "ويدجت ١" else "Pod 1", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = targetPod == 1,
                        onClick = { targetPod = 1 },
                        label = { Text(if (isArabic) "ويدجت ٢" else "Pod 2", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = targetPod == -1,
                        onClick = { targetPod = -1 },
                        label = { Text(if (isArabic) "القائمة فقط" else "List Only", fontSize = 11.sp) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) onSave(title.trim(), dateIso, targetPod)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
            ) {
                Text(if (isArabic) "حفظ" else "Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إلغاء" else "Cancel")
            }
        }
    )
}

@Composable
private fun DialogStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0x28FFFFFF)).clickable(onClick = onMinus),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp)) }
            Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0x33D4AF37)).clickable(onClick = onPlus),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(16.dp)) }
        }
    }
}
