package com.makmirza.addon.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.engines.QiblaEngine
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@SuppressLint("MissingPermission")
private fun requestFreshGps(
    context: Context,
    isArabic: Boolean,
    onCoordinates: (Double, Double) -> Unit
) {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (lm == null) {
        Toast.makeText(context, if (isArabic) "خدمة الموقع غير متوفرة" else "Location service unavailable", Toast.LENGTH_SHORT).show()
        return
    }
    val provider = when {
        lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
        lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
        else -> null
    }
    if (provider == null) {
        Toast.makeText(context, if (isArabic) "يرجى تفعيل GPS من إعدادات الهاتف" else "Please enable GPS in phone settings", Toast.LENGTH_SHORT).show()
        return
    }

    fun applyFix(loc: Location?) {
        if (loc != null) {
            onCoordinates(loc.latitude, loc.longitude)
            Toast.makeText(
                context,
                if (isArabic) "✓ تم تحديث إحداثيات القبلة بدقة" else "✓ Qiblah GPS coordinates updated",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                context,
                if (isArabic) "تعذّر التقاط إشارة GPS — حاول في مكان مفتوح" else "Could not get GPS fix — try near a window",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        try {
            lm.getCurrentLocation(provider, null, context.mainExecutor) { loc ->
                if (loc != null) {
                    applyFix(loc)
                } else {
                    val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    applyFix(last)
                }
            }
        } catch (_: Throwable) {
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            applyFix(last)
        }
    } else {
        val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        applyFix(last)
    }
}

@Composable
fun LuxuryQiblahCompassCard(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var smoothAzimuth by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(false) }
    var accuracyLevel by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    var showCalibrationDialog by remember { mutableStateOf(false) }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) {
            requestFreshGps(context, settings.isArabic) { lat, lon ->
                scope.launch {
                    AddonPrefsRepository.updateGpsCoordinates(context, lat, lon)
                    WidgetRefreshWorker.refreshAllWidgets(context)
                }
            }
        } else {
            Toast.makeText(
                context,
                if (settings.isArabic) "يلزم إذن الموقع لتحديث إحداثيات القبلة" else "Location permission needed to refresh Qiblah GPS",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun triggerGpsRefresh() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            requestFreshGps(context, settings.isArabic) { lat, lon ->
                scope.launch {
                    AddonPrefsRepository.updateGpsCoordinates(context, lat, lon)
                    WidgetRefreshWorker.refreshAllWidgets(context)
                }
            }
        } else {
            locPermLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    if (showCalibrationDialog) {
        QiblahCalibrationDialog(
            isArabic = settings.isArabic,
            onRefreshGps = { triggerGpsRefresh() },
            onDismiss = { showCalibrationDialog = false }
        )
    }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        hasSensor = rotSensor != null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rMat = FloatArray(9)
                val orient = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(rMat, event.values)
                SensorManager.getOrientation(rMat, orient)
                val rawDeg = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).toFloat()
                val diff = QiblaEngine.shortestAngleDiff(rawDeg, smoothAzimuth)
                smoothAzimuth = ((smoothAzimuth + diff * 0.18f) + 360f) % 360f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                accuracyLevel = accuracy
            }
        }
        if (rotSensor != null) {
            sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose { sm.unregisterListener(listener) }
    }

    val qiblaBearing = remember(settings.lat, settings.lon) { QiblaEngine.bearingDegrees(settings.lat, settings.lon) }
    val distKm = remember(settings.lat, settings.lon) { QiblaEngine.distanceKm(settings.lat, settings.lon) }
    val delta = QiblaEngine.shortestAngleDiff(qiblaBearing, smoothAzimuth)
    val aligned = abs(delta) <= 4.5f
    val ringAccent = if (aligned) Color(0xFF10B981) else Color(0xFFD4AF37)

    LaunchedEffect(aligned) {
        if (aligned) {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vib?.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    val cardinalPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }
    val degreePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = 0xAA94A3B8.toInt()
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0x281B2A48), Color(0x220C1324), Color(0x2C070B14))
                )
            )
            .border(1.2.dp, if (aligned) Color(0xAA10B981) else Color(0x4AD4AF37), RoundedCornerShape(26.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = if (settings.isArabic) "بوصلة القبلة الفاخرة" else "PRECISION QIBLAH",
                    color = Color(0xFFE5C158),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                Text(
                    text = "📍 ${settings.activeCityName()}",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Compact Calibration (معايرة) Pill Button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (accuracyLevel <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) Color(0x38FBBF24)
                            else Color(0x2638BDF8)
                        )
                        .border(
                            1.dp,
                            if (accuracyLevel <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) Color(0xFFFBBF24)
                            else Color(0x8838BDF8),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { showCalibrationDialog = true }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (accuracyLevel <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) Color(0xFFFDE68A) else Color(0xFF7DD3FC),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (settings.isArabic) "معايرة" else "Calibrate",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (aligned) Color(0x3310B981) else Color(0x26D4AF37))
                        .border(1.dp, ringAccent, RoundedCornerShape(12.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (aligned) {
                            if (settings.isArabic) "✓ قبلة" else "✓ LOCK"
                        } else {
                            val dir = if (delta > 0) (if (settings.isArabic) "يمين" else "R") else (if (settings.isArabic) "يسار" else "L")
                            "${abs(delta).roundToInt()}° $dir"
                        },
                        color = if (aligned) Color(0xFF34D399) else Color(0xFFFFE082),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Compass Dial Canvas
        Canvas(modifier = Modifier.size(270.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.47f
            val center = Offset(cx, cy)

            if (aligned) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x4410B981), Color(0x0010B981)),
                        center = center,
                        radius = r * 1.12f
                    ),
                    radius = r * 1.12f,
                    center = center
                )
            }

            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(
                        Color(0xFF3A414D), Color(0xFFE2E8F0), Color(0xFF647082),
                        Color(0xFF1A202B), Color(0xFFCBD5E1), Color(0xFF3A414D)
                    ),
                    center = center
                ),
                radius = r,
                center = center
            )
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF0A0D14), Color(0xFF475569)),
                    Offset(cx - r, cy - r), Offset(cx + r, cy + r)
                ),
                radius = r * 0.94f,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF1A2438), Color(0xFF0D1320), Color(0xFF060910)),
                    center = Offset(cx, cy - r * 0.1f),
                    radius = r * 0.92f
                ),
                radius = r * 0.91f,
                center = center
            )
            drawCircle(
                color = ringAccent.copy(alpha = if (aligned) 0.95f else 0.50f),
                radius = r * 0.91f,
                center = center,
                style = Stroke(if (aligned) 4.5f else 2.4f)
            )
            drawCircle(
                color = Color(0x2AD4AF37),
                radius = r * 0.60f,
                center = center,
                style = Stroke(1.5f)
            )

            rotate(-smoothAzimuth, pivot = center) {
                for (deg in 0 until 360 step 5) {
                    val rad = Math.toRadians(deg - 90.0)
                    val isCardinal = deg % 90 == 0
                    val isMajor = deg % 30 == 0
                    val outer = r * 0.885f
                    val inner = when {
                        isCardinal -> r * 0.775f
                        isMajor -> r * 0.805f
                        else -> r * 0.845f
                    }
                    drawLine(
                        color = when {
                            deg == 0 -> Color(0xFFEF4444)
                            isCardinal -> Color(0xFFF8FAFC)
                            isMajor -> Color(0xFFC9A86A)
                            else -> Color(0x5594A3B8)
                        },
                        start = Offset(cx + inner * cos(rad).toFloat(), cy + inner * sin(rad).toFloat()),
                        end = Offset(cx + outer * cos(rad).toFloat(), cy + outer * sin(rad).toFloat()),
                        strokeWidth = if (isCardinal) 4f else if (isMajor) 2.6f else 1.3f,
                        cap = StrokeCap.Round
                    )

                    if (isMajor && !isCardinal) {
                        degreePaint.textSize = r * 0.068f
                        val tr = r * 0.715f
                        val tx = cx + tr * cos(rad).toFloat()
                        val ty = cy + tr * sin(rad).toFloat() + degreePaint.textSize * 0.35f
                        drawContext.canvas.nativeCanvas.drawText("$deg", tx, ty, degreePaint)
                    }
                }

                val labels = if (settings.isArabic) listOf("ش", "ق", "ج", "غ") else listOf("N", "E", "S", "W")
                val angles = listOf(0.0, 90.0, 180.0, 270.0)
                cardinalPaint.textSize = r * 0.115f
                for (i in 0..3) {
                    val rad = Math.toRadians(angles[i] - 90.0)
                    val tx = cx + (r * 0.675f) * cos(rad).toFloat()
                    val ty = cy + (r * 0.675f) * sin(rad).toFloat() + cardinalPaint.textSize * 0.36f
                    cardinalPaint.color = if (i == 0) 0xFFEF4444.toInt() else 0xFFF8FAFC.toInt()
                    drawContext.canvas.nativeCanvas.drawText(labels[i], tx, ty, cardinalPaint)
                }

                val northNeedle = Path().apply {
                    moveTo(cx, cy - r * 0.56f)
                    lineTo(cx - r * 0.042f, cy - r * 0.25f)
                    lineTo(cx, cy - r * 0.31f)
                    lineTo(cx + r * 0.042f, cy - r * 0.25f)
                    close()
                }
                drawPath(northNeedle, Color(0xFFEF4444))
            }

            rotate(qiblaBearing - smoothAzimuth, pivot = center) {
                val qCol = if (aligned) Color(0xFF34D399) else Color(0xFFD4AF37)
                drawLine(
                    color = qCol.copy(alpha = 0.28f),
                    start = Offset(cx, cy - r * 0.18f),
                    end = Offset(cx, cy - r * 0.78f),
                    strokeWidth = r * 0.09f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = qCol,
                    start = Offset(cx, cy - r * 0.18f),
                    end = Offset(cx, cy - r * 0.74f),
                    strokeWidth = r * 0.030f,
                    cap = StrokeCap.Round
                )
                val qHead = Path().apply {
                    moveTo(cx, cy - r * 0.875f)
                    lineTo(cx - r * 0.068f, cy - r * 0.71f)
                    lineTo(cx + r * 0.068f, cy - r * 0.71f)
                    close()
                }
                drawPath(qHead, qCol)

                val kSize = r * 0.175f
                val kLeft = cx - kSize * 0.5f
                val kTop = cy - r * 0.58f
                drawRoundRect(Color(0xFF07080B), Offset(kLeft, kTop), Size(kSize, kSize), CornerRadius(5f, 5f))
                drawRoundRect(qCol, Offset(kLeft, kTop), Size(kSize, kSize), CornerRadius(5f, 5f), Stroke(3f))
                drawRect(Color(0xFFD4AF37), Offset(kLeft + 2.5f, kTop + kSize * 0.27f), Size(kSize - 5f, kSize * 0.17f))
            }

            drawCircle(Color(0xFF0A0F1A), radius = r * 0.145f, center = center)
            drawCircle(ringAccent, radius = r * 0.145f, center = center, style = Stroke(2.2f))
            drawCircle(Color(0xFFF8FAFC), radius = r * 0.036f, center = center)

            val lubber = Path().apply {
                moveTo(cx, cy - r * 0.99f)
                lineTo(cx - r * 0.045f, cy - r * 0.91f)
                lineTo(cx + r * 0.045f, cy - r * 0.91f)
                close()
            }
            drawPath(lubber, Color(0xFFFFFFFF))

            drawArc(
                brush = Brush.linearGradient(
                    listOf(Color(0x26FFFFFF), Color(0x00FFFFFF)),
                    Offset(cx - r * 0.7f, cy - r * 0.85f),
                    Offset(cx + r * 0.25f, cy + r * 0.15f)
                ),
                startAngle = 195f,
                sweepAngle = 125f,
                useCenter = true,
                topLeft = Offset(cx - r * 0.90f, cy - r * 0.90f),
                size = Size(r * 1.80f, r * 1.80f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompassStatPill(
                label = if (settings.isArabic) "زاوية القبلة" else "Qiblah",
                value = "${qiblaBearing.roundToInt()}°",
                color = Color(0xFFFFD54F),
                modifier = Modifier.weight(1f)
            )
            CompassStatPill(
                label = if (settings.isArabic) "اتجاهك" else "Heading",
                value = "${smoothAzimuth.roundToInt()}°",
                color = Color(0xFF38BDF8),
                modifier = Modifier.weight(1f)
            )
            CompassStatPill(
                label = if (settings.isArabic) "إلى الكعبة" else "To Kaaba",
                value = String.format(Locale.US, "%.0f %s", distKm, if (settings.isArabic) "كم" else "km"),
                color = Color(0xFF34D399),
                modifier = Modifier.weight(1f)
            )
        }

        val statusMsg = when {
            !hasSensor -> if (settings.isArabic) "لا يوجد حساس بوصلة • استخدم الزاوية ${qiblaBearing.roundToInt()}°" else "No compass sensor • Align to ${qiblaBearing.roundToInt()}°"
            accuracyLevel <= SensorManager.SENSOR_STATUS_ACCURACY_LOW -> if (settings.isArabic) "اضغط «معايرة» وحرّك الهاتف بشكل رقم 8" else "Tap Calibrate and move phone in a Figure-8"
            aligned -> if (settings.isArabic) "✓ أنت متجه نحو الكعبة المشرفة بدقة" else "✓ Aligned directly toward the Holy Kaaba"
            else -> if (settings.isArabic) "أمسك الهاتف بشكل مسطح ووجّه المؤشر الذهبي للأعلى" else "Hold phone flat and align the golden Kaaba beam to the top mark"
        }
        Text(
            text = statusMsg,
            color = if (aligned) Color(0xFF34D399) else Color(0xFF94A3B8),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CompassStatPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x28000000))
            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 10.5.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
