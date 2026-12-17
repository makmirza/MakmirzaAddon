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
import com.makmirza.addon.data.ZikrItem

object TasbeehBitmapRenderer {
    fun render(
        zikr: ZikrItem,
        isArabic: Boolean,
        glassOpacity: Float = 0.66f,
        sizePx: Int = 440
    ): Bitmap {
        val s = sizePx.coerceIn(260, 560)
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        fun glassColor(rgb: Int, factor: Float): Int {
            val a = (factor.coerceIn(0.30f, 0.90f) * 255f).toInt()
            return Color.argb(a, Color.red(rgb), Color.green(rgb), Color.blue(rgb))
        }

        val target = zikr.target.coerceAtLeast(1)
        val progress = ((zikr.sessionCount % target).toFloat() / target.toFloat()).let {
            if (zikr.sessionCount > 0 && zikr.sessionCount % target == 0) 1f else it
        }
        val activeColor = if (progress >= 1f) 0xFF34D399.toInt() else 0xFFD4AF37.toInt()

        val bgRect = RectF(2f, 2f, s - 2f, s - 2f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, s.toFloat(), s.toFloat(),
                intArrayOf(
                    glassColor(0x192844, glassOpacity),
                    glassColor(0x0C1426, glassOpacity + 0.06f),
                    glassColor(0x050912, glassOpacity + 0.12f)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val glossRect = RectF(4f, 4f, s - 4f, s * 0.45f)
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, s * 0.45f, 0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            shader = LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), 0x7AFFFFFF, activeColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(bgRect, 44f, 44f, bgPaint)
        canvas.drawRoundRect(glossRect, 42f, 42f, glossPaint)
        canvas.drawRoundRect(bgRect, 44f, 44f, borderPaint)

        val cx = s * 0.5f

        // Top badge pill
        val badgeText = if (isArabic) "المسبحة الذكية" else "SMART TASBEEH"
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE699.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.056f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bw = (badgePaint.measureText(badgeText) + s * 0.14f).coerceAtMost(s * 0.84f)
        val bRect = RectF(cx - bw * 0.5f, s * 0.058f, cx + bw * 0.5f, s * 0.152f)
        canvas.drawRoundRect(bRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
        canvas.drawRoundRect(bRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.4f; color = 0x44FFFFFF
        })
        val bFm = badgePaint.fontMetrics
        canvas.drawText(badgeText, cx, bRect.centerY() - (bFm.ascent + bFm.descent) * 0.5f, badgePaint)

        // Glowing Tasbeeh Ring
        val arcCy = s * 0.445f
        val arcR = s * 0.22f
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, arcCy, arcR * 1.40f,
                Color.argb(74, Color.red(activeColor), Color.green(activeColor), Color.blue(activeColor)),
                0x00000000, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, arcCy, arcR * 1.40f, glow)
        canvas.drawCircle(cx, arcCy, arcR - s * 0.022f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x42050811 })

        val arcRect = RectF(cx - arcR, arcCy - arcR, cx + arcR, arcCy + arcR)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = s * 0.036f; color = 0x2EFFFFFF
        }
        val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = s * 0.036f; strokeCap = Paint.Cap.ROUND; color = activeColor
        }
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)
        canvas.drawArc(arcRect, -90f, 360f * progress, false, progPaint)

        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.145f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, 0xAA000000.toInt())
        }
        val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.056f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(zikr.sessionCount.toString(), cx, arcCy + s * 0.032f, countPaint)
        canvas.drawText("/ $target", cx, arcCy + s * 0.105f, targetPaint)

        // Active Zikr Name & Tap-for-OLED hint
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.068f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f, 0f, 1f, 0xAA000000.toInt())
        }
        val label = zikr.shortTitleAr.let { if (it.length > 22) it.take(21) + "…" else it }
        canvas.drawText(label, cx, s * 0.775f, titlePaint)

        val footRect = RectF(s * 0.14f, s * 0.822f, s * 0.86f, s * 0.928f)
        canvas.drawRoundRect(footRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26D4AF37 })
        canvas.drawRoundRect(footRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.4f; color = 0x52D4AF37
        })
        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE699.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.052f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val hFm = hintPaint.fontMetrics
        val hint = if (isArabic) "اضغط للعدّ (شاشة سوداء)" else "Tap for OLED Ring"
        canvas.drawText(hint, cx, footRect.centerY() - (hFm.ascent + hFm.descent) * 0.5f, hintPaint)

        return bmp
    }
}
