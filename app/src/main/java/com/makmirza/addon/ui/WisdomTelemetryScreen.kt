package com.makmirza.addon.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.WisdomState
import com.makmirza.addon.data.WisdomStore
import com.makmirza.addon.engines.TelemetryEngine
import com.makmirza.addon.renderers.TelemetryBitmapRenderer
import com.makmirza.addon.renderers.ThuluthWisdomRenderer
import com.makmirza.addon.widgets.TelemetryWidgetProvider
import com.makmirza.addon.widgets.WisdomWidgetProvider
import kotlinx.coroutines.launch

@Composable
fun WisdomTelemetryTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val wisdomState by WisdomStore.flow(context).collectAsState(initial = WisdomState())
    val active = wisdomState.current()
    val isBookmarked = wisdomState.isBookmarked(active.id)

    var telemetry by remember { mutableStateOf(TelemetryEngine.read(context)) }
    var showAddDialog by remember { mutableStateOf(false) }

    val calligraphyBmp = remember(active.id, settings.isArabic) {
        ThuluthWisdomRenderer.renderCalligraphy(context, active, settings.isArabic)
    }
    val dialsBmp = remember(telemetry, settings.isArabic, settings.glassLevel) {
        TelemetryBitmapRenderer.render(telemetry, settings.isArabic, settings.glassOpacity())
    }

    // 1. Live Device Telemetry Swiss Analog Gauges + Torch Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2E1A2C4E), Color(0x240C1426), Color(0x32060A14))))
            .border(1.2.dp, Color(0x4A38BDF8), RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(19.dp))
                Text(
                    text = if (settings.isArabic) "عدادات أداء الجهاز السويسرية" else "Swiss Device Telemetry Gauges",
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = {
                    telemetry = TelemetryEngine.read(context)
                    TelemetryWidgetProvider.updateAll(context)
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
            }
        }

        Image(
            bitmap = dialsBmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .clip(RoundedCornerShape(16.dp))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (settings.isArabic) {
                        "التخزين المتاح: ${TelemetryEngine.formatGb(telemetry.storageFreeGb)} / ${TelemetryEngine.formatGb(telemetry.storageTotalGb)}"
                    } else {
                        "Storage Free: ${TelemetryEngine.formatGb(telemetry.storageFreeGb)} / ${TelemetryEngine.formatGb(telemetry.storageTotalGb)}"
                    },
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.5.sp
                )
                Text(
                    text = if (settings.isArabic) {
                        "الذاكرة المتاحة: ${TelemetryEngine.formatGb(telemetry.ramAvailGb)} / ${TelemetryEngine.formatGb(telemetry.ramTotalGb)}"
                    } else {
                        "RAM Available: ${TelemetryEngine.formatGb(telemetry.ramAvailGb)} / ${TelemetryEngine.formatGb(telemetry.ramTotalGb)}"
                    },
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp
                )
            }

            Button(
                onClick = {
                    TelemetryEngine.toggleTorch(context)
                    telemetry = TelemetryEngine.read(context)
                    TelemetryWidgetProvider.updateAll(context)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (telemetry.torchOn) Color(0xFFD4AF37) else Color(0xFF1E3A5F),
                    contentColor = if (telemetry.torchOn) Color.Black else Color(0xFF7DD3FC)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    if (telemetry.torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (telemetry.torchOn) (if (settings.isArabic) "إطفاء الكشاف" else "Torch On")
                           else (if (settings.isArabic) "الكشاف" else "Torch"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = {
                    val freed = TelemetryEngine.cleanTempStorageSilently(context)
                    telemetry = TelemetryEngine.read(context)
                    TelemetryWidgetProvider.updateAll(context)
                    val sz = TelemetryEngine.formatFreedSize(freed)
                    Toast.makeText(context, if (settings.isArabic) "تم تنظيف المؤقت ($sz)" else "Temp cleared ($sz)", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0x28FFFFFF), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (settings.isArabic) "تنظيف مؤقت" else "Clean Temp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    telemetry = TelemetryEngine.refreshRamSilently(context)
                    TelemetryWidgetProvider.updateAll(context)
                    val av = TelemetryEngine.formatGb(telemetry.ramAvailGb)
                    Toast.makeText(context, if (settings.isArabic) "المتاح $av" else "RAM free: $av", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0x28FFFFFF), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (settings.isArabic) "تنشيط RAM" else "Refresh RAM", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Button(
            onClick = {
                try {
                    context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                } catch (_: Throwable) {
                    try { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Throwable) { }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (settings.isArabic) "فتح مدير التخزين للنظام (تنظيف شامل)" else "Open System Storage Cleanup Manager",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // 2. Daily Thuluth Ayah & Classical Wisdom Showcase Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.2.dp, Color(0x55D4AF37), RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(19.dp))
                Text(
                    text = if (settings.isArabic) "آية وحكمة بخط الثلث" else "Thuluth Ayah & Wisdom Pod",
                    color = Color(0xFFFFE082),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text(if (settings.isArabic) "إضافة" else "Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Image(
            bitmap = calligraphyBmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x88070B14))
                .padding(vertical = 8.dp)
        )

        if (!settings.isArabic) {
            Text(
                text = active.textEn,
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                scope.launch {
                    WisdomStore.navigate(context, -1)
                    WisdomWidgetProvider.updateAll(context)
                }
            }) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = Color.White)
            }

            Button(
                onClick = {
                    scope.launch {
                        WisdomStore.toggleBookmark(context, active.id)
                        WisdomWidgetProvider.updateAll(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBookmarked) Color(0x38D4AF37) else Color(0x22FFFFFF),
                    contentColor = Color(0xFFFFE699)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (isBookmarked) (if (settings.isArabic) "محفوظة" else "Bookmarked")
                           else (if (settings.isArabic) "حفظ في المفضلة" else "Bookmark"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(onClick = {
                scope.launch {
                    WisdomStore.navigate(context, 1)
                    WisdomWidgetProvider.updateAll(context)
                }
            }) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White)
            }
        }
    }

    // 3. All Verses & Bookmarks Library
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        wisdomState.entries.forEachIndexed { idx, item ->
            val sel = idx == wisdomState.activeIndex
            val bm = wisdomState.isBookmarked(item.id)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (sel) Color(0x2AD4AF37) else Color(0x16FFFFFF))
                    .border(1.dp, if (sel) Color(0xFFD4AF37) else Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                    .clickable {
                        scope.launch {
                            WisdomStore.selectIndex(context, idx)
                            WisdomWidgetProvider.updateAll(context)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(item.textAr, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    Text(
                        text = if (settings.isArabic) item.sourceAr else item.sourceEn,
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                WisdomStore.toggleBookmark(context, item.id)
                                WisdomWidgetProvider.updateAll(context)
                            }
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            if (bm) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = if (bm) Color(0xFFD4AF37) else Color(0xFF64748B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (item.isCustom) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    WisdomStore.deleteCustom(context, item.id)
                                    WisdomWidgetProvider.updateAll(context)
                                }
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var textAr by remember { mutableStateOf("") }
        var source by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (settings.isArabic) "إضافة آية أو حكمة بخط الثلث" else "Add Custom Thuluth Wisdom") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textAr,
                        onValueChange = { textAr = it },
                        label = { Text(if (settings.isArabic) "النص (آية أو بيت شعر أو حكمة)" else "Arabic Verse, Poem, or Wisdom") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
                    )
                    OutlinedTextField(
                        value = source,
                        onValueChange = { source = it },
                        label = { Text(if (settings.isArabic) "المصدر أو القائل" else "Source / Attribution") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddDialog = false
                        scope.launch {
                            WisdomStore.addCustom(context, textAr, source)
                            WisdomWidgetProvider.updateAll(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                ) { Text(if (settings.isArabic) "حفظ" else "Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(if (settings.isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}
