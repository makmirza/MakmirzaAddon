package com.makmirza.addon.renderers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.makmirza.addon.engines.NightSolarSnapshot
import com.makmirza.addon.engines.SolarNightPhase

object NightSolarBitmapRenderer {
    fun render(
        snap: NightSolarSnapshot,
        cityName: String,
        isArabic: Boolean,
        glassOpacity: Float = 0.66f,
        widthPx: Int = 880,
        heightPx: Int = 225
    ): Bitmap {
        val w = widthPx.coerceIn(560, 960)
        val h = heightPx.coerceIn(160, 260)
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
                    glassColor(0x172542, glassOpacity),
                    glassColor(0x0B1325, glassOpacity + 0.05f),
                    glassColor(0x050914, glassOpacity + 0.12f)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val glossRect = RectF(4f, 4f, w - 4f, h * 0.48f)
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.48f, 0x2CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0x7AFFFFFF, 0x55D4AF37, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(bgRect, 34f, 34f, bgPaint)
        canvas.drawRoundRect(glossRect, 32f, 32f, glossPaint)
        canvas.drawRoundRect(bgRect, 34f, 34f, borderPaint)

        val pad = w * 0.036f
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE082.toInt()
            textSize = h * 0.135f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f, 0f, 1f, 0xAA000000.toInt())
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt()
            textAlign = Paint.Align.RIGHT
            textSize = h * 0.115f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("✨ ${snap.activeLabel(isArabic)}", pad, h * 0.25f, headPaint)
        val rightMeta = "$cityName • " + if (isArabic) snap.nightDurationLabelAr else snap.nightDurationLabelEn
        canvas.drawText(rightMeta, w - pad, h * 0.24f, subPaint)

        data class Seg(val lbl: String, val time: String, val active: Boolean, val accent: Int)
        val segs = listOf(
            Seg(if (isArabic) "الضحى" else "Duha", snap.duhaStart, snap.activePhase == SolarNightPhase.DUHA, 0xFFFBBF24.toInt()),
            Seg(if (isArabic) "الزوال" else "Zawal", snap.zawalTime, snap.activePhase == SolarNightPhase.ZAWAL, 0xFFF59E0B.toInt()),
            Seg(if (isArabic) "الثلث ١" else "1st 1/3", snap.firstThirdStart, snap.activePhase == SolarNightPhase.FIRST_THIRD, 0xFF38BDF8.toInt()),
            Seg(if (isArabic) "المنتصف" else "Midnight", snap.midnightTime, snap.activePhase == SolarNightPhase.MIDDLE_NIGHT, 0xFF818CF8.toInt()),
            Seg(if (isArabic) "التهجد" else "Tahajjud", snap.lastThirdStart, snap.activePhase == SolarNightPhase.TAHAJJUD, 0xFF34D399.toInt())
        )

        val top = h * 0.36f
        val bot = h * 0.89f
        val gap = w * 0.012f
        val segW = (w - pad * 2 - gap * 4) / 5f

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = h * 0.125f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = h * 0.165f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f, 0f, 1f, 0xAA000000.toInt())
        }

        segs.forEachIndexed { idx, seg ->
            val l = pad + idx * (segW + gap)
            val r = l + segW
            val rect = RectF(l, top, r, bot)
            val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (seg.active) Color.argb(72, Color.red(seg.accent), Color.green(seg.accent), Color.blue(seg.accent))
                        else 0x26FFFFFF
            }
            val tileBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = if (seg.active) 2.2f else 1.2f
                color = if (seg.active) seg.accent else 0x36FFFFFF
            }
            canvas.drawRoundRect(rect, 20f, 20f, tileBg)
            canvas.drawRoundRect(rect, 20f, 20f, tileBorder)

            lblPaint.color = if (seg.active) seg.accent else 0xFFCBD5E1.toInt()
            timePaint.color = 0xFFFFFFFF.toInt()
            canvas.drawText(seg.lbl, rect.centerX(), top + (bot - top) * 0.39f, lblPaint)
            canvas.drawText(seg.time, rect.centerX(), top + (bot - top) * 0.78f, timePaint)
        }

        return bmp
    }
}
