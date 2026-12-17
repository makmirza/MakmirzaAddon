package com.makmirza.addon.renderers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.makmirza.addon.data.WisdomEntry

object ThuluthWisdomRenderer {
    fun renderCalligraphy(
        context: Context,
        entry: WisdomEntry,
        isArabic: Boolean,
        widthPx: Int = 820,
        heightPx: Int = 270
    ): Bitmap {
        val w = widthPx.coerceIn(520, 920)
        val h = heightPx.coerceIn(190, 320)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Decorative subtle gold hairline dividers top & bottom
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2f
            shader = LinearGradient(
                w * 0.12f, 0f, w * 0.88f, 0f,
                intArrayOf(0x00D4AF37, 0x99D4AF37.toInt(), 0x00D4AF37),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(w * 0.14f, 14f, w * 0.86f, 14f, rulePaint)
        canvas.drawLine(w * 0.22f, h - 42f, w * 0.78f, h - 42f, rulePaint)

        // Auto-fit Arabic Thuluth calligraphy using StaticLayout
        val contentW = (w * 0.90f).toInt()
        val maxTextH = h - 78
        var fontSize = when {
            entry.textAr.length > 68 -> 42f
            entry.textAr.length > 44 -> 50f
            else -> 58f
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFF4D2.toInt()
            typeface = ThuluthFontLoader.get(context)
            textSize = fontSize
            setShadowLayer(6f, 0f, 2.5f, 0xCC000000.toInt())
        }

        var layout = buildLayout(entry.textAr, textPaint, contentW)
        while ((layout.height > maxTextH || layout.lineCount > 3) && fontSize > 28f) {
            fontSize -= 3f
            textPaint.textSize = fontSize
            layout = buildLayout(entry.textAr, textPaint, contentW)
        }

        val startX = (w - contentW) * 0.5f
        val startY = 20f + ((maxTextH - layout.height).coerceAtLeast(0) * 0.5f)
        canvas.save()
        canvas.translate(startX, startY)
        layout.draw(canvas)
        canvas.restore()

        // Source attribution footer
        val srcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textAlign = Paint.Align.CENTER
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f, 0f, 1f, 0xAA000000.toInt())
        }
        val sourceLine = if (isArabic) entry.sourceAr else "${entry.sourceAr}  •  ${entry.sourceEn}"
        canvas.drawText(sourceLine, w * 0.5f, h - 12f, srcPaint)

        return bmp
    }

    private fun buildLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(2f, 1.08f)
            .setIncludePad(false)
            .build()
}
