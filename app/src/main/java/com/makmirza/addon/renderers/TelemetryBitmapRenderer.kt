package com.makmirza.addon.renderers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.makmirza.addon.engines.DeviceTelemetry
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

object TelemetryBitmapRenderer {
    fun render(
        t: DeviceTelemetry,
        isArabic: Boolean,
        glassOpacity: Float = 0.66f,
        widthPx: Int = 880,
        heightPx: Int = 230
    ): Bitmap {
        val w = widthPx.coerceIn(580, 960)
        val h = heightPx.coerceIn(170, 260)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        fun glassColor(rgb: Int, factor: Float): Int {
            val a = (factor.coerceIn(0.30f, 0.90f) * 255f).toInt()
            return Color.argb(a, Color.red(rgb), Color.green(rgb), Color.blue(rgb))
        }

        val bgRect = RectF(2f, 2f, w - 2f, h - 2f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    glassColor(0x18253E, glassOpacity),
                    glassColor(0x0B1324, glassOpacity + 0.06f),
                    glassColor(0x050912, glassOpacity + 0.12f)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0x7AFFFFFF, 0x55D4AF37, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(bgRect, 34f, 34f, bgPaint)
        canvas.drawRoundRect(bgRect, 34f, 34f, borderPaint)

        val battColor = when {
            t.batteryPct <= 20 -> 0xFFEF4444.toInt()
            t.isCharging -> 0xFF34D399.toInt()
            else -> 0xFFD4AF37.toInt()
        }
        val tempColor = when {
            t.batteryTempC >= 41f -> 0xFFEF4444.toInt()
            t.batteryTempC >= 36f -> 0xFFF59E0B.toInt()
            else -> 0xFF38BDF8.toInt()
        }

        data class GaugeSpec(val label: String, val value: String, val frac: Float, val accent: Int)
        val gauges = listOf(
            GaugeSpec(
                label = if (isArabic) "البطارية" else "BATTERY",
                value = "${t.batteryPct}%" + if (t.isCharging) "⚡" else "",
                frac = t.batteryPct / 100f,
                accent = battColor
            ),
            GaugeSpec(
                label = if (isArabic) "الحرارة" else "TEMP",
                value = String.format(Locale.US, "%.0f°C", t.batteryTempC),
                frac = ((t.batteryTempC - 15f) / 35f).coerceIn(0.05f, 1f),
                accent = tempColor
            ),
            GaugeSpec(
                label = if (isArabic) "التخزين" else "STORAGE",
                value = "${t.storageFreePct}%",
                frac = t.storageFreePct / 100f,
                accent = 0xFF34D399.toInt()
            ),
            GaugeSpec(
                label = if (isArabic) "الذاكرة" else "RAM FREE",
                value = "${t.ramAvailPct}%",
                frac = t.ramAvailPct / 100f,
                accent = 0xFF818CF8.toInt()
            )
        )

        val colW = w / 4f
        val cy = h * 0.48f
        val r = minOf(colW * 0.36f, h * 0.35f)

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textAlign = Paint.Align.CENTER
            textSize = h * 0.105f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            textSize = h * 0.145f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f, 0f, 1f, 0xAA000000.toInt())
        }

        gauges.forEachIndexed { idx, g ->
            val cx = colW * idx + colW * 0.5f

            // Brushed steel bezel ring
            val bezel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.11f
                shader = SweepGradient(
                    cx, cy,
                    intArrayOf(0xFF475569.toInt(), 0xFFE2E8F0.toInt(), 0xFF334155.toInt(), 0xFFCBD5E1.toInt(), 0xFF475569.toInt()),
                    null
                )
            }
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC060912.toInt() })
            canvas.drawCircle(cx, cy, r, bezel)

            // 240-degree Swiss instrument arc (150° to 390°)
            val arcR = r * 0.80f
            val arcRect = RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
            val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = r * 0.14f; strokeCap = Paint.Cap.ROUND; color = 0x2AFFFFFF
            }
            val prog = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = r * 0.14f; strokeCap = Paint.Cap.ROUND; color = g.accent
            }
            canvas.drawArc(arcRect, 150f, 240f, false, track)
            canvas.drawArc(arcRect, 150f, 240f * g.frac.coerceIn(0.04f, 1f), false, prog)

            // Mini tick marks + needle tip dot
            val needleDeg = 150.0 + 240.0 * g.frac.coerceIn(0f, 1f)
            val rad = Math.toRadians(needleDeg)
            val dotX = cx + arcR * cos(rad).toFloat()
            val dotY = cy + arcR * sin(rad).toFloat()
            canvas.drawCircle(dotX, dotY, r * 0.08f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })

            val vFm = valPaint.fontMetrics
            canvas.drawText(g.value, cx, cy - (vFm.ascent + vFm.descent) * 0.42f, valPaint)
            canvas.drawText(g.label, cx, h * 0.94f, lblPaint)
        }

        return bmp
    }
}
