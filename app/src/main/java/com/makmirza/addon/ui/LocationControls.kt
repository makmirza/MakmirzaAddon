package com.makmirza.addon.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.engines.GpsUpdateResult
import com.makmirza.addon.engines.LocationUpdateEngine
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.launch

/**
 * Prominent 3D beveled one-tap GPS button (zero background battery drain).
 * Updates the active city across Weather, Prayer Times & Alarms, Qiblah, and Night Thirds.
 * Shows a clear popup prompting to activate GPS if Location is currently turned off.
 */
@Composable
fun GpsLocation3DButton(
    settings: AddonSettings,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var showGpsOffDialog by remember { mutableStateOf(false) }

    fun triggerGpsFix() {
        if (locating) return
        if (!LocationUpdateEngine.isGpsOrLocationEnabled(context)) {
            showGpsOffDialog = true
            return
        }
        scope.launch {
            locating = true
            val res = LocationUpdateEngine.detectAndApplyCurrentLocation(context)
            locating = false
            when (res) {
                is GpsUpdateResult.Success -> {
                    val cityLabel = if (settings.isArabic) res.city.nameAr else res.city.nameEn
                    Toast.makeText(
                        context,
                        if (settings.isArabic) "✓ تم تحديث الموقع إلى $cityLabel لجميع الإضافات"
                        else "✓ Location updated to $cityLabel across all widgets",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                GpsUpdateResult.GpsDisabled -> {
                    showGpsOffDialog = true
                }
                GpsUpdateResult.PermissionMissing -> {
                    Toast.makeText(
                        context,
                        if (settings.isArabic) "يرجى السماح بصلاحية الموقع أولاً"
                        else "Please allow Location permission first",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                GpsUpdateResult.FixUnavailable -> {
                    Toast.makeText(
                        context,
                        if (settings.isArabic) "تعذّر تحديد الموقع — بقي التطبيق على ${settings.activeCityName()}"
                        else "Could not get GPS fix — staying on ${settings.activeCityName()}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerGpsFix()
        } else {
            Toast.makeText(
                context,
                if (settings.isArabic) "تم رفض صلاحية الموقع — سيبقى التطبيق على آخر مدينة محفوظة"
                else "Location permission denied — staying on last saved city",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val pillShape = RoundedCornerShape(14.dp)

    // Raised 3D physical push-button: dark metallic base lip + elevated cyan-sapphire glossy cap + top specular rim
    Box(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = pillShape,
                ambientColor = Color(0xFF38BDF8),
                spotColor = Color(0xFF38BDF8)
            )
            .clip(pillShape)
            .background(Color(0xFF073554)) // 3D bottom lip thickness
            .padding(bottom = 3.dp)
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF38BDF8), // bright top bevel
                        Color(0xFF0284C7), // rich sapphire midtone
                        Color(0xFF0369A1)  // deeper underside
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0xE6FFFFFF), // crisp 3D top specular highlight
                        Color(0x557DD3FC),
                        Color(0x66082F49)
                    )
                ),
                shape = pillShape
            )
            .clickable(enabled = !locating) {
                if (!LocationUpdateEngine.hasLocationPermission(context)) {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else {
                    triggerGpsFix()
                }
            }
            .padding(
                horizontal = if (compact) 10.dp else 13.dp,
                vertical = if (compact) 8.dp else 9.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        if (locating) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.2.dp,
                color = Color.White
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = if (settings.isArabic) "تحديث الموقع عبر GPS" else "Update GPS Location",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                if (!compact) {
                    Text(
                        text = if (settings.isArabic) "موقعي" else "GPS",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    if (showGpsOffDialog) {
        AlertDialog(
            onDismissRequest = { showGpsOffDialog = false },
            containerColor = Color(0xFF0E1525),
            titleContentColor = Color(0xFFFFE082),
            textContentColor = Color(0xFFE2E8F0),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.GpsOff,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = if (settings.isArabic) "خدمة الموقع (GPS) غير مفعّلة" else "GPS Location Is Off",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (settings.isArabic) {
                        "لحفظ البطارية لا يعمل التطبيق بتتبع الموقع في الخلفية. سيبقى التطبيق على آخر مدينة محفوظة (${settings.activeCityName()}) حتى تقوم بتفعيل الـ GPS ثم الضغط على زر الموقع لتحديث الطقس ومواقيت الصلاة والقبلة."
                    } else {
                        "To save battery, GPS never runs in the background. The app will stay on your last saved city (${settings.activeCityName()}) until you turn on GPS and tap the location button to update Weather, Prayer Times, and Qiblah."
                    },
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGpsOffDialog = false
                        try {
                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } catch (_: Throwable) {
                            Toast.makeText(
                                context,
                                if (settings.isArabic) "افتح إعدادات الموقع من شريط الإشعارات" else "Open Location from quick settings",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (settings.isArabic) "تفعيل الـ GPS" else "Turn On GPS",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showGpsOffDialog = false }) {
                    Text(
                        text = if (settings.isArabic) "إلغاء" else "Cancel",
                        color = Color(0xFF94A3B8),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

/**
 * Shared Location & 10-City Picker card for Settings & About tab.
 * Syncs with Weather, Prayer Times, Qiblah, and Night Thirds simultaneously.
 */
@Composable
fun SharedLocationCard(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedCities = remember(settings.savedCitiesJson) { settings.savedCities() }
    var dropdownOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x44D4AF37), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "الموقع والمدن المحفوظة (${savedCities.size}/10)" else "Active Location & Saved Cities (${savedCities.size}/10)",
                color = Color(0xFFFFE082),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = if (settings.isArabic) {
                "اختر مدينة من القائمة أو اضغط زر الموقع الأزرق لتحديث الطقس ومواقيت الصلاة والقبلة وأثلاث الليل دفعة واحدة (بدون استهلاك بطارية في الخلفية)."
            } else {
                "Pick a saved city or tap the raised GPS button to update Weather, Prayer Times, Qiblah, and Night Thirds at once (zero background battery drain)."
            },
            color = Color(0xFF94A3B8),
            fontSize = 11.5.sp,
            lineHeight = 16.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x24FFFFFF))
                        .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(14.dp))
                        .clickable { dropdownOpen = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(18.dp))
                        Text(
                            text = settings.activeCityName(),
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
                                                    WidgetRefreshWorker.refreshAllWidgets(context)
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
                                    WidgetRefreshWorker.refreshAllWidgets(context)
                                    WidgetRefreshWorker.triggerImmediate(context)
                                }
                            }
                        )
                    }
                }
            }

            GpsLocation3DButton(settings = settings, compact = false)
        }
    }
}
