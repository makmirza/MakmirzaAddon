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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.CityPreset
import com.makmirza.addon.engines.AstronomyGuide
import com.makmirza.addon.engines.FullWeatherReport
import com.makmirza.addon.engines.MoonPhaseMath
import com.makmirza.addon.engines.WeatherEngine
import com.makmirza.addon.engines.WeatherSnapshot
import com.makmirza.addon.engines.wmoEmoji
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun WeatherDetailTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedCities = remember(settings.savedCitiesJson) { settings.savedCities() }

    var report by remember { mutableStateOf<FullWeatherReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var dropdownOpen by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.lat, settings.lon) {
        loading = true
        val fetched = WeatherEngine.fetchFull(settings.lat, settings.lon)
        if (fetched != null) {
            report = fetched
            val cur = fetched.current
            AddonPrefsRepository.cacheWeather(
                context, cur.tempC, cur.feelsLikeC, cur.highC, cur.lowC,
                cur.humidity, cur.pressureHpa, cur.windKmh, cur.windDirDeg, cur.cloudCover,
                cur.rainProb, cur.precipMm, cur.uvIndex, cur.sunrise, cur.sunset,
                cur.aqi, cur.wmoCode, cur.isDay
            )
            WidgetRefreshWorker.refreshAllWidgets(context)
        }
        loading = false
    }

    val wx = report?.current ?: WeatherSnapshot.fromSettings(settings)

    // 1. Multi-City Dropdown Selector & Add City Button (Up to 10 Cities)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x22FFFFFF))
                    .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(16.dp))
                    .clickable { dropdownOpen = true }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(18.dp))
                    Text(
                        text = "${settings.activeCityName()}  (${savedCities.size}/10)",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = Color(0xFF94A3B8))
            }

            DropdownMenu(
                expanded = dropdownOpen,
                onDismissRequest = { dropdownOpen = false }
            ) {
                savedCities.forEach { city ->
                    val label = if (settings.isArabic) city.nameAr else city.nameEn
                    val sub = if (city.country.isNotBlank()) " (${city.country})" else ""
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$label$sub",
                                    fontWeight = if (city.nameEn == settings.cityNameEn) FontWeight.Bold else FontWeight.Normal
                                )
                                if (savedCities.size > 1) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                AddonPrefsRepository.removeSavedCity(context, city)
                                                WidgetRefreshWorker.triggerImmediate(context)
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        },
                        onClick = {
                            dropdownOpen = false
                            scope.launch {
                                AddonPrefsRepository.setCity(context, city)
                                WidgetRefreshWorker.triggerImmediate(context)
                            }
                        }
                    )
                }
            }
        }

        GpsLocation3DButton(settings = settings, compact = true)

        Button(
            onClick = {
                if (savedCities.size >= 10) {
                    Toast.makeText(
                        context,
                        if (settings.isArabic) "الحد الأقصى ١٠ مدن — احذف مدينة أولاً" else "Max 10 cities reached — remove one first",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    showAddDialog = true
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (settings.isArabic) "مدينة" else "City", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
    }

    // 2. Hero Frosted Weather Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(listOf(Color(0x2E1A2E52), Color(0x240C1528), Color(0x30060B16)))
            )
            .border(1.2.dp, Color(0x4D38BDF8), RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(settings.activeCityName(), color = Color(0xFFCBD5E1), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${wx.tempC}°", color = Color.White, fontSize = 50.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "H:${wx.highC}°  L:${wx.lowC}°",
                        color = Color(0xFF94A3B8),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                Text(
                    text = "${wx.conditionText(settings.isArabic)}  •  " +
                        if (settings.isArabic) "المحسوسة ${wx.feelsLikeC}°" else "Feels ${wx.feelsLikeC}°",
                    color = Color(0xFFFFD54F),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(wx.conditionEmoji(), fontSize = 46.sp)
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF38BDF8))
                }
            }
        }

        // Sunrise / Sunset / Precipitation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x26D4AF37))
                .border(1.dp, Color(0x44D4AF37), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("🌅 ${wx.sunrise}", color = Color(0xFFFFE082), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("🌇 ${wx.sunset}", color = Color(0xFFFFE082), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                String.format(Locale.US, "🌧 %d%% (%.1f mm)", wx.rainProb, wx.precipMm),
                color = Color(0xFF7DD3FC),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Detailed Telemetry 2x3 Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WxGlassTile(if (settings.isArabic) "الرطوبة" else "Humidity", "💧 ${wx.humidity}%", Color(0xFF38BDF8), Modifier.weight(1f))
            WxGlassTile(if (settings.isArabic) "الرياح" else "Wind", "💨 ${wx.windKmh} ${wx.windCompass(settings.isArabic)}", Color(0xFFE2E8F0), Modifier.weight(1f))
            WxGlassTile(if (settings.isArabic) "الأشعة UV" else "UV Index", String.format(Locale.US, "🔆 %.1f %s", wx.uvIndex, wx.uvLabel(settings.isArabic)), Color(0xFFFBBF24), Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WxGlassTile(if (settings.isArabic) "جودة الهواء" else "US AQI", "🍃 ${wx.aqiLabel(settings.isArabic)}", Color(wx.aqiColorInt()), Modifier.weight(1f))
            WxGlassTile(if (settings.isArabic) "الضغط" else "Pressure", "🧭 ${wx.pressureHpa} hPa", Color(0xFFD4AF37), Modifier.weight(1f))
            WxGlassTile(if (settings.isArabic) "الغيوم" else "Clouds", "☁️ ${wx.cloudCover}%", Color(0xFFCBD5E1), Modifier.weight(1f))
        }
    }

    // 3. 24-Hour Forecast Strip (Hourly Changes & Precipitation)
    val hourly = report?.hourly.orEmpty()
    if (hourly.isNotEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0x18FFFFFF))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (settings.isArabic) "التوقعات الساعية (٢٤ ساعة)" else "24-Hour Forecast & Precipitation",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hourly.forEach { hr ->
                    Column(
                        modifier = Modifier
                            .width(66.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x24000000))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(hr.hourLabel, color = Color(0xFF94A3B8), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(wmoEmoji(hr.wmoCode, hr.isDay), fontSize = 20.sp)
                        Text("${hr.tempC}°", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("💧${hr.precipProb}%", color = Color(0xFF38BDF8), fontSize = 10.sp)
                        if (hr.precipMm > 0.0) {
                            Text(String.format(Locale.US, "%.1fmm", hr.precipMm), color = Color(0xFF7DD3FC), fontSize = 9.5.sp)
                        }
                    }
                }
            }
        }
    }

    // 4. 7-Day Weekly Forecast with Precipitation & Temp Range
    val daily = report?.daily.orEmpty()
    if (daily.isNotEmpty()) {
        val weekMin = daily.minOf { it.minC }
        val weekMax = daily.maxOf { it.maxC }.coerceAtLeast(weekMin + 1)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0x18FFFFFF))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (settings.isArabic) "توقعات الأسبوع (٧ أيام)" else "7-Day Weekly Forecast",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            daily.forEach { d ->
                val fillFrac = ((d.maxC - d.minC).toFloat() / (weekMax - weekMin).toFloat()).coerceIn(0.18f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22000000))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (settings.isArabic) d.dayLabelAr else d.dayLabelEn,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(64.dp)
                    )
                    Text(wmoEmoji(d.wmoCode, true), fontSize = 18.sp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp)) {
                        Text("💧${d.precipProbMax}%", color = Color(0xFF38BDF8), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        if (d.precipSumMm > 0.0) {
                            Text(String.format(Locale.US, "%.1fmm", d.precipSumMm), color = Color(0xFF94A3B8), fontSize = 9.5.sp)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("${d.minC}°", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0x28FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFrac)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFFFBBF24))))
                            )
                        }
                        Text("${d.maxC}°", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // 5. Astronomy & Sky-Watching Guide
    val moonPct = remember { MoonPhaseMath.illuminationPercent() }
    val moonAge = remember { MoonPhaseMath.lunarAgeDays() }
    val moonName = remember(settings.isArabic) { MoonPhaseMath.phaseName(settings.isArabic) }
    val (skyVerdict, skyColHex) = remember(wx.cloudCover, moonPct, settings.isArabic) {
        AstronomyGuide.stargazingVerdict(wx.cloudCover, moonPct, settings.isArabic)
    }
    val upcomingSky = remember(settings.isArabic) { AstronomyGuide.nextEvents(count = 2, isArabic = settings.isArabic) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0x261B1F3B), Color(0x220B1020))))
            .border(1.dp, Color(0x44D4AF37), RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (settings.isArabic) "الفلك ورصد السماء الليلة" else "Astronomy & Sky-Watching Guide",
                color = Color(0xFFFFE082),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(skyVerdict, color = Color(skyColHex), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Moon3DGlobe(modifier = Modifier.size(86.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(moonName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WxGlassTile(if (settings.isArabic) "الإضاءة" else "Illumination", "$moonPct%", Color(0xFF38BDF8), Modifier.weight(1f))
                    WxGlassTile(if (settings.isArabic) "عمر القمر" else "Lunar Age", String.format(Locale.US, "%.1fd", moonAge), Color(0xFFD4AF37), Modifier.weight(1f))
                }
            }
        }
        if (false) Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WxGlassTile(if (settings.isArabic) "طور القمر" else "Moon Phase", "🌙 $moonName", Color(0xFFE2E8F0), Modifier.weight(1.2f))
            WxGlassTile(if (settings.isArabic) "الإضاءة" else "Illumination", "$moonPct%", Color(0xFF38BDF8), Modifier.weight(0.9f))
            WxGlassTile(if (settings.isArabic) "عمر القمر" else "Lunar Age", String.format(Locale.US, "%.1fd", moonAge), Color(0xFFD4AF37), Modifier.weight(0.9f))
        }

        upcomingSky.forEach { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x26000000))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "✨ " + if (settings.isArabic) item.event.titleAr else item.event.titleEn,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (settings.isArabic) "بعد ${item.daysAway} يوم" else "In ${item.daysAway}d",
                        color = Color(0xFF34D399),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${item.dateLabel}  •  " + if (settings.isArabic) item.event.rateLabelAr else item.event.rateLabelEn,
                    color = Color(0xFFD4AF37),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (settings.isArabic) item.event.howToSeeAr else item.event.howToSeeEn,
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.5.sp
                )
            }
        }
    }

    // Add City Worldwide Search Dialog
    if (showAddDialog) {
        AddCityDialog(
            isArabic = settings.isArabic,
            onDismiss = { showAddDialog = false },
            onAdd = { city ->
                showAddDialog = false
                scope.launch {
                    val ok = AddonPrefsRepository.addSavedCity(context, city)
                    if (ok) WidgetRefreshWorker.triggerImmediate(context)
                }
            }
        )
    }
}

@Composable
private fun WxGlassTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0x26000000))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(13.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 10.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = color, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun AddCityDialog(isArabic: Boolean, onDismiss: () -> Unit, onAdd: (CityPreset) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CityPreset>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isArabic) "إضافة مدينة (حتى ١٠ مدن)" else "Add City (Up to 10 Cities)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(if (isArabic) "اسم المدينة (مثال: لندن، دبي)" else "City name (e.g. London, Dubai)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
            textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)
        
                    )
                    IconButton(onClick = {
                        scope.launch {
                            searching = true
                            results = WeatherEngine.searchCities(query, isArabic)
                            searching = false
                        }
                    }) {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    }
                }
                if (searching) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
                results.forEach { city ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x1AFFFFFF))
                            .clickable { onAdd(city) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(city.nameEn, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            if (city.country.isNotBlank()) {
                                Text(city.country, fontSize = 11.sp, color = Color(0xFF94A3B8))
                            }
                        }
                        Text("+", fontWeight = FontWeight.Bold, color = Color(0xFFD4AF37), fontSize = 18.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إغلاق" else "Close")
            }
        }
    )
}
