package com.makmirza.addon.renderers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.makmirza.addon.ui.WeatherAnimKind
import com.makmirza.addon.ui.classifyWeatherAnim
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object WeatherMotionOverlayRenderer {
    fun renderFrames(
        wmoCode: Int,
        isDay: Boolean,
        widthPx: Int = 220,
        heightPx: Int = 110
    ): List<Bitmap> {
        val w = widthPx.coerceIn(180, 480)
        val h = heightPx.coerceIn(90, 240)
        val kind = classifyWeatherAnim(wmoCode, isDay)
        return List(4) { frame -> renderSingleFrame(kind, frame, w, h) }
    }

    private fun renderSingleFrame(kind: WeatherAnimKind, frame: Int, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val phase = frame / 4f
        val sc = (w / 640f).coerceAtLeast(0.32f)

        when (kind) {
            WeatherAnimKind.RAIN, WeatherAnimKind.STORM -> {
                val isStorm = kind == WeatherAnimKind.STORM
                drawClouds(canvas, w, h, phase, if (isStorm) 0x5C1E293B else 0x4864748B)
                val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xD8BAE6FD.toInt()
                    strokeCap = Paint.Cap.ROUND
                }
                val splashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (2.0f * sc).coerceAtLeast(1.1f)
                    color = 0x887DD3FC.toInt()
                }
                val count = if (isStorm) 44 else 32
                val slant = if (isStorm) 0.24f else 0.16f
                for (i in 0 until count) {
                    val baseX = ((i * 37 + 11) % 100) / 100f
                    val baseY = ((i * 53 + 19) % 100) / 100f
                    val yProg = (baseY + phase) % 1.0f
                    val xProg = (baseX - yProg * slant + 2.0f) % 1.0f
                    val x = xProg * w
                    val y = yProg * h
                    val len = (if (i % 2 == 0) 36f else 24f) * sc
                    dropPaint.strokeWidth = ((if (i % 3 == 0) 3.8f else 2.5f) * sc).coerceAtLeast(1.2f)
                    dropPaint.alpha = if (i % 2 == 0) 225 else 165
                    canvas.drawLine(x, y, x - len * slant, y + len, dropPaint)
                    if (yProg > 0.80f && i % 4 == 0) {
                        canvas.drawCircle(x, h * 0.94f, (6f + (yProg - 0.80f) * 32f) * sc, splashPaint)
                    }
                }
                if (isStorm && frame == 2) {
                    canvas.drawColor(0x2EE0F2FE)
                    val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = (5.0f * sc).coerceAtLeast(1.8f)
                        strokeCap = Paint.Cap.ROUND
                        color = 0xEEFFFFFF.toInt()
                    }
                    val bolt = Path().apply {
                        moveTo(w * 0.62f, h * 0.06f)
                        lineTo(w * 0.56f, h * 0.28f)
                        lineTo(w * 0.61f, h * 0.31f)
                        lineTo(w * 0.54f, h * 0.56f)
                    }
                    canvas.drawPath(bolt, boltPaint)
                }
            }

            WeatherAnimKind.SNOW -> {
                drawClouds(canvas, w, h, phase, 0x3E94A3B8)
                val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 38) {
                    val baseX = ((i * 29 + 13) % 100) / 100f
                    val baseY = ((i * 47 + 7) % 100) / 100f
                    val yProg = (baseY + phase) % 1.0f
                    val sway = sin((phase * 2.0 * PI) + i).toFloat() * 0.03f
                    val x = ((baseX + sway + 1f) % 1f) * w
                    val y = yProg * h
                    val r = ((if (i % 3 == 0) 7.2f else 4.8f) * sc).coerceAtLeast(2.0f)
                    flakePaint.shader = RadialGradient(x, y, r * 1.6f, 0xF5FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
                    canvas.drawCircle(x, y, r * 1.6f, flakePaint)
                }
            }

            WeatherAnimKind.CLOUDY_FOG -> {
                drawClouds(canvas, w, h, phase, 0x58CBD5E1)
            }

            WeatherAnimKind.PARTLY_CLOUDY -> {
                drawSunShimmer(canvas, w, h, phase, 0.60f, sc)
                drawClouds(canvas, w, h, phase, 0x4CE2E8F0)
            }

            WeatherAnimKind.CLEAR_DAY -> {
                drawSunShimmer(canvas, w, h, phase, 1.0f, sc)
            }

            WeatherAnimKind.CLEAR_NIGHT -> {
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 26) {
                    val x = (((i * 41 + 9) % 94) + 3) / 100f * w
                    val y = (((i * 23 + 5) % 68) + 4) / 100f * h
                    val bright = ((i + frame) % 4 == 0)
                    starPaint.color = Color.argb(if (bright) 230 else 95, 224, 242, 254)
                    val sr = ((if (bright) 3.8f else 2.2f) * sc).coerceAtLeast(1.1f)
                    canvas.drawCircle(x, y, sr, starPaint)
                }
                if (frame in 1..2) {
                    val p = if (frame == 1) 0.25f else 0.65f
                    val sx = w * (0.82f - p * 0.36f)
                    val sy = h * (0.10f + p * 0.20f)
                    val dx = 64f * sc
                    val dy = -22f * sc
                    val meteorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        strokeWidth = (3.4f * sc).coerceAtLeast(1.4f)
                        strokeCap = Paint.Cap.ROUND
                        shader = LinearGradient(sx, sy, sx + dx, sy + dy, 0xEEFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
                    }
                    canvas.drawLine(sx, sy, sx + dx, sy + dy, meteorPaint)
                }
            }
        }
        return bmp
    }

    private fun drawClouds(canvas: Canvas, w: Int, h: Int, phase: Float, argb: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 5) {
            val cx = (((i * 0.24f + phase * 0.25f) % 1.0f) * (w * 1.3f)) - w * 0.15f
            val cy = h * (0.14f + (i % 2) * 0.14f)
            val r = w * (0.15f + (i % 3) * 0.03f)
            paint.shader = RadialGradient(cx, cy, r, argb, 0x00000000, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, r, paint)
            paint.shader = RadialGradient(cx + r * 0.55f, cy + r * 0.1f, r * 0.78f, argb, 0x00000000, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx + r * 0.55f, cy + r * 0.1f, r * 0.78f, paint)
        }
    }

    private fun drawSunShimmer(canvas: Canvas, w: Int, h: Int, phase: Float, intensity: Float, sc: Float) {
        val ox = w * 0.88f
        val oy = h * 0.10f
        val pulse = 0.85f + 0.15f * sin(phase * 2.0 * PI).toFloat()
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                ox, oy, w * 0.54f,
                Color.argb((90 * intensity * pulse).toInt(), 253, 224, 71),
                0x00000000,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(ox, oy, w * 0.54f, glow)
        val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = (24f * sc).coerceAtLeast(6f)
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 4) {
            val angle = (128f + i * 14f + sin(phase * 2.0 * PI + i).toFloat() * 4f) * (PI.toFloat() / 180f)
            val ex = ox + cos(angle) * (w * 0.65f)
            val ey = oy + sin(angle) * (w * 0.65f)
            val a = (36 * intensity * (0.7f + 0.3f * ((i + (phase * 4).toInt()) % 2))).toInt()
            rayPaint.shader = LinearGradient(ox, oy, ex, ey, Color.argb(a, 255, 243, 176), 0x00000000, Shader.TileMode.CLAMP)
            canvas.drawLine(ox, oy, ex, ey, rayPaint)
        }
    }
}
