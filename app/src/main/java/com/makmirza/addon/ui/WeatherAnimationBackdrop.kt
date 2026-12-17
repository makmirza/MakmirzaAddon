package com.makmirza.addon.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class WeatherAnimKind {
    CLEAR_DAY, CLEAR_NIGHT, PARTLY_CLOUDY, CLOUDY_FOG, RAIN, STORM, SNOW
}

fun classifyWeatherAnim(wmoCode: Int, isDay: Boolean): WeatherAnimKind = when {
    wmoCode in listOf(95, 96, 99) -> WeatherAnimKind.STORM
    wmoCode in 71..77 || wmoCode in 85..86 -> WeatherAnimKind.SNOW
    wmoCode in 51..67 || wmoCode in 80..82 -> WeatherAnimKind.RAIN
    wmoCode in listOf(3, 45, 48) -> WeatherAnimKind.CLOUDY_FOG
    wmoCode in listOf(1, 2) -> WeatherAnimKind.PARTLY_CLOUDY
    isDay -> WeatherAnimKind.CLEAR_DAY
    else -> WeatherAnimKind.CLEAR_NIGHT
}

private data class ParticleSeed(
    val xFrac: Float,
    val yFrac: Float,
    val speed: Float,
    val scale: Float,
    val phase: Float
)

