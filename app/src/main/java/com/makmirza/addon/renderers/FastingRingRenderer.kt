package com.makmirza.addon.renderers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

object FastingRingRenderer {
    fun renderRing(progress: Float, isFasting: Boolean, sizePx: Int = 340): Bitmap {
        val s = sizePx.coerceIn(220, 420)
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.42f

        val ringColor = when {
            !isFasting -> 0xFF38BDF8.toInt()
            progress >= 1f -> 0xFF34D399.toInt()
            else -> 0xFFD4AF37.toInt()
        }

        // Subtle ambient glow
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.18f,
                Color.argb(60, Color.red(ringColor), Color.green(ringColor), Color.blue(ringColor)),
                0x00000000,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r * 1.18f, glow)
        canvas.drawCircle(cx, cy, r * 0.90f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38050811 })

        // 24 subtle horology dial ticks
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2f
            color = 0x44FFFFFF
        }
        for (i in 0 until 24) {
            val rad = Math.toRadians(i * 15.0 - 90.0)
            val outer = r * 0.86f
            val inner = if (i % 6 == 0) r * 0.76f else r * 0.81f
            canvas.drawLine(
                cx + inner * cos(rad).toFloat(), cy + inner * sin(rad).toFloat(),
                cx + outer * cos(rad).toFloat(), cy + outer * sin(rad).toFloat(),
                tickPaint
            )
        }

        val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.055f
            color = 0x2BFFFFFF
        }
        val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.055f
            strokeCap = Paint.Cap.ROUND
            color = ringColor
        }
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)
        if (isFasting) {
            canvas.drawArc(arcRect, -90f, 360f * progress.coerceIn(0.02f, 1f), false, progPaint)
        }
        return bmp
    }
}
