package com.makmirza.addon.ui

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.TasbeehState
import com.makmirza.addon.data.TasbeehStore
import com.makmirza.addon.data.ZikrItem
import com.makmirza.addon.widgets.TasbeehWidgetProvider
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TasbeehHubTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by TasbeehStore.flow(context).collectAsState(initial = TasbeehState())
    val active = state.activeItem()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingTargetItem by remember { mutableStateOf<ZikrItem?>(null) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }

    // 1. Hero OLED Launcher & Feedback Settings Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2E1A2D4F), Color(0x240C1426), Color(0x32060A14))))
            .border(1.2.dp, Color(0x55D4AF37), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (settings.isArabic) "الذكر النشط حالياً" else "Active Zikr",
            color = Color(0xFFD4AF37),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = active.textAr,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 23.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${active.sessionCount} / ${active.target}",
                color = Color(0xFFFFE082),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = {
                    context.startActivity(Intent(context, TasbeehBlackActivity::class.java))
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (settings.isArabic) "فتح الشاشة السوداء للعدّ" else "Open OLED Ring",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Compact Haptics / Sound / Volume Keys Toggles
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (settings.isArabic) "الاهتزاز (٣٣، ٦٦، ٩٩، ١٠٠، ١٠٠٠)" else "Milestone Vibration (33/66/99/100/1000)", color = Color.White, fontSize = 12.sp)
            Switch(
                checked = state.vibrateEnabled,
                onCheckedChange = { scope.launch { TasbeehStore.setVibrate(context, it) } }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (settings.isArabic) "نغمة صوتية لطيفة عند الإنجاز" else "Milestone Chime Sound", color = Color.White, fontSize = 12.sp)
            Switch(
                checked = state.soundEnabled,
                onCheckedChange = { scope.launch { TasbeehStore.setSound(context, it) } }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (settings.isArabic) "أزرار الصوت (خفض: +١ • رفع: تصفير)" else "Volume Keys (Down: +1 • Up: Reset)", color = Color.White, fontSize = 12.sp)
            Switch(
                checked = state.volumeKeysEnabled,
                onCheckedChange = { scope.launch { TasbeehStore.setVolumeKeys(context, it) } }
            )
        }
    }

    // 2. Zikr Library (8 Built-in + Up to 4 Custom)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (settings.isArabic) "الأذكار (${state.customCount()}/4 مخصص)" else "Zikr List (${state.customCount()}/4 Custom)",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Button(
            onClick = {
                if (state.customCount() >= 4) {
                    Toast.makeText(
                        context,
                        if (settings.isArabic) "الحد الأقصى ٤ أذكار مخصصة" else "Maximum 4 custom Zikr reached",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    showAddDialog = true
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (settings.isArabic) "ذكر مخصص" else "Custom Zikr", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.items.forEach { item ->
            val isSelected = item.id == active.id
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) Color(0x2ED4AF37) else Color(0x18FFFFFF))
                    .border(1.dp, if (isSelected) Color(0xFFD4AF37) else Color(0x28FFFFFF), RoundedCornerShape(18.dp))
                    .clickable {
                        scope.launch {
                            TasbeehStore.selectActive(context, item.id)
                            TasbeehWidgetProvider.updateAll(context)
                        }
                    }
                    .padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = item.textAr,
                        color = if (isSelected) Color(0xFFFFF3D1) else Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { editingTargetItem = item }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(17.dp))
                        }
                        if (item.isCustom) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        TasbeehStore.deleteCustomZikr(context, item.id)
                                        TasbeehWidgetProvider.updateAll(context)
                                    }
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
                Text(
                    text = if (settings.isArabic) item.virtueAr else item.virtueEn,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (settings.isArabic) "الجلسة: ${item.sessionCount} / ${item.target}" else "Session: ${item.sessionCount} / ${item.target}",
                        color = Color(0xFFFFE082),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (settings.isArabic) "الإجمالي: ${item.lifetimeCount}" else "Total: ${item.lifetimeCount}",
                        color = Color(0xFF34D399),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    // 3. Bottom Section: Monthly Statistics by Zikr + Authentic Motivation
    val monthKey = selectedMonth.toString()
    val monthTotal = state.totalForMonth(monthKey)
    val monthLabel = selectedMonth.format(
        DateTimeFormatter.ofPattern("MMMM yyyy", if (settings.isArabic) Locale.forLanguageTag("ar-SA") else Locale.US)
    )
    val maxInMonth = state.items.maxOfOrNull { state.countForZikrInMonth(monthKey, it.id) }?.coerceAtLeast(1L) ?: 1L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0x2614263D), Color(0x220A101E))))
            .border(1.dp, Color(0x4434D399), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "إحصائيات الذكر الشهرية" else "Monthly Zikr Statistics",
                color = Color(0xFF34D399),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectedMonth = selectedMonth.minusMonths(1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = Color.White)
                }
                Text(monthLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = { if (selectedMonth.isBefore(YearMonth.now())) selectedMonth = selectedMonth.plusMonths(1) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White)
                }
            }
        }

        // Monthly Summary Banner & Motivation
        val motivation = when {
            monthTotal >= 10000L -> if (settings.isArabic) "🏆 ما شاء الله! تجاوزت ١٠,٠٠٠ تسبيحة هذا الشهر — ﴿وَالذَّاكِرِينَ اللَّهَ كَثِيرًا﴾"
                                    else "🏆 MashaAllah! Over 10,000 remembrances this month!"
            monthTotal >= 3000L -> if (settings.isArabic) "🌟 إنجاز رائع! أكثر من ٣,٠٠٠ تسبيحة — داوم فالأحبّ إلى الله أدومها"
                                   else "🌟 Inspiring consistency! Over 3,000 remembrances this month."
            monthTotal >= 1000L -> if (settings.isArabic) "✨ تجاوزت ١,٠٠٠ تسبيحة هذا الشهر — طوبى لسانٍ رطبٍ بذكر الله"
                                   else "✨ Over 1,000 remembrances achieved this month — keep your tongue moist with Dhikr."
            else -> if (settings.isArabic) "﴿أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ﴾ — ابدأ وردك اليومي الآن"
                    else "\"Verily, in the remembrance of Allah do hearts find rest.\" — Start your daily Wird."
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x28000000))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (settings.isArabic) "إجمالي الشهر: $monthTotal تسبيحة" else "Month Total: $monthTotal Tasbeeh",
                color = Color(0xFFFFE082),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(motivation, color = Color(0xFFCBD5E1), fontSize = 11.5.sp, lineHeight = 16.sp)
        }

        // Per-Zikr Monthly Breakdown Bars
        state.items.forEach { item ->
            val cnt = state.countForZikrInMonth(monthKey, item.id)
            val frac = (cnt.toFloat() / maxInMonth.toFloat()).coerceIn(if (cnt > 0) 0.05f else 0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(item.shortTitleAr, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("$cnt", color = if (cnt > 0) Color(0xFF34D399) else Color(0xFF64748B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0x24FFFFFF))
                ) {
                    if (frac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFF34D399), Color(0xFFD4AF37))))
                        )
                    }
                }
            }
        }
    }

    // Add Custom Zikr Dialog
    if (showAddDialog) {
        var text by remember { mutableStateOf("") }
        var targetStr by remember { mutableStateOf("100") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (settings.isArabic) "إضافة ذكر مخصص" else "Add Custom Zikr") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(if (settings.isArabic) "نص الذكر" else "Zikr Phrase") },
                        modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
                    )
                    OutlinedTextField(
                        value = targetStr,
                        onValueChange = { targetStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (settings.isArabic) "العدد المستهدف (الافتراضي ١٠٠)" else "Target Count (Default 100)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val t = targetStr.toIntOrNull() ?: 100
                        showAddDialog = false
                        scope.launch {
                            TasbeehStore.addCustomZikr(context, text, t)
                            TasbeehWidgetProvider.updateAll(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                ) { Text(if (settings.isArabic) "حفظ" else "Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(if (settings.isArabic) "إلغاء" else "Cancel") } }
        )
    }

    // Edit Target Dialog
    editingTargetItem?.let { item ->
        var targetStr by remember(item.id) { mutableStateOf(item.target.toString()) }
        AlertDialog(
            onDismissRequest = { editingTargetItem = null },
            title = { Text(if (settings.isArabic) "تعديل العدد المستهدف" else "Edit Target Count") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(item.shortTitleAr, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(33, 99, 100, 1000).forEach { preset ->
                            FilterChip(
                                selected = targetStr == preset.toString(),
                                onClick = { targetStr = preset.toString() },
                                label = { Text("$preset", fontSize = 11.5.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = targetStr,
                        onValueChange = { targetStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (settings.isArabic) "عدد مخصص" else "Custom Target") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val t = (targetStr.toIntOrNull() ?: 100).coerceAtLeast(1)
                        editingTargetItem = null
                        scope.launch {
                            TasbeehStore.updateTarget(context, item.id, t)
                            TasbeehWidgetProvider.updateAll(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                ) { Text(if (settings.isArabic) "تطبيق" else "Apply", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingTargetItem = null }) { Text(if (settings.isArabic) "إلغاء" else "Cancel") } }
        )
    }
}
