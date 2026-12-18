package com.makmirza.addon.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.MedicationItem
import com.makmirza.addon.data.MedicationState
import com.makmirza.addon.data.MedicationStatus
import com.makmirza.addon.data.MedicationStore
import com.makmirza.addon.receivers.MedicationAlarmReceiver
import com.makmirza.addon.widgets.MedicationWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

class MedicationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MakmirzaDarkTheme {
                val settings by AddonPrefsRepository.flow(this).collectAsState(initial = AddonSettings())
                val dir = if (settings.isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                    MedicationManagerScreen(
                        settings = settings,
                        onClose = { finish() }
                    )
                }
            }
        }
    }
}

private fun parseStartTimeBox(raw: String): Pair<Int, Int>? {
    val cleaned = raw.trim().replace("：", ":")
    val parts = cleaned.split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h to m
}

private fun formatRemainingHm(ms: Long, isArabic: Boolean): String {
    val totalMin = ((ms + 59_999L) / 60_000L).coerceAtLeast(0L)
    val h = totalMin / 60L
    val m = totalMin % 60L
    return if (isArabic) {
        when {
            h > 0 && m > 0 -> "$h س $m د"
            h > 0 -> "$h ساعة"
            else -> "$m دقيقة"
        }
    } else {
        when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicationManagerScreen(
    settings: AddonSettings,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAr = settings.isArabic
    val medState by MedicationStore.flow(context).collectAsState(initial = MedicationState())

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val dueNow = remember(medState, nowMs) { medState.dueNowDoses(nowMs) }
    val nextDose = remember(medState, nowMs) { medState.nextUpcomingDose(nowMs) }
    val todayDoses = remember(medState, nowMs) { medState.todaySchedule(nowMs) }
    val todayEpochDay = remember(nowMs) { LocalDate.now().toEpochDay() }

    // New medication entry fields
    var medName by remember { mutableStateOf("") }
    var medDose by remember { mutableStateOf("") }
    var timesPerDay by remember { mutableIntStateOf(2) }
    var startTimeText by remember { mutableStateOf("08:00") }
    var durationDaysText by remember { mutableStateOf("7") }

    val parsedStart = remember(startTimeText) { parseStartTimeBox(startTimeText) }
    val previewSchedule = remember(timesPerDay, parsedStart) {
        val (h, m) = parsedStart ?: (8 to 0)
        MedicationItem(name = "Preview", dose = "", timesPerDay = timesPerDay, startHour = h, startMinute = m)
            .formattedSlotTimes()
    }

    fun syncWidgetsAndAlarms() {
        MedicationWidgetProvider.updateAll(context)
        MedicationAlarmReceiver.scheduleNext(context)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF060A14), Color(0xFF0E1629), Color(0xFF060A14))))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Medication, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(24.dp))
                    Column {
                        Text(
                            text = if (isAr) "جدول الأدوية والتذكير" else "Medication Schedule & Reminders",
                            color = Color(0xFFFFE082),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (nextDose != null) {
                                val rem = formatRemainingHm(nextDose.triggerAtMs - nowMs, isAr)
                                if (isAr) "الجرعة القادمة بعد $rem (${nextDose.formattedTime()})"
                                else "Next dose in $rem (${nextDose.formattedTime()})"
                            } else {
                                if (isAr) "لا توجد جرعات قادمة حالياً" else "No upcoming doses scheduled"
                            },
                            color = Color(0xFF7DD3FC),
                            fontSize = 11.5.sp
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White)
                }
            }

            // 1. DUE NOW EXPANDED CARD (Shown prominently whenever any doses are due)
            if (dueNow.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x2EF59E0B))
                        .border(1.3.dp, Color(0xFFFBBF24), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                        Text(
                            text = if (isAr) "جرعات مستحقة الآن (${dueNow.size})" else "Due Medications Now (${dueNow.size})",
                            color = Color(0xFFFEF3C7),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    dueNow.forEach { dose ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x38000000))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(dose.medication.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                val sub = buildString {
                                    if (dose.medication.dose.isNotBlank()) append("${dose.medication.dose} • ")
                                    append(dose.formattedTime())
                                }
                                Text(sub, color = Color(0xFFFDE68A), fontSize = 11.5.sp)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        MedicationStore.toggleDoseTaken(context, dose.slotKey)
                                        syncWidgetsAndAlarms()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.Black),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "تم أخذها" else "Taken", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. TODAY'S TIMELINE (All doses for today with quick check-off)
            if (todayDoses.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x1CFFFFFF))
                        .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isAr) "جرعات اليوم (${todayDoses.count { it.taken }}/${todayDoses.size})"
                        else "Today's Doses (${todayDoses.count { it.taken }}/${todayDoses.size})",
                        color = Color(0xFF7DD3FC),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    todayDoses.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (d.taken) Color(0x2210B981) else Color(0x18FFFFFF))
                                .clickable {
                                    scope.launch {
                                        MedicationStore.toggleDoseTaken(context, d.slotKey)
                                        syncWidgetsAndAlarms()
                                    }
                                }
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = d.formattedTime(),
                                    color = if (d.taken) Color(0xFF34D399) else Color(0xFFFFE082),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Column {
                                    Text(
                                        text = d.medication.name,
                                        color = if (d.taken) Color(0xFF94A3B8) else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (d.medication.dose.isNotBlank()) {
                                        Text(d.medication.dose, color = Color(0xFF94A3B8), fontSize = 11.sp)
                                    }
                                }
                            }
                            Text(
                                text = if (d.taken) (if (isAr) "✓ أُخذت" else "✓ Taken") else (if (isAr) "تسجيل" else "Mark"),
                                color = if (d.taken) Color(0xFF34D399) else Color(0xFF7DD3FC),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. ADD NEW MEDICATION CARD (Unlimited entries, auto-divides day from preset start time + duration in days)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0x1CFFFFFF))
                    .border(1.dp, Color(0x44D4AF37), RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isAr) "إضافة دواء جديد" else "Add New Medication",
                    color = Color(0xFFFFE082),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = medName,
                        onValueChange = { medName = it },
                        label = { Text(if (isAr) "اسم الدواء" else "Medication Name") },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1.25f)
                    )
                    OutlinedTextField(
                        value = medDose,
                        onValueChange = { medDose = it },
                        label = { Text(if (isAr) "الجرعة (مثل 500mg)" else "Dose (e.g. 500mg)") },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White),
                        modifier = Modifier.weight(0.95f)
                    )
                }

                // Times per day chips (1..6)
                Text(
                    text = if (isAr) "عدد المرات يومياً (يُقسّم اليوم تلقائياً):" else "Times Per Day (auto-divided across 24h):",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3, 4, 6).forEach { cnt ->
                        MedChip(
                            label = if (isAr) "${cnt}x يومياً" else "${cnt}x / day",
                            selected = timesPerDay == cnt,
                            accent = Color(0xFFD4AF37)
                        ) { timesPerDay = cnt }
                    }
                }

                // Start Time Box (HH:mm) + Duration by Days
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                        label = { Text(if (isAr) "وقت البدء (HH:mm)" else "Start Time (HH:mm)") },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationDaysText,
                        onValueChange = { durationDaysText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text(if (isAr) "المدة بالأيام (0=مستمر)" else "Days (0=Ongoing)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Quick Duration Day Chips
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "5" to (if (isAr) "٥ أيام" else "5d"),
                        "7" to (if (isAr) "٧ أيام" else "7d"),
                        "10" to (if (isAr) "١٠ أيام" else "10d"),
                        "14" to (if (isAr) "١٤ يوم" else "14d"),
                        "30" to (if (isAr) "٣٠ يوم" else "30d"),
                        "0" to (if (isAr) "مستمر ∞" else "Ongoing ∞")
                    ).forEach { (valStr, lbl) ->
                        MedChip(
                            label = lbl,
                            selected = durationDaysText == valStr,
                            accent = Color(0xFF38BDF8)
                        ) { durationDaysText = valStr }
                    }
                }

                // Live Preview of Divided Daily Times
                Text(
                    text = if (parsedStart != null) {
                        if (isAr) "الأوقات المحسوبة يومياً: $previewSchedule" else "Calculated Daily Times: $previewSchedule"
                    } else {
                        if (isAr) "أدخل وقت البدء بصيغة 24 ساعة مثل 08:00 أو 21:30" else "Enter 24h start time like 08:00 or 21:30"
                    },
                    color = if (parsedStart != null) Color(0xFF34D399) else Color(0xFFFBBF24),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Button(
                    onClick = {
                        val nameClean = medName.trim()
                        val st = parseStartTimeBox(startTimeText)
                        if (nameClean.isBlank()) {
                            Toast.makeText(context, if (isAr) "أدخل اسم الدواء أولاً" else "Enter medication name first", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (st == null) {
                            Toast.makeText(context, if (isAr) "صيغة الوقت غير صحيحة (مثال: 08:00)" else "Use HH:mm format (e.g. 08:00)", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val days = durationDaysText.toIntOrNull() ?: 0
                        scope.launch {
                            MedicationStore.addMedication(
                                context = context,
                                name = nameClean,
                                dose = medDose,
                                timesPerDay = timesPerDay,
                                startHour = st.first,
                                startMinute = st.second,
                                durationDays = days
                            )
                            medName = ""
                            medDose = ""
                            syncWidgetsAndAlarms()
                            Toast.makeText(
                                context,
                                if (isAr) "✓ تمت إضافة الدواء وجدولة التذكير" else "✓ Medication added & reminder scheduled",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (isAr) "إضافة الدواء وجدولة التذكير" else "Add Medication & Schedule Reminder", fontWeight = FontWeight.Bold)
                }
            }

            // 4. ALL MEDICATIONS LIST (Active, Completed with Renew, Stopped with Resume/Delete)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0x18FFFFFF))
                    .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isAr) "قائمة الأدوية (${medState.items.size})" else "My Medications (${medState.items.size})",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )

                if (medState.items.isEmpty()) {
                    Text(
                        text = if (isAr) "لم تُضف أي أدوية بعد. أضف دواءك أعلاه لتفعيل العد التنازلي والتذكير التلقائي."
                        else "No medications added yet. Add one above to activate countdowns and dose reminders.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                } else {
                    medState.items.forEachIndexed { index, med ->
                        val status = med.status(todayEpochDay)
                        val statusBadge = when (status) {
                            MedicationStatus.ACTIVE -> if (med.durationDays > 0) {
                                if (isAr) "نشط • اليوم ${med.currentDayNumber(todayEpochDay)} من ${med.durationDays}"
                                else "Active • Day ${med.currentDayNumber(todayEpochDay)}/${med.durationDays}"
                            } else {
                                if (isAr) "نشط • مستمر" else "Active • Ongoing"
                            }
                            MedicationStatus.COMPLETED ->
                                if (isAr) "انتهت المدة (${med.durationDays} يوم)" else "Finished (${med.durationDays}d)"
                            MedicationStatus.STOPPED ->
                                if (isAr) "متوقف" else "Stopped"
                        }
                        val statusColor = when (status) {
                            MedicationStatus.ACTIVE -> Color(0xFF34D399)
                            MedicationStatus.COMPLETED -> Color(0xFFFBBF24)
                            MedicationStatus.STOPPED -> Color(0xFFF87171)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x22000000))
                                .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = med.name + if (med.dose.isNotBlank()) " — ${med.dose}" else "",
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = med.formattedSlotTimes(),
                                        color = Color(0xFF7DD3FC),
                                        fontSize = 11.5.sp
                                    )
                                }
                                Text(statusBadge, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (status == MedicationStatus.ACTIVE) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                MedicationStore.setStopped(context, med.id, true)
                                                syncWidgetsAndAlarms()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x38EF4444), contentColor = Color(0xFFFCA5A5)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isAr) "إيقاف الدواء" else "Stop", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                MedicationStore.renewMedication(context, med.id)
                                                syncWidgetsAndAlarms()
                                                Toast.makeText(
                                                    context,
                                                    if (isAr) "✓ تم تجديد الدواء لنفس المدة" else "✓ Renewed for the same period",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.Black),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            if (status == MedicationStatus.COMPLETED) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        val renewLbl = when {
                                            med.durationDays > 0 -> if (isAr) "تجديد (${med.durationDays} يوم)" else "Renew (${med.durationDays}d)"
                                            else -> if (isAr) "إعادة التفعيل" else "Resume"
                                        }
                                        Text(renewLbl, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            MedicationStore.deleteMedication(context, med.id)
                                            syncWidgetsAndAlarms()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(19.dp))
                                }
                            }
                        }

                        if (index < medState.items.lastIndex) {
                            Spacer(Modifier.height(2.dp))
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0x18FFFFFF))
            Text(
                text = if (isAr) "الخصوصية: لا تظهر أسماء الأدوية على ويدجت الشاشة الرئيسية — يظهر الوقت المتبقي للجرعة القادمة فقط."
                else "Privacy: Medication names stay hidden on the home-screen widget — only the countdown to your next dose is shown.",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MedChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.28f) else Color(0x18FFFFFF))
            .border(1.dp, if (selected) accent else Color(0x2EFFFFFF), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFCBD5E1),
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