@Composable
fun WeatherAnimationBackdrop(
    wmoCode: Int,
    isDay: Boolean,
    modifier: Modifier = Modifier
) {
    val kind = remember(wmoCode, isDay) { classifyWeatherAnim(wmoCode, isDay) }

    val seeds = remember {
        List(72) { i ->
            val h1 = ((i * 37 + 17) % 100) / 100f
            val h2 = ((i * 61 + 29) % 100) / 100f
            val h3 = 0.65f + ((i * 19 + 7) % 100) / 110f
            val h4 = 0.55f + ((i * 23 + 11) % 100) / 100f
            val h5 = ((i * 43 + 5) % 360) * (PI.toFloat() / 180f)
            ParticleSeed(h1, h2, h3, h4, h5)
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (startNs == 0L) startNs = frameNs
                timeSec = (frameNs - startNs) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (kind) {
            WeatherAnimKind.RAIN, WeatherAnimKind.STORM -> {
                val isStorm = kind == WeatherAnimKind.STORM

                // Drifting storm cloud canopy at top
                drawDriftingClouds(
                    w = w,
                    h = h,
                    t = timeSec * (if (isStorm) 1.55f else 1.1f),
                    cloudColor = if (isStorm) Color(0x5A1E293B) else Color(0x45475569),
                    count = 7
                )

                // Periodic lightning flash + jagged bolt during storms
                if (isStorm) {
                    val cycle = timeSec % 4.6f
                    val flashAlpha = when {
                        cycle in 0.0f..0.11f -> 0.34f
                        cycle in 0.16f..0.24f -> 0.22f
                        else -> 0f
                    }
                    if (flashAlpha > 0f) {
                        drawRect(Color(0xFFE0F2FE).copy(alpha = flashAlpha))
                        val bx = w * (0.28f + 0.44f * ((timeSec.toInt() * 31 % 10) / 10f))
                        val bolt = Path().apply {
                            moveTo(bx, h * 0.05f)
                            lineTo(bx - w * 0.06f, h * 0.22f)
                            lineTo(bx + w * 0.02f, h * 0.24f)
                            lineTo(bx - w * 0.05f, h * 0.43f)
                        }
                        drawPath(bolt, Color(0xFFF8FAFC).copy(alpha = 0.85f), style = Stroke(width = 4.5f, cap = StrokeCap.Round))
                    }
                }

                // Prominent two-layer diagonal rain streaks + ground splash ripples
                val count = if (isStorm) 72 else 54
                val baseSpeed = if (isStorm) 1.15f else 0.88f
                val slant = if (isStorm) 0.22f else 0.15f
                for (i in 0 until count) {
                    val s = seeds[i]
                    val yProg = (s.yFrac + timeSec * baseSpeed * s.speed) % 1.0f
                    val xProg = (s.xFrac - yProg * slant + 2.0f) % 1.0f
                    val x = xProg * w
                    val y = yProg * h
                    val len = (24f + 26f * s.scale) * (if (isStorm) 1.2f else 1f)
                    val dx = -len * slant
                    val alpha = (0.38f + 0.44f * s.scale).coerceIn(0.3f, 0.86f)
                    val strokeW = if (i % 3 == 0) 3.4f else 2.1f
                    drawLine(
                        color = Color(0xFFBAE6FD).copy(alpha = alpha),
                        start = Offset(x, y),
                        end = Offset(x + dx, y + len),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    if (yProg > 0.91f && i % 3 == 0) {
                        val sp = (yProg - 0.91f) / 0.09f
                        drawCircle(
                            color = Color(0xFF7DD3FC).copy(alpha = (1f - sp) * 0.45f),
                            radius = 3f + sp * 14f,
                            center = Offset(x, h * 0.96f),
                            style = Stroke(width = 1.6f)
                        )
                    }
                }
            }

            WeatherAnimKind.SNOW -> {
                drawDriftingClouds(w, h, timeSec * 0.65f, Color(0x3B94A3B8), count = 5)
                for (i in 0 until 62) {
                    val s = seeds[i]
                    val yProg = (s.yFrac + timeSec * 0.14f * s.speed) % 1.0f
                    val sway = sin(timeSec * (1.2f + s.speed * 0.7f) + s.phase) * 0.035f
                    val x = ((s.xFrac + sway + 1.0f) % 1.0f) * w
                    val y = yProg * h
                    val r = 2.6f + s.scale * 5.2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xF2FFFFFF), Color(0x66E0F2FE), Color.Transparent),
                            center = Offset(x, y),
                            radius = r * 1.8f
                        ),
                        radius = r * 1.8f,
                        center = Offset(x, y)
                    )
                }
            }

            WeatherAnimKind.CLOUDY_FOG -> {
                drawDriftingClouds(w, h, timeSec * 0.95f, Color(0x4FCBD5E1), count = 9)
                drawDriftingClouds(w, h * 0.65f, timeSec * 0.55f + 4f, Color(0x3394A3B8), count = 6)
            }

            WeatherAnimKind.PARTLY_CLOUDY -> {
                if (isDay) {
                    drawSunbeams(w, h, timeSec, intensity = 0.65f)
                } else {
                    drawStarrySky(w, h, timeSec, seeds, count = 34)
                }
                drawDriftingClouds(w, h * 0.68f, timeSec * 0.85f, if (isDay) Color(0x45E2E8F0) else Color(0x38475569), count = 6)
            }

            WeatherAnimKind.CLEAR_DAY -> {
                drawSunbeams(w, h, timeSec, intensity = 1.0f)
                // Gently rising warm sunlight dust motes
                for (i in 0 until 26) {
                    val s = seeds[i]
                    val y = ((s.yFrac - timeSec * 0.045f * s.speed) % 1.0f + 1.0f) % 1.0f * h
                    val x = ((s.xFrac + sin(timeSec * 0.7f + s.phase) * 0.02f + 1.0f) % 1.0f) * w
                    val alpha = 0.20f + 0.25f * ((sin(timeSec * 2.1f + s.phase) + 1f) * 0.5f)
                    drawCircle(Color(0xFFFFE699).copy(alpha = alpha), radius = 2.2f + s.scale * 2.4f, center = Offset(x, y))
                }
            }

            WeatherAnimKind.CLEAR_NIGHT -> {
                drawStarrySky(w, h, timeSec, seeds, count = 52)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDriftingClouds(
    w: Float,
    h: Float,
    t: Float,
    cloudColor: Color,
    count: Int
) {
    for (i in 0 until count) {
        val lane = (i % 4) / 4f
        val speed = 0.032f + (i % 3) * 0.014f
        val span = w * 1.45f
        val cx = ((i * 0.23f + t * speed) % 1.0f) * span - w * 0.22f
        val cy = h * (0.09f + lane * 0.16f)
        val r = w * (0.14f + (i % 3) * 0.045f)

        val puffs = listOf(
            Triple(cx - r * 0.55f, cy + r * 0.10f, r * 0.72f),
            Triple(cx, cy - r * 0.06f, r * 0.96f),
            Triple(cx + r * 0.58f, cy + r * 0.12f, r * 0.76f)
        )
        puffs.forEach { (px, py, pr) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cloudColor, cloudColor.copy(alpha = cloudColor.alpha * 0.35f), Color.Transparent),
                    center = Offset(px, py),
                    radius = pr
                ),
                radius = pr,
                center = Offset(px, py)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSunbeams(
    w: Float,
    h: Float,
    t: Float,
    intensity: Float
) {
    val origin = Offset(w * 0.88f, h * 0.04f)
    val glowPulse = 0.88f + 0.12f * sin(t * 1.1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x66FDE047).copy(alpha = 0.38f * intensity * glowPulse),
                Color(0x2AF59E0B).copy(alpha = 0.16f * intensity),
                Color.Transparent
            ),
            center = origin,
            radius = w * 0.72f
        ),
        radius = w * 0.72f,
        center = origin
    )
    for (i in 0 until 6) {
        val baseAngle = (118f + i * 11f + sin(t * 0.45f + i) * 3.5f) * (PI.toFloat() / 180f)
        val rayLen = h * 0.78f
        val end = Offset(origin.x + cos(baseAngle) * rayLen, origin.y + sin(baseAngle) * rayLen)
        val rayAlpha = (0.09f + 0.06f * ((sin(t * 1.2f + i * 1.1f) + 1f) * 0.5f)) * intensity
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFF3B0).copy(alpha = rayAlpha), Color.Transparent),
                start = origin,
                end = end
            ),
            start = origin,
            end = end,
            strokeWidth = 34f + (i % 2) * 18f,
            cap = StrokeCap.Round
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStarrySky(
    w: Float,
    h: Float,
    t: Float,
    seeds: List<ParticleSeed>,
    count: Int
) {
    for (i in 0 until count) {
        val s = seeds[i]
        val x = s.xFrac * w
        val y = s.yFrac * h * 0.62f
        val twinkle = 0.25f + 0.75f * ((sin(t * (1.5f + s.speed * 1.8f) + s.phase) + 1f) * 0.5f)
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = twinkle * 0.78f),
            radius = 1.4f + s.scale * 2.0f,
            center = Offset(x, y)
        )
    }
    // Occasional shooting star across upper sky
    val meteorCycle = t % 6.5f
    if (meteorCycle in 0.0f..0.75f) {
        val p = meteorCycle / 0.75f
        val sx = w * (0.85f - p * 0.55f)
        val sy = h * (0.07f + p * 0.22f)
        val ex = sx + w * 0.10f
        val ey = sy - h * 0.04f
        val fade = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFFFFF).copy(alpha = 0.85f * fade), Color.Transparent),
                start = Offset(sx, sy),
                end = Offset(ex, ey)
            ),
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }
}
