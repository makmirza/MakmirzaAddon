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
import com.makmirza.addon.engines.PodDisplayInfo

object PodBitmapRenderer {
    fun render(
        info: PodDisplayInfo,
        isArabic: Boolean,
        accentColor: Int,
        glassOpacity: Float = 0.66f,
        sizePx: Int = 460
    ): Bitmap {
        val s = sizePx.coerceIn(280, 580)
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        fun glassColor(rgb: Int, factor: Float): Int {
            val a = (factor.coerceIn(0.30f, 0.90f) * 255f).toInt()
            return Color.argb(a, Color.red(rgb), Color.green(rgb), Color.blue(rgb))
        }

        val activeColor = if (info.isOngoing) 0xFF34D399.toInt() else accentColor
        val bgRect = RectF(2f, 2f, s - 2f, s - 2f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, s.toFloat(), s.toFloat(),
                intArrayOf(
                    glassColor(0x192844, glassOpacity),
                    glassColor(0x0D1528, glassOpacity + 0.05f),
                    glassColor(0x060A14, glassOpacity + 0.11f)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val glossRect = RectF(4f, 4f, s - 4f, s * 0.45f)
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, s * 0.45f, 0x2CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            shader = LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), 0x78FFFFFF, activeColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(bgRect, 44f, 44f, bgPaint)
        canvas.drawRoundRect(glossRect, 42f, 42f, glossPaint)
        canvas.drawRoundRect(bgRect, 44f, 44f, borderPaint)

        val cx = s * 0.5f

        // Top Frosted Category Pill
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE699.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.056f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val badgeW = (badgeTextPaint.measureText(info.badge) + s * 0.12f).coerceAtMost(s * 0.84f)
        val badgeRect = RectF(cx - badgeW * 0.5f, s * 0.06f, cx + badgeW * 0.5f, s * 0.155f)
        canvas.drawRoundRect(badgeRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
        canvas.drawRoundRect(badgeRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.4f; color = 0x44FFFFFF
        })
        val bFm = badgeTextPaint.fontMetrics
        canvas.drawText(info.badge, cx, badgeRect.centerY() - (bFm.ascent + bFm.descent) * 0.5f, badgeTextPaint)

        // Glowing Radial Glass Ring
        val arcCy = s * 0.435f
        val arcR = s * 0.215f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, arcCy, arcR * 1.38f,
                Color.argb(72, Color.red(activeColor), Color.green(activeColor), Color.blue(activeColor)),
                0x00000000,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, arcCy, arcR * 1.38f, glowPaint)

        val innerDisc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38050811 }
        canvas.drawCircle(cx, arcCy, arcR - s * 0.022f, innerDisc)

        val arcRect = RectF(cx - arcR, arcCy - arcR, cx + arcR, arcCy + arcR)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.036f
            color = 0x2EFFFFFF
        }
        val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.036f
            strokeCap = Paint.Cap.ROUND
            color = activeColor
        }
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)
        canvas.drawArc(arcRect, -90f, 360f * info.progressFraction, false, progPaint)

        val daysPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.145f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, 0xAA000000.toInt())
        }
        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.056f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(info.daysRemaining.toString(), cx, arcCy + s * 0.03f, daysPaint)
        val wks = info.daysRemaining / 7
        val remD = info.daysRemaining % 7
        val subUnit = if (wks > 0) {
            if (isArabic) "${wks}أ • ${remD}ي" else "${wks}w ${remD}d"
        } else {
            if (isArabic) "يوم متبقي" else "DAYS LEFT"
        }
        canvas.drawText(subUnit, cx, arcCy + s * 0.105f, unitPaint)

        // Event Title & Frosted Date Pill Footer
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.068f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f, 0f, 1f, 0xAA000000.toInt())
        }
        val cleanTitle = if (info.title.length > 24) info.title.take(23) + "…" else info.title
        canvas.drawText(cleanTitle, cx, s * 0.765f, titlePaint)

        val datePill = RectF(s * 0.16f, s * 0.815f, s * 0.84f, s * 0.925f)
        canvas.drawRoundRect(datePill, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
        canvas.drawRoundRect(datePill, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.4f; color = 0x3DFFFFFF
        })
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7DD3FC.toInt()
            textAlign = Paint.Align.CENTER
            textSize = s * 0.056f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val dFm = datePaint.fontMetrics
        canvas.drawText("📅 ${info.formattedDate}", cx, datePill.centerY() - (dFm.ascent + dFm.descent) * 0.5f, datePaint)

        return bmp
    }
}
