package com.makmirza.addon.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.FilterChip
import androidx.compose.ui.platform.LocalConfiguration
import com.makmirza.addon.engines.WeatherSnapshot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.engines.HijriDateEngine
import com.makmirza.addon.registry.AddonRegistry
import com.makmirza.addon.renderers.ThuluthFontLoader
import com.makmirza.addon.renderers.WatchDialStyle
import com.makmirza.addon.renderers.WatchBezelStyle
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private val selectedTabState = mutableIntStateOf(0)
    private val podSectionState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        selectedTabState.intValue = (intent?.getIntExtra("tab", 0) ?: 0).coerceIn(0, 11)
        podSectionState.intValue = (intent?.getIntExtra("podSection", 0) ?: 0).coerceIn(0, 1)
        setContent {
            MakmirzaDarkTheme {
            MakmirzaAddonRoot(
                selectedTab = selectedTabState.intValue,
                podSection = podSectionState.intValue,
                onSelectTab = { selectedTabState.intValue = it }
            )
        
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("tab")) {
            selectedTabState.intValue = intent.getIntExtra("tab", 0).coerceIn(0, 11)
        }
        if (intent.hasExtra("podSection")) {
            podSectionState.intValue = intent.getIntExtra("podSection", 0).coerceIn(0, 1)
        }
    }
}

