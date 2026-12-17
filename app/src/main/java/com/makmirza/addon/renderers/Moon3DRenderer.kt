package com.makmirza.addon.renderers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Moon3DRenderer {

    private data class Mare(val nx: Float, val ny: Float, val rx: Float, val ry: Float, val rot: Float, val alpha: Int)
    private data class Crater(val nx: Float, val ny: Float, val nr: Float, val brightRays: Boolean = false)

    // Real selenographic maria (dark lunar basalt plains)
    private val lunarMaria = listOf(
        Mare(-0.36f, -0.10f, 0.34f, 0.44f, -14f, 115), // Oceanus Procellarum
        Mare(-0.18f, -0.34f, 0.28f, 0.23f, 8f, 128),   // Mare Imbrium
        Mare(0.22f, -0.26f, 0.20f, 0.18f, -12f, 122),  // Mare Serenitatis
        Mare(0.32f, 0.04f, 0.24f, 0.21f, 18f, 132),    // Mare Tranquillitatis
        Mare(0.46f, 0.24f, 0.16f, 0.13f, -10f, 118),   // Mare Fecunditatis
        Mare(0.62f, -0.16f, 0.12f, 0.10f, 5f, 138),    // Mare Crisium
        Mare(-0.14f, 0.26f, 0.22f, 0.15f, -6f, 108),   // Mare Nubium
        Mare(-0.40f, 0.34f, 0.13f, 0.11f, 12f, 105),   // Mare Humorum
        Mare(-0.04f, -0.58f, 0.26f, 0.09f, 4f, 95)     // Mare Frigoris
    )

    // Prominent lunar impact craters
    private val lunarCraters = listOf(
        Crater(-0.14f, 0.62f, 0.075f, brightRays = true),  // Tycho (southern rays)
        Crater(-0.26f, -0.06f, 0.068f, brightRays = true), // Copernicus
        Crater(-0.48f, -0.02f, 0.046f),                    // Kepler
        Crater(0.18f, 0.34f, 0.056f),                      // Theophilus
        Crater(-0.08f, -0.62f, 0.048f),                    // Plato
        Crater(0.38f, -0.44f, 0.042f),                     // Posidonius
        Crater(0.08f, 0.08f, 0.045f),                      // Ptolemaeus
        Crater(-0.32f, 0.44f, 0.040f),                     // Gassendi
        Crater(0.28f, 0.52f, 0.050f),                      // Clavius edge
        Crater(-0.56f, -0.34f, 0.042f)                     // Aristarchus
    )

    fun drawMoon(canvas: Canvas, cx: Float, cy: Float, r: Float, phaseFraction: Double) {
        if (r <= 2f) return
        val illum = ((1.0 - cos(phaseFraction * 2.0 * PI)) * 0.5).toFloat().coerceIn(0f, 1f)

        // 1. Subtle atmospheric moon glow scaled by illumination
        if (illum > 0.06f) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, r * 1.65f,
                    intArrayOf(
                        Color.argb((78 * illum).toInt(), 216, 232, 255),
                        Color.argb((26 * illum).toInt(), 148, 196, 255),
                        0x00000000
                    ),
                    floatArrayOf(0.52f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, r * 1.65f, haloPaint)
        }

        val moonCircle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }

        // 2. Dimmed Gray Earthshine Hemisphere (Real Moon Surface Always Visible)
        canvas.save()
        canvas.clipPath(moonCircle)

        val dimSphere = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.14f, cy - r * 0.14f, r * 1.15f,
                intArrayOf(0xFF566070.toInt(), 0xFF394252.toInt(), 0xFF1F2633.toInt()),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, dimSphere)
        drawSurfaceDetails(canvas, cx, cy, r, sunlit = false)

        // 3. Bright Sunlit Phase Region with Exact Astronomical Terminator
        val waxing = phaseFraction < 0.5
        val termFactor = cos(phaseFraction * 2.0 * PI).toFloat()

        if (illum > 0.015f) {
            val litPath = buildLitPhasePath(cx, cy, r, waxing, termFactor)
            canvas.save()
            canvas.clipPath(litPath)

            val sunBiasX = if (waxing) cx + r * 0.24f else cx - r * 0.24f
            val brightSphere = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    sunBiasX, cy - r * 0.18f, r * 1.32f,
                    intArrayOf(0xFFFFFDF7.toInt(), 0xFFE9EDF3.toInt(), 0xFFC5CDD8.toInt(), 0xFF8C97A8.toInt()),
                    floatArrayOf(0f, 0.45f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, r, brightSphere)
            drawSurfaceDetails(canvas, cx, cy, r, sunlit = true)
            canvas.restore()

            // Soft 3D terminator penumbra blend between sunlit & dim gray sides
            if (illum in 0.04f..0.96f) {
                val termPath = Path()
                val steps = 40
                for (i in 0..steps) {
                    val theta = -PI / 2.0 + (PI * i / steps)
                    val x = if (waxing) cx + r * termFactor * cos(theta).toFloat()
                            else cx - r * termFactor * cos(theta).toFloat()
                    val y = cy + r * sin(theta).toFloat()
                    if (i == 0) termPath.moveTo(x, y) else termPath.lineTo(x, y)
                }
                val termFeather = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.12f
                    color = 0x3D131926
                }
                canvas.drawPath(termPath, termFeather)
            }
        }

        // 4. 3D Spherical Limb Darkening & Crisp Rim
        val limbShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(0x00000000, 0x00000000, 0x48050811, 0x8A03050A.toInt()),
                floatArrayOf(0f, 0.68f, 0.90f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, limbShadow)
        canvas.restore()

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, r * 0.018f)
            color = 0x4DFFFFFF
        }
        canvas.drawCircle(cx, cy, r - rimPaint.strokeWidth * 0.5f, rimPaint)
    }

    private fun drawSurfaceDetails(canvas: Canvas, cx: Float, cy: Float, r: Float, sunlit: Boolean) {
        val marePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val mareRgb = if (sunlit) Color.rgb(104, 114, 130) else Color.rgb(22, 28, 38)

        for (m in lunarMaria) {
            val mx = cx + m.nx * r
            val my = cy + m.ny * r
            val rx = m.rx * r
            val ry = m.ry * r
            val a = if (sunlit) m.alpha else (m.alpha * 0.65f).toInt()
            marePaint.shader = RadialGradient(
                mx, my, maxOf(rx, ry),
                intArrayOf(
                    Color.argb(a, Color.red(mareRgb), Color.green(mareRgb), Color.blue(mareRgb)),
                    Color.argb((a * 0.6f).toInt(), Color.red(mareRgb), Color.green(mareRgb), Color.blue(mareRgb)),
                    0x00000000
                ),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.save()
            canvas.rotate(m.rot, mx, my)
            canvas.drawOval(RectF(mx - rx, my - ry, mx + rx, my + ry), marePaint)
            canvas.restore()
        }

        // Subtle bright ejecta rays from Tycho & Copernicus on sunlit side
        if (sunlit && r >= 22f) {
            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                color = 0x38FFFFFF
                strokeWidth = maxOf(1f, r * 0.014f)
            }
            for (c in lunarCraters) {
                if (!c.brightRays) continue
                val x = cx + c.nx * r
                val y = cy + c.ny * r
                for (k in 0 until 7) {
                    val ang = Math.toRadians(k * 51.0 + 18.0)
                    val len = r * (0.28f + (k % 3) * 0.08f)
                    canvas.drawLine(
                        x + cos(ang).toFloat() * (c.nr * r),
                        y + sin(ang).toFloat() * (c.nr * r),
                        x + cos(ang).toFloat() * len,
                        y + sin(ang).toFloat() * len,
                        rayPaint
                    )
                }
            }
        }

        // 3D Shaded Craters (Dark recessed floor + lit opposite rim)
        val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (sunlit) 0x52525E70 else 0x40121822
        }
        val rimHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = if (sunlit) 0x7AFFFFFF else 0x2E94A3B8
        }
        val rimShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = if (sunlit) 0x58334155 else 0x450B1018
        }

        for (c in lunarCraters) {
            val x = cx + c.nx * r
            val y = cy + c.ny * r
            val cr = c.nr * r
            canvas.drawCircle(x, y, cr, floorPaint)
            rimHighlight.strokeWidth = maxOf(0.8f, cr * 0.24f)
            rimShadow.strokeWidth = maxOf(0.8f, cr * 0.24f)
            val oval = RectF(x - cr, y - cr, x + cr, y + cr)
            canvas.drawArc(oval, 35f, 155f, false, rimHighlight)
            canvas.drawArc(oval, 215f, 155f, false, rimShadow)
        }
    }

    private fun buildLitPhasePath(cx: Float, cy: Float, r: Float, waxing: Boolean, termFactor: Float): Path {
        val litPath = Path()
        val steps = 44
        for (i in 0..steps) {
            val theta = -PI / 2.0 + (PI * i / steps)
            val x = if (waxing) cx + r * cos(theta).toFloat() else cx - r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) litPath.moveTo(x, y) else litPath.lineTo(x, y)
        }
        for (i in steps downTo 0) {
            val theta = -PI / 2.0 + (PI * i / steps)
            val x = if (waxing) cx + r * termFactor * cos(theta).toFloat() else cx - r * termFactor * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            litPath.lineTo(x, y)
        }
        litPath.close()
        return litPath
    }
}
