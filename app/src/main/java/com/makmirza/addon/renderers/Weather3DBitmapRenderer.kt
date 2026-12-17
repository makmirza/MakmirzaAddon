package com.makmirza.addon.renderers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.makmirza.addon.engines.MoonPhaseMath
import com.makmirza.addon.engines.WeatherSnapshot
import java.util.Locale

object Weather3DBitmapRenderer {
    fun render(
        weather: WeatherSnapshot,
        cityName: String,
        isArabic: Boolean,
        glassOpacity: Float = 0.66f,
        widthPx: Int = 820,
        heightPx: Int = 400
    ): Bitmap {
        val w = widthPx.coerceIn(520, 960)
        val h = heightPx.coerceIn(260, 500)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        fun glassColor(rgb: Int, factor: Float): Int {
            val a = (factor.coerceIn(0.30f, 0.90f) * 255f).toInt()
            return Color.argb(a, Color.red(rgb), Color.green(rgb), Color.blue(rgb))
        }

        // 1. Multi-layer 3D Frosted Glass Chassis + Top Reflection
        val bgRect = RectF(2f, 2f, w - 2f, h - 2f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    glassColor(0x182742, glassOpacity),
                    glassColor(0x0D1528, glassOpacity + 0.05f),
                    glassColor(0x060A14, glassOpacity + 0.11f)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val glossRect = RectF(4f, 4f, w - 4f, h * 0.48f)
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.48f, 0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0x80FFFFFF.toInt(), 0x4DD4AF37, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(bgRect, 42f, 42f, bgPaint)
        canvas.drawRoundRect(glossRect, 40f, 40f, glossPaint)
        canvas.drawRoundRect(bgRect, 42f, 42f, borderPaint)

        val leftPad = w * 0.048f
        val pCity = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E8F0.toInt()
            textSize = h * 0.074f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f, 0f, 1f, 0xAA000000.toInt())
        }
        val pTemp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = h * 0.25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(5f, 0f, 2f, 0xAA000000.toInt())
        }
        val pHiLo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = h * 0.072f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val pCond = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (weather.isDay) 0xFFFFD54F.toInt() else 0xFF38BDF8.toInt()
            textSize = h * 0.074f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val moonPhase = MoonPhaseMath.phaseFraction()
        val moonPct = MoonPhaseMath.illuminationPercent()
        val moonTitle = MoonPhaseMath.phaseName(isArabic)
        canvas.drawText("📍 $cityName  •  $moonTitle ($moonPct%)", leftPad, h * 0.145f, pCity)
        canvas.drawText("${weather.tempC}°", leftPad, h * 0.405f, pTemp)
        val tempW = pTemp.measureText("${weather.tempC}°")
        canvas.drawText("  H:${weather.highC}°  L:${weather.lowC}°", leftPad + tempW + 6f, h * 0.39f, pHiLo)

        val condLine = "${weather.conditionText(isArabic)}  •  " +
            if (isArabic) "المحسوسة ${weather.feelsLikeC}°" else "Feels ${weather.feelsLikeC}°"
        canvas.drawText(condLine, leftPad, h * 0.525f, pCond)

        // 2. Hero 3D Celestial Sphere (3D Sun + Mini 3D Moon during Day, Large Photorealistic 3D Moon at Night)
        val orbCx = w * 0.83f
        val orbCy = h * 0.29f
        val orbR = h * 0.195f

        if (weather.isDay) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(orbCx, orbCy, orbR * 2.0f, 0x66FBBF24, 0x00FBBF24, Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(orbCx, orbCy, orbR * 2.0f, glowPaint)
            val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    orbCx - orbR * 0.30f, orbCy - orbR * 0.30f, orbR * 1.35f,
                    intArrayOf(0xFFFFFBEB.toInt(), 0xFFFBBF24.toInt(), 0xFFD97706.toInt()),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(orbCx, orbCy, orbR * 0.90f, sunPaint)
            // Companion 3D Moon globe badge tucked at upper-left of sun
            Moon3DRenderer.drawMoon(canvas, orbCx - orbR * 1.45f, orbCy - orbR * 0.18f, orbR * 0.52f, moonPhase)
        } else {
            Moon3DRenderer.drawMoon(canvas, orbCx, orbCy, orbR, moonPhase)
        }

        if (weather.isCloudy) {
            val baseX = orbCx - orbR * 0.20f
            val baseY = orbCy + orbR * 0.55f
            val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, baseY - 28f, 0f, baseY + 24f, 0xEEFFFFFF.toInt(), 0xCC94A3B8.toInt(), Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(baseX - 24f, baseY + 4f, 21f, cloudPaint)
            canvas.drawCircle(baseX, baseY - 8f, 29f, cloudPaint)
            canvas.drawCircle(baseX + 26f, baseY + 4f, 20f, cloudPaint)
        }

        if (weather.isRainy) {
            val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF38BDF8.toInt()
                strokeWidth = 4f
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0..3) {
                val rx = orbCx - 34f + i * 20f
                val ry = orbCy + orbR * 0.90f
                canvas.drawLine(rx, ry, rx - 7f, ry + 17f, rainPaint)
            }
        }

        // 3. Frosted Telemetry Strip (Humidity, Wind, UV, AQI)
        val pillTop = h * 0.595f
        val pillBottom = h * 0.755f
        val gap = w * 0.015f
        val pillW = (w - leftPad * 2 - gap * 3) / 4f
        val uvText = String.format(Locale.US, "%.0f", weather.uvIndex)
        val pills = listOf(
            Triple("💧", "${weather.humidity}%", 0xFF38BDF8.toInt()),
            Triple("💨", "${weather.windKmh} km/h", 0xFFE2E8F0.toInt()),
            Triple("🔆 UV", uvText, 0xFFFBBF24.toInt()),
            Triple("🍃", weather.aqiLabel(isArabic), weather.aqiColorInt())
        )
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF }
        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = 0x38FFFFFF
        }
        val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = h * 0.062f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        pills.forEachIndexed { idx, (icon, valStr, col) ->
            val l = leftPad + idx * (pillW + gap)
            val r = l + pillW
            val rect = RectF(l, pillTop, r, pillBottom)
            canvas.drawRoundRect(rect, 16f, 16f, pillBg)
            canvas.drawRoundRect(rect, 16f, 16f, pillBorder)
            pillText.color = col
            val fm = pillText.fontMetrics
            canvas.drawText("$icon $valStr", (l + r) * 0.5f, (pillTop + pillBottom) * 0.5f - (fm.ascent + fm.descent) * 0.5f, pillText)
        }

        // 4. Bottom Gold-Tinted Glass Strip (Sunrise • Sunset • Rain Prob)
        val footRect = RectF(leftPad, h * 0.795f, w - leftPad, h * 0.94f)
        val footBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26D4AF37 }
        val footBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = 0x52D4AF37
        }
        canvas.drawRoundRect(footRect, 16f, 16f, footBg)
        canvas.drawRoundRect(footRect, 16f, 16f, footBorder)

        val footText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE082.toInt()
            textAlign = Paint.Align.CENTER
            textSize = h * 0.062f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sunLine = if (isArabic) {
            "🌅 الشروق ${weather.sunrise}   •   🌇 الغروب ${weather.sunset}   •   🌧 ${weather.rainProb}%"
        } else {
            "🌅 Sunrise ${weather.sunrise}   •   🌇 Sunset ${weather.sunset}   •   🌧 ${weather.rainProb}%"
        }
        val fFm = footText.fontMetrics
        canvas.drawText(sunLine, footRect.centerX(), footRect.centerY() - (fFm.ascent + fFm.descent) * 0.5f, footText)

        return bmp
    }
}