@Composable
fun MakmirzaAddonRoot(selectedTab: Int, podSection: Int, onSelectTab: (Int) -> Unit) {
    val context = LocalContext.current
    val settings by AddonPrefsRepository.flow(context).collectAsState(initial = AddonSettings())
    val liveWx = remember(settings) { WeatherSnapshot.fromSettings(settings) }
    val isExpanded = LocalConfiguration.current.screenWidthDp >= 600

    // 0 = Live, 1 = Rain, 2 = Snow, 3 = Storm, 4 = Clouds (for instant weather animation preview)
    var weatherPreviewMode by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        WidgetRefreshWorker.triggerImmediate(context)
    }

    val (animWmo, animIsDay) = when (weatherPreviewMode) {
        1 -> 63 to true
        2 -> 73 to true
        3 -> 95 to false
        4 -> 3 to true
        else -> liveWx.wmoCode to liveWx.isDay
    }

    val tabs = if (settings.isArabic) {
        listOf("الساعة والإضافات", "الطقس والفلك", "الصلاة والقبلة", "الإجازات", "محوّل التاريخ", "التسبيح والذكر", "الأذكار والليل", "الصيام والصحة", "القرآن والحفظ", "الحكمة والأجهزة", "الإحصائيات والنسخ", "الإعدادات وحول")
    } else {
        listOf("Watch & Hub", "Weather & Sky", "Prayer & Qiblah", "Countdowns", "Date Converter", "Tasbeeh & Zikr", "Athkar & Night", "Fasting & Health", "Quran & Hifz", "Wisdom & Gauges", "Stats & Backup", "Settings & About")
    }
    val icons = listOf(
        Icons.Rounded.WatchLater,
        Icons.Rounded.Cloud,
        Icons.Rounded.Explore,
        Icons.Rounded.CalendarMonth,
        Icons.Rounded.SwapHoriz,
        Icons.Rounded.TouchApp,
        Icons.Rounded.NightsStay,
        Icons.Rounded.Timer,
        Icons.Rounded.MenuBook,
        Icons.Rounded.AutoAwesome,
        Icons.Rounded.BarChart,
        Icons.Rounded.Settings
    )

    val bgBrush = when (classifyWeatherAnim(animWmo, animIsDay)) {
        WeatherAnimKind.STORM -> Brush.verticalGradient(listOf(Color(0xFF0B1120), Color(0xFF070B14), Color(0xFF04060B)))
        WeatherAnimKind.RAIN -> Brush.verticalGradient(listOf(Color(0xFF0F1D33), Color(0xFF08101E), Color(0xFF050810)))
        WeatherAnimKind.SNOW -> Brush.verticalGradient(listOf(Color(0xFF17253B), Color(0xFF0D1627), Color(0xFF070B14)))
        WeatherAnimKind.CLEAR_DAY -> Brush.verticalGradient(listOf(Color(0xFF13233E), Color(0xFF0B1426), Color(0xFF060A13)))
        else -> Brush.verticalGradient(listOf(Color(0xFF0E1424), Color(0xFF080C16), Color(0xFF05070D)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        // Prominent 60fps Live Weather Particle Layer behind the frosted-glass cockpit
        WeatherAnimationBackdrop(
            wmoCode = animWmo,
            isDay = animIsDay,
            modifier = Modifier.fillMaxSize()
        )
        // Subtle scrim on non-weather tabs so text readability stays crisp while keeping motion visible
        if (selectedTab != 1) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x52050810))
            )
        }

        if (isExpanded) {
            // Honor Magic V3 Unfolded Dual-Pane Cockpit (width >= 600dp)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Pane: Brand Header + Live Sky Status + Vertical Navigation Rail
                Column(
                    modifier = Modifier
                        .width(250.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0x52070B14))
                        .border(1.dp, Color(0x33D4AF37), RoundedCornerShape(24.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column {
                        Text(
                            text = "MAKMIRZA ADDON",
                            color = Color(0xFFD4AF37),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (settings.isArabic) "لوحة التحكم المزدوجة" else "Dual-Pane Glass Cockpit",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Live City + Temperature Status Card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x28FFFFFF))
                            .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(1) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.activeCityName(),
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (settings.isArabic) "رطوبة ${liveWx.humidity}% • AQI ${liveWx.aqi}"
                                       else "Hum ${liveWx.humidity}% • AQI ${liveWx.aqi}",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.5.sp
                            )
                        }
                        GpsLocation3DButton(settings = settings, compact = true)
                        Text(
                            text = "${liveWx.tempC}°",
                            color = Color(0xFFFFE082),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            val active = selectedTab == idx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) Color(0x3AD4AF37) else Color(0x16FFFFFF))
                                    .border(1.dp, if (active) Color(0xFFD4AF37) else Color(0x20FFFFFF), RoundedCornerShape(14.dp))
                                    .clickable { onSelectTab(idx) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Icon(
                                    icons[idx],
                                    contentDescription = null,
                                    tint = if (active) Color(0xFFD4AF37) else Color(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = label,
                                    color = if (active) Color.White else Color(0xFFCBD5E1),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Right Pane: Active Module Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ActiveModuleContent(
                        selectedTab = selectedTab,
                        podSection = podSection,
                        settings = settings,
                        weatherPreviewMode = weatherPreviewMode,
                        onSelectWeatherPreview = { weatherPreviewMode = it },
                        onSelectTab = onSelectTab
                    )
                    Spacer(Modifier.height(20.dp))
                }
            }
        } else {
            // Compact Cover Screen / Standard Phone Single-Pane Layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "MAKMIRZA ADDON",
                            color = Color(0xFFD4AF37),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (settings.isArabic) "حزمة الأدوات الزجاجية الفاخرة" else "Luxury Glass Widget Suite",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedTab == 11) Color(0x38D4AF37) else Color(0x1CFFFFFF))
                            .border(1.dp, if (selectedTab == 11) Color(0xFFD4AF37) else Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                            .clickable { onSelectTab(11) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(16.dp))
                            Text(
                                text = if (settings.isArabic) "الإعدادات" else "Settings",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) Color(0x33D4AF37) else Color(0x18FFFFFF))
                                .border(1.dp, if (active) Color(0xFFD4AF37) else Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                                .clickable { onSelectTab(idx) }
                                .padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(icons[idx], contentDescription = null, tint = if (active) Color(0xFFD4AF37) else Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            Text(label, color = if (active) Color.White else Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ActiveModuleContent(
                        selectedTab = selectedTab,
                        podSection = podSection,
                        settings = settings,
                        weatherPreviewMode = weatherPreviewMode,
                        onSelectWeatherPreview = { weatherPreviewMode = it },
                        onSelectTab = onSelectTab
                    )
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ActiveModuleContent(
    selectedTab: Int,
    podSection: Int,
    settings: AddonSettings,
    weatherPreviewMode: Int,
    onSelectWeatherPreview: (Int) -> Unit,
    onSelectTab: (Int) -> Unit
) {
    when (selectedTab) {
        0 -> WatchAndHubTab(settings = settings, onOpenConverter = { onSelectTab(4) })
        1 -> {
            // Weather Animation Preview Bar (Live + Rain/Snow/Storm/Clouds Instant Demo)
            val labels = if (settings.isArabic) {
                listOf("حي ✦", "مطر 🌧", "ثلج ❄️", "عاصفة ⛈", "غيوم ☁️")
            } else {
                listOf("Live ✦", "Rain 🌧", "Snow ❄️", "Storm ⛈", "Clouds ☁️")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                labels.forEachIndexed { modeIdx, lbl ->
                    FilterChip(
                        selected = weatherPreviewMode == modeIdx,
                        onClick = { onSelectWeatherPreview(modeIdx) },
                        label = { Text(lbl, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }
            WeatherDetailTab(settings = settings)
        }
        2 -> PrayerFullTab(settings = settings)
        3 -> CountdownsFullTab(settings = settings, initialSection = podSection)
        4 -> DateConverterTab(settings = settings)
        5 -> TasbeehHubTab(settings = settings)
        6 -> AthkarNightTab(settings = settings)
        7 -> FastingHealthTab(settings = settings)
        8 -> QuranKhatmahTab(settings = settings)
        9 -> WisdomTelemetryTab(settings = settings)
        10 -> StatsBackupTab(settings = settings)
        11 -> AboutTab(settings = settings)
    }
}

@Composable
private fun WatchAndHubTab(settings: AddonSettings, onOpenConverter: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = Color(settings.watchAccentColor)
    val fullDatePill = remember(settings.hijriDayOffset, settings.isArabic) {
        HijriDateEngine.formatFullDateBar(dayOffset = settings.hijriDayOffset, isArabic = settings.isArabic)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x16FFFFFF))
            .border(1.dp, Color(0x33D4AF37), RoundedCornerShape(24.dp))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LiveSwissWatchCanvas(
                accentColor = accent,
                bezelStyleId = settings.watchBezelStyle,
                dialStyleId = settings.watchDialStyle,
                hijriDayOffset = settings.hijriDayOffset,
                showHijriWindow = settings.watchShowHijriWindow,
                modifier = Modifier.size(230.dp)
            )
            if (settings.watchShowBottomDatePill) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = fullDatePill,
                    color = Color(0xFFFFF3D1),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC0B101C))
                        .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenConverter)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            // 1. Classical Bezel Metal Selector (4 Finishes)
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (settings.isArabic) "معدن الإطار الفاخر (Bezel)" else "Classical Case & Bezel Metal",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WatchBezelStyle.entries.forEach { b ->
                    val sel = settings.watchBezelStyle == b.id
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) Color(0x38D4AF37) else Color(0x22000000))
                            .border(1.2.dp, if (sel) Color(0xFFD4AF37) else Color(0x30FFFFFF), RoundedCornerShape(14.dp))
                            .clickable {
                                scope.launch {
                                    AddonPrefsRepository.setWatchBezel(context, b.id)
                                    WidgetRefreshWorker.refreshAllWidgets(context)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(Color(b.previewColor))
                                .border(1.dp, Color.White, CircleShape)
                        )
                        Text(
                            text = if (settings.isArabic) b.nameAr else b.nameEn,
                            color = if (sel) Color(0xFFFFE699) else Color(0xFFE2E8F0),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 2. Luxury Watch Dial Face Selector (5 Classical Faces)
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (settings.isArabic) "لون مينا الساعة (الخلفية)" else "Luxury Watch Dial Face",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WatchDialStyle.entries.forEach { d ->
                    val sel = settings.watchDialStyle == d.id
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) Color(0x38D4AF37) else Color(0x22000000))
                            .border(1.2.dp, if (sel) Color(0xFFD4AF37) else Color(0x30FFFFFF), RoundedCornerShape(14.dp))
                            .clickable {
                                scope.launch {
                                    AddonPrefsRepository.setWatchDial(context, d.id)
                                    WidgetRefreshWorker.refreshAllWidgets(context)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(Color(d.previewColor))
                                .border(1.dp, Color(0x99FFFFFF), CircleShape)
                        )
                        Text(
                            text = if (settings.isArabic) d.nameAr else d.nameEn,
                            color = if (sel) Color(0xFFFFE699) else Color(0xFFE2E8F0),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Second Hand Accent Swatches (5 Existing Signature Colors)
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (settings.isArabic) "لون عقرب الثواني والتفاصيل" else "Second Hand Accent",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            val swatches = listOf(0xFFD93829.toInt(), 0xFFD4AF37.toInt(), 0xFF10B981.toInt(), 0xFF38BDF8.toInt(), 0xFFE2E8F0.toInt())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                swatches.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (settings.watchAccentColor == hex) 2.5.dp else 1.dp,
                                color = if (settings.watchAccentColor == hex) Color.White else Color(0x44FFFFFF),
                                shape = CircleShape
                            )
                            .clickable {
                                scope.launch {
                                    AddonPrefsRepository.setWatchAccent(context, hex)
                                    WidgetRefreshWorker.refreshAllWidgets(context)
                                }
                            }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassStyleSelector(settings = settings)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (settings.isArabic) "نافذة التاريخ الهجري عند الساعة ٩" else "9 o'clock Hijri Date Window", color = Color.White, fontSize = 12.5.sp)
                Switch(
                    checked = settings.watchShowHijriWindow,
                    onCheckedChange = {
                        scope.launch {
                            AddonPrefsRepository.setWatchShowHijriWindow(context, it)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (settings.isArabic) "شريط التاريخ الهجري والميلادي أسفل الساعة" else "Bottom Hijri • Gregorian Date Pill", color = Color.White, fontSize = 12.5.sp)
                Switch(
                    checked = settings.watchShowBottomDatePill,
                    onCheckedChange = {
                        scope.launch {
                            AddonPrefsRepository.setWatchShowBottomDatePill(context, it)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    }
                )
            }
        }
    }

    Text(
        text = if (settings.isArabic) "إضافة الويدجت إلى الشاشة الرئيسية" else "Pin Widgets to Home Screen",
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold
    )

    AddonRegistry.activeAddons.forEach { addon ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0x18FFFFFF))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(18.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (settings.isArabic) addon.titleAr else addon.titleEn, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(addon.gridSize, color = Color(0xFFD4AF37), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (settings.isArabic) addon.subtitleAr else addon.subtitleEn, color = Color(0xFF94A3B8), fontSize = 11.5.sp)
            }
            Button(
                onClick = { pinWidgetToHome(context, addon.providerClass) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (settings.isArabic) "إضافة" else "Pin", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun pinWidgetToHome(context: Context, providerClass: Class<*>) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, providerClass)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(context, "Long-press your home screen -> Widgets -> MakmirzaAddon", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun LiveSwissWatchCanvas(
    accentColor: Color,
    bezelStyleId: Int,
    dialStyleId: Int,
    hijriDayOffset: Int,
    showHijriWindow: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val thuluthTypeface = remember(context) { ThuluthFontLoader.get(context) }
    val hijri = remember(hijriDayOffset) { HijriDateEngine.gregorianToHijri(LocalDate.now(), hijriDayOffset) }
    val bezel = remember(bezelStyleId) { WatchBezelStyle.fromId(bezelStyleId) }
    val dial = remember(dialStyleId) { WatchDialStyle.fromId(dialStyleId) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(65L)
        }
    }
    val brandPaint = remember(dialStyleId) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dial.primaryTextColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }
    val thuluthPaint = remember(thuluthTypeface, dialStyleId) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dial.accentTextColor
            textAlign = Paint.Align.CENTER
            typeface = thuluthTypeface
            if (!dial.isLightDial) {
                setShadowLayer(5f, 0f, 2f, 0xCC000000.toInt())
            } else {
                setShadowLayer(2f, 0f, 1f, 0x33000000)
            }
        }
    }
    val datePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    val batonLight = when {
        dial.isLightDial -> Color(0xFF334155)
        bezel == WatchBezelStyle.YELLOW_GOLD -> Color(0xFFFFE699)
        bezel == WatchBezelStyle.ROSE_GOLD -> Color(0xFFF7C9B6)
        else -> Color(0xFFF3F5F8)
    }
    val batonDark = when {
        dial.isLightDial -> Color(0xFF0F172A)
        bezel == WatchBezelStyle.YELLOW_GOLD -> Color(0xFFA67C1E)
        bezel == WatchBezelStyle.ROSE_GOLD -> Color(0xFFA36250)
        else -> Color(0xFF8A94A3)
    }

    Canvas(modifier = modifier.aspectRatio(1f)) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.47f
        val center = Offset(cx, cy)

        drawCircle(
            brush = Brush.sweepGradient(bezel.sweepColors.map { Color(it) }, center = center),
            radius = r,
            center = center
        )
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color(0xFF0A0C10), Color(bezel.sweepColors[1]).copy(alpha = 0.7f)),
                Offset(cx - r, cy - r),
                Offset(cx + r, cy + r)
            ),
            radius = r * 0.935f,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(dial.centerColor), Color(dial.midColor), Color(dial.edgeColor)),
                Offset(cx, cy - r * 0.12f),
                r * 0.95f
            ),
            radius = r * 0.905f,
            center = center
        )
        val ringCol = if (dial.isLightDial) Color(0x558A6218) else Color(0x38D4AF37)
        drawCircle(ringCol, radius = r * 0.855f, center = center, style = Stroke(r * 0.008f))
        drawCircle(ringCol, radius = r * 0.64f, center = center, style = Stroke(r * 0.008f))

        for (i in 0 until 60) {
            val ang = Math.toRadians(i * 6.0 - 90.0)
            val major = i % 5 == 0
            val outer = r * 0.888f
            val inner = if (major) r * 0.835f else r * 0.856f
            drawLine(
                color = Color(if (major) dial.majorTickColor else dial.minorTickColor),
                start = Offset(cx + inner * cos(ang).toFloat(), cy + inner * sin(ang).toFloat()),
                end = Offset(cx + outer * cos(ang).toFloat(), cy + outer * sin(ang).toFloat()),
                strokeWidth = if (major) r * 0.014f else r * 0.008f,
                cap = StrokeCap.Round
            )
        }

        for (i in 0 until 12) {
            if (i == 3) continue
            if (i == 9 && showHijriWindow) continue
            rotate(i * 30f, pivot = center) {
                if (i == 0) {
                    drawRect(batonLight, Offset(cx - r * 0.06f, cy - r * 0.815f), Size(r * 0.048f, r * 0.165f))
                    drawRect(batonLight, Offset(cx + r * 0.012f, cy - r * 0.815f), Size(r * 0.048f, r * 0.165f))
                } else {
                    val bw = if (i == 6 || i == 9) r * 0.062f else r * 0.044f
                    val bh = if (i == 6 || i == 9) r * 0.155f else r * 0.13f
                    drawRect(batonLight, Offset(cx - bw * 0.5f, cy - r * 0.815f), Size(bw * 0.5f, bh))
                    drawRect(batonDark, Offset(cx, cy - r * 0.815f), Size(bw * 0.5f, bh))
                }
            }
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        brandPaint.textSize = r * 0.092f
        datePaint.textSize = r * 0.12f

        thuluthPaint.textSize = r * 0.285f
        val maxDayW = r * 1.12f
        val measured = thuluthPaint.measureText(hijri.dayNameAr)
        if (measured > maxDayW && measured > 0f) {
            thuluthPaint.textSize = (thuluthPaint.textSize * (maxDayW / measured)).coerceAtLeast(r * 0.175f)
        }
        val tFm = thuluthPaint.fontMetrics
        val thuluthBaseY = (cy + r * 0.44f) - (tFm.ascent + tFm.descent) * 0.48f

        val dw = r * 0.22f
        val dh = r * 0.17f
        val gregX = cx + r * 0.57f
        val dBg = Color(dial.dateBoxBgColor)
        val gBord = if (dial.isLightDial) Color(0xFF8A6218) else Color(0xFFB4BCC8)
        drawRoundRect(dBg, Offset(gregX - dw * 0.5f, cy - dh * 0.5f), Size(dw, dh), CornerRadius(r * 0.022f, r * 0.022f))
        drawRoundRect(gBord, Offset(gregX - dw * 0.5f, cy - dh * 0.5f), Size(dw, dh), CornerRadius(r * 0.022f, r * 0.022f), Stroke(r * 0.011f))

        val hijriX = cx - r * 0.57f
        if (showHijriWindow) {
            drawRoundRect(dBg, Offset(hijriX - dw * 0.5f, cy - dh * 0.5f), Size(dw, dh), CornerRadius(r * 0.022f, r * 0.022f))
            drawRoundRect(Color(dial.dateBoxBorderColor), Offset(hijriX - dw * 0.5f, cy - dh * 0.5f), Size(dw, dh), CornerRadius(r * 0.022f, r * 0.022f), Stroke(r * 0.011f))
        }

        drawContext.canvas.nativeCanvas.apply {
            drawText("MAKMIRZA", cx, cy - r * 0.30f, brandPaint)
            drawText(hijri.dayNameAr, cx, thuluthBaseY, thuluthPaint)
            val fm = datePaint.fontMetrics
            val textY = cy - (fm.ascent + fm.descent) * 0.5f
            datePaint.color = dial.dateBoxTextColor
            drawText(cal.get(Calendar.DAY_OF_MONTH).toString(), gregX, textY, datePaint)
            if (showHijriWindow) {
                datePaint.color = 0xFFFFF3D1.toInt()
                drawText(HijriDateEngine.toArabicDigits(hijri.day.toString()), hijriX, textY, datePaint)
            }
        }

        val sec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val min = cal.get(Calendar.MINUTE) + sec / 60f
        val hr = cal.get(Calendar.HOUR) + min / 60f

        rotate(hr * 30f, pivot = center) {
            drawPath(Path().apply { moveTo(cx, cy + r * 0.13f); lineTo(cx - r * 0.052f, cy); lineTo(cx, cy - r * 0.53f); close() }, batonLight)
            drawPath(Path().apply { moveTo(cx, cy + r * 0.13f); lineTo(cx + r * 0.052f, cy); lineTo(cx, cy - r * 0.53f); close() }, batonDark)
        }
        rotate(min * 6f, pivot = center) {
            drawPath(Path().apply { moveTo(cx, cy + r * 0.16f); lineTo(cx - r * 0.04f, cy); lineTo(cx, cy - r * 0.77f); close() }, batonLight)
            drawPath(Path().apply { moveTo(cx, cy + r * 0.16f); lineTo(cx + r * 0.04f, cy); lineTo(cx, cy - r * 0.77f); close() }, batonDark)
        }
        rotate(sec * 6f, pivot = center) {
            drawLine(accentColor, Offset(cx, cy + r * 0.22f), Offset(cx, cy - r * 0.83f), strokeWidth = r * 0.013f, cap = StrokeCap.Round)
            drawCircle(accentColor, radius = r * 0.026f, center = Offset(cx, cy + r * 0.16f))
        }
        drawCircle(batonLight, radius = r * 0.044f, center = center)
        drawCircle(accentColor, radius = r * 0.024f, center = center)
        drawCircle(Color(0xFF0A0C10), radius = r * 0.010f, center = center)
    }
}
