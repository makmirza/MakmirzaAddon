package com.makmirza.addon.renderers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.makmirza.addon.engines.HijriDateEngine
import java.time.LocalDate
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

object WatchBitmapRenderer {
    fun render(
        context: Context,
        sizePx: Int = 540,
        accentColor: Int = 0xFFD93829.toInt(),
        hijriDayOffset: Int = 0,
        showHijriWindow: Boolean = true,
        glassOpacity: Float = 0.72f,
        drawHands: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
        bezelStyleId: Int = 0,
        dialStyleId: Int = 0
    ): Bitmap {
        val safeSize = sizePx.coerceIn(240, 720)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bezel = WatchBezelStyle.fromId(bezelStyleId)
        val dial = WatchDialStyle.fromId(dialStyleId)

        val cx = safeSize * 0.5f
        val cy = safeSize * 0.5f
        val r = safeSize * 0.47f

        fun withAlpha(argb: Int, factor: Float): Int {
            val a = (factor.coerceIn(0.28f, 0.98f) * 255f).toInt()
            return Color.argb(a, Color.red(argb), Color.green(argb), Color.blue(argb))
        }

        // 1. Classical Metallic Bezel + Custom Luxury Dial
        val bezelColors = IntArray(bezel.sweepColors.size) { i ->
            withAlpha(bezel.sweepColors[i], glassOpacity + 0.22f)
        }
        val bezelOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = SweepGradient(cx, cy, bezelColors, null)
        }
        val bezelInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                withAlpha(0x0A0C10, glassOpacity + 0.14f),
                withAlpha(bezel.sweepColors[1], glassOpacity + 0.08f),
                Shader.TileMode.CLAMP
            )
        }
        val dialAlpha = if (dial.isLightDial) (glassOpacity + 0.20f).coerceAtLeast(0.84f) else glassOpacity
        val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx, cy - r * 0.12f, r * 0.95f,
                intArrayOf(
                    withAlpha(dial.centerColor, dialAlpha),
                    withAlpha(dial.midColor, dialAlpha + 0.06f),
                    withAlpha(dial.edgeColor, dialAlpha + 0.12f)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val glassRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1.5f, r * 0.012f)
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                0x88FFFFFF.toInt(), withAlpha(bezel.sweepColors[1], 0.45f), Shader.TileMode.CLAMP
            )
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = if (dial.isLightDial) 0x558A6218 else 0x45D4AF37
            strokeWidth = maxOf(1f, r * 0.008f)
        }

        canvas.drawCircle(cx, cy, r, bezelOuterPaint)
        canvas.drawCircle(cx, cy, r * 0.935f, bezelInnerPaint)
        canvas.drawCircle(cx, cy, r * 0.905f, dialPaint)
        canvas.drawCircle(cx, cy, r * 0.992f, glassRimPaint)
        canvas.drawCircle(cx, cy, r * 0.855f, ringPaint)
        canvas.drawCircle(cx, cy, r * 0.64f, ringPaint)

        // 2. 60-minute precision track
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 60) {
            val ang = Math.toRadians(i * 6.0 - 90.0)
            val major = (i % 5 == 0)
            val outer = r * 0.888f
            val inner = if (major) r * 0.835f else r * 0.856f
            tickPaint.strokeWidth = if (major) maxOf(1.5f, r * 0.014f) else maxOf(1f, r * 0.008f)
            tickPaint.color = if (major) dial.majorTickColor else dial.minorTickColor
            val cosA = cos(ang).toFloat()
            val sinA = sin(ang).toFloat()
            canvas.drawLine(cx + inner * cosA, cy + inner * sinA, cx + outer * cosA, cy + outer * sinA, tickPaint)
        }

        // 3. Faceted metallic hour batons (automatically darkened on Champagne Ivory dial)
        val batonLightColor = when {
            dial.isLightDial -> 0xFF334155.toInt()
            bezel == WatchBezelStyle.YELLOW_GOLD -> 0xFFFFE699.toInt()
            bezel == WatchBezelStyle.ROSE_GOLD -> 0xFFF7C9B6.toInt()
            else -> 0xFFF3F5F8.toInt()
        }
        val batonDarkColor = when {
            dial.isLightDial -> 0xFF0F172A.toInt()
            bezel == WatchBezelStyle.YELLOW_GOLD -> 0xFFA67C1E.toInt()
            bezel == WatchBezelStyle.ROSE_GOLD -> 0xFFA36250.toInt()
            else -> 0xFF8A94A3.toInt()
        }
        val batonLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = batonLightColor }
        val batonDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = batonDarkColor }
        val lumePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = if (dial.isLightDial) 0xFFD4AF37.toInt() else 0xFFE6FFF5.toInt()
        }

        fun drawBaton(x: Float, topY: Float, halfW: Float, length: Float, withLume: Boolean) {
            canvas.drawRect(x - halfW, topY, x, topY + length, batonLight)
            canvas.drawRect(x, topY, x + halfW, topY + length, batonDark)
            if (withLume) {
                lumePaint.strokeWidth = maxOf(1.5f, halfW * 0.55f)
                canvas.drawLine(x, topY + length * 0.18f, x, topY + length * 0.82f, lumePaint)
            }
        }

        for (i in 0 until 12) {
            if (i == 3) continue
            if (i == 9 && showHijriWindow) continue
            canvas.save()
            canvas.rotate(i * 30f, cx, cy)
            when (i) {
                0 -> {
                    drawBaton(cx - r * 0.036f, cy - r * 0.815f, r * 0.025f, r * 0.165f, true)
                    drawBaton(cx + r * 0.036f, cy - r * 0.815f, r * 0.025f, r * 0.165f, true)
                }
                6, 9 -> drawBaton(cx, cy - r * 0.815f, r * 0.034f, r * 0.155f, true)
                else -> drawBaton(cx, cy - r * 0.815f, r * 0.024f, r * 0.130f, false)
            }
            canvas.restore()
        }

        // 4. Diamond emblem, brand & auto-fit Arabic day calligraphy at 6 o'clock
        val crest = Path().apply {
            val emY = cy - r * 0.45f
            val emS = r * 0.034f
            moveTo(cx, emY - emS)
            lineTo(cx + emS * 0.8f, emY)
            lineTo(cx, emY + emS)
            lineTo(cx - emS * 0.8f, emY)
            close()
        }
        canvas.drawPath(crest, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dial.accentTextColor })

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dial.primaryTextColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = r * 0.092f
        }
        canvas.drawText("MAKMIRZA", cx, cy - r * 0.30f, brandPaint)

        val today = LocalDate.now()
        val hijri = HijriDateEngine.gregorianToHijri(today, hijriDayOffset)
        val thuluthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dial.accentTextColor
            textAlign = Paint.Align.CENTER
            typeface = ThuluthFontLoader.get(context)
            textSize = r * 0.285f
            if (!dial.isLightDial) {
                setShadowLayer(5f, 0f, 2f, 0xCC000000.toInt())
            } else {
                setShadowLayer(2f, 0f, 1f, 0x33000000)
            }
        }
        val maxDayWidth = r * 1.12f
        val measuredW = thuluthPaint.measureText(hijri.dayNameAr)
        if (measuredW > maxDayWidth && measuredW > 0f) {
            thuluthPaint.textSize = (thuluthPaint.textSize * (maxDayWidth / measuredW)).coerceAtLeast(r * 0.175f)
        }
        val tFm = thuluthPaint.fontMetrics
        val thuluthBaseline = (cy + r * 0.44f) - (tFm.ascent + tFm.descent) * 0.48f
        canvas.drawText(hijri.dayNameAr, cx, thuluthBaseline, thuluthPaint)

        // 5. Twin Recessed Date Apertures (3 o'clock Gregorian + 9 o'clock Hijri)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val dw = r * 0.22f
        val dh = r * 0.17f
        val dateBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dial.dateBoxBgColor }
        val dateText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = r * 0.122f
        }

        val gregX = cx + r * 0.57f
        val gregRect = RectF(gregX - dw * 0.5f, cy - dh * 0.5f, gregX + dw * 0.5f, cy + dh * 0.5f)
        val gregBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = if (dial.isLightDial) 0xFF8A6218.toInt() else 0xCCB4BCC8.toInt()
            strokeWidth = maxOf(1.2f, r * 0.011f)
        }
        canvas.drawRoundRect(gregRect, r * 0.024f, r * 0.024f, dateBg)
        canvas.drawRoundRect(gregRect, r * 0.024f, r * 0.024f, gregBorder)
        dateText.color = dial.dateBoxTextColor
        val gFm = dateText.fontMetrics
        canvas.drawText(
            cal.get(Calendar.DAY_OF_MONTH).toString(),
            gregRect.centerX(),
            gregRect.centerY() - (gFm.ascent + gFm.descent) * 0.5f,
            dateText
        )

        if (showHijriWindow) {
            val hijriX = cx - r * 0.57f
            val hijriRect = RectF(hijriX - dw * 0.5f, cy - dh * 0.5f, hijriX + dw * 0.5f, cy + dh * 0.5f)
            val hijriBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = dial.dateBoxBorderColor
                strokeWidth = maxOf(1.2f, r * 0.011f)
            }
            canvas.drawRoundRect(hijriRect, r * 0.024f, r * 0.024f, dateBg)
            canvas.drawRoundRect(hijriRect, r * 0.024f, r * 0.024f, hijriBorder)
            dateText.color = 0xFFFFF3D1.toInt()
            val hFm = dateText.fontMetrics
            canvas.drawText(
                HijriDateEngine.toArabicDigits(hijri.day.toString()),
                hijriRect.centerX(),
                hijriRect.centerY() - (hFm.ascent + hFm.descent) * 0.5f,
                dateText
            )
        }

        // 6. Optional static hands
        if (drawHands) {
            val sec = cal.get(Calendar.SECOND).toFloat()
            val min = cal.get(Calendar.MINUTE) + sec / 60f
            val hr = cal.get(Calendar.HOUR) + min / 60f
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }

            fun drawDauphine(angle: Float, len: Float, tail: Float, halfW: Float, lumeEnd: Float, lumeW: Float) {
                val left = Path().apply { moveTo(cx, cy + tail); lineTo(cx - halfW, cy); lineTo(cx, cy - len); close() }
                val right = Path().apply { moveTo(cx, cy + tail); lineTo(cx + halfW, cy); lineTo(cx, cy - len); close() }
                canvas.save(); canvas.translate(r * 0.014f, r * 0.020f); canvas.rotate(angle, cx, cy)
                canvas.drawPath(left, shadowPaint); canvas.drawPath(right, shadowPaint); canvas.restore()
                canvas.save(); canvas.rotate(angle, cx, cy)
                canvas.drawPath(left, batonLight); canvas.drawPath(right, batonDark)
                lumePaint.strokeWidth = maxOf(1.5f, lumeW)
                canvas.drawLine(cx, cy - r * 0.11f, cx, cy - lumeEnd, lumePaint); canvas.restore()
            }
            drawDauphine(hr * 30f, r * 0.53f, r * 0.13f, r * 0.056f, r * 0.44f, r * 0.018f)
            drawDauphine(min * 6f, r * 0.77f, r * 0.16f, r * 0.042f, r * 0.66f, r * 0.014f)
        }

        // 7. Center Pinion Collar & Sapphire Glass Sheen
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        capPaint.color = batonLightColor; canvas.drawCircle(cx, cy, r * 0.044f, capPaint)
        capPaint.color = accentColor; canvas.drawCircle(cx, cy, r * 0.024f, capPaint)

        val crystalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - r * 0.72f, cy - r * 0.88f, cx + r * 0.30f, cy + r * 0.18f,
                if (dial.isLightDial) 0x35FFFFFF else 0x2BFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
            )
        }
        val crystalRect = RectF(cx - r * 0.89f, cy - r * 0.89f, cx + r * 0.89f, cy + r * 0.89f)
        canvas.drawArc(crystalRect, 195f, 125f, true, crystalPaint)

        return bitmap
    }
}
