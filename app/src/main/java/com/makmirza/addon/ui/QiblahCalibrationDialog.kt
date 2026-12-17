package com.makmirza.addon.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun QiblahCalibrationDialog(
    isArabic: Boolean,
    onRefreshGps: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) }
    var fieldMicroTesla by remember { mutableFloatStateOf(44f) }
    var vibedHigh by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                fieldMicroTesla = sqrt(x * x + y * y + z * z)
                accuracy = event.accuracy
                if (event.accuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH && !vibedHigh) {
                    vibedHigh = true
                    TasbeehFeedback.trigger(context, TasbeehMilestone.NONE, vibrate = true, sound = false)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, acc: Int) {
                accuracy = acc
                if (acc == SensorManager.SENSOR_STATUS_ACCURACY_HIGH && !vibedHigh) {
                    vibedHigh = true
                    TasbeehFeedback.trigger(context, TasbeehMilestone.NONE, vibrate = true, sound = false)
                }
            }
        }
        if (mag != null) {
            sm.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sm?.unregisterListener(listener)
        }
    }

    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (startNs == 0L) startNs = ns
                phase = ((ns - startNs) / 1_000_000_000f) * 2.2f
            }
        }
    }

    val isHigh = accuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH
    val hasInterference = fieldMicroTesla > 65f || fieldMicroTesla < 22f
    val statusColor = when {
        hasInterference -> Color(0xFFEF4444)
        isHigh -> Color(0xFF34D399)
        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> Color(0xFFFBBF24)
        else -> Color(0xFFEF4444)
    }
    val accLabel = when (accuracy) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> if (isArabic) "دقة البوصلة: عالية ✓" else "Compass Accuracy: High ✓"
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> if (isArabic) "دقة البوصلة: متوسطة" else "Compass Accuracy: Medium"
        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> if (isArabic) "دقة البوصلة: منخفضة" else "Compass Accuracy: Low"
        else -> if (isArabic) "البوصلة تحتاج معايرة" else "Calibration Needed"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1525),
        title = {
            Text(
                text = if (isArabic) "معايرة بوصلة القبلة والموقع" else "Calibrate Qiblah Compass & GPS",
                color = Color(0xFFFFE082),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isArabic) {
                        "حرّك الهاتف في الهواء بشكل رقم ٨ (∞) عدة مرات بعيداً عن المغناطيس والأغطية المعدنية حتى تصبح الدقة عالية."
                    } else {
                        "Move your phone in a smooth Figure-8 (∞) motion away from magnetic cases or mounts until accuracy turns High."
                    },
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center
                )

                // Animated Figure-8 (Infinity) Calibration Guide
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x33050811))
                        .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val rx = size.width * 0.34f
                    val ry = size.height * 0.34f

                    val path = Path()
                    val steps = 90
                    for (i in 0..steps) {
                        val t = (i.toFloat() / steps) * (2.0 * PI).toFloat()
                        val x = cx + rx * sin(t)
                        val y = cy + ry * sin(2f * t)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = Color(0x44CBD5E1),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )

                    val dotX = cx + rx * sin(phase)
                    val dotY = cy + ry * sin(2f * phase)
                    drawCircle(color = statusColor.copy(alpha = 0.32f), radius = 18f, center = Offset(dotX, dotY))
                    drawCircle(color = statusColor, radius = 9f, center = Offset(dotX, dotY))
                }

                // Live Accuracy + Magnetic Field (µT) Pill
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            if (isHigh && !hasInterference) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(accLabel, color = statusColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (isArabic) {
                            String.format(Locale.US, "المجال المغناطيسي: %.0f µT %s", fieldMicroTesla, if (hasInterference) "(تشويش قريب!)" else "(طبيعي)")
                        } else {
                            String.format(Locale.US, "Magnetic Field: %.0f µT %s", fieldMicroTesla, if (hasInterference) "(Interference!)" else "(Normal)")
                        },
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.5.sp
                    )
                }

                Button(
                    onClick = onRefreshGps,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isArabic) "تحديث إحداثيات GPS الآن" else "Refresh GPS Coordinates Now",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (isArabic) "تم" else "Done", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إغلاق" else "Close", color = Color(0xFF94A3B8))
            }
        }
    )
}
