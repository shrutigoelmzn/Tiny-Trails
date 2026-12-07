package com.example.feature.certificate

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/**
 * Renders a high-resolution, print-ready PNG Bitmap of a Tiny Trails Milestone Certificate
 * so parents can share or print an authentic diploma image rather than plain text.
 */
object CertificateBitmapRenderer {

    private const val WIDTH = 1600
    private const val HEIGHT = 1120

    fun render(
        recipient: String,
        cert: MilestoneCertificate,
        dateIssued: String
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Warm ivory parchment background with soft golden center glow
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH / 2f,
                HEIGHT * 0.45f,
                WIDTH * 0.65f,
                Color.parseColor("#FFFFFBF0"),
                Color.parseColor("#FFFDF4DC"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // 2. Outer gold certificate frame
        val outerRect = RectF(36f, 36f, WIDTH - 36f, HEIGHT - 36f)
        val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
            shader = LinearGradient(
                0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
                intArrayOf(
                    Color.parseColor("#FFFFD700"),
                    Color.parseColor("#FFFFA000"),
                    Color.parseColor("#FFFFE082"),
                    Color.parseColor("#FFFFB300")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outerRect, 44f, 44f, outerBorderPaint)

        // 3. Inner ornamental double border
        val innerRect = RectF(74f, 74f, WIDTH - 74f, HEIGHT - 74f)
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#B0E0C068")
        }
        canvas.drawRoundRect(innerRect, 30f, 30f, innerBorderPaint)

        val innerAccentRect = RectF(88f, 88f, WIDTH - 88f, HEIGHT - 88f)
        val innerAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#70D4AF37")
        }
        canvas.drawRoundRect(innerAccentRect, 24f, 24f, innerAccentPaint)

        // Corner gold ornaments
        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFB300")
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("✦", 122f, 136f, cornerPaint)
        canvas.drawText("✦", WIDTH - 122f, 136f, cornerPaint)
        canvas.drawText("✦", 122f, HEIGHT - 108f, cornerPaint)
        canvas.drawText("✦", WIDTH - 122f, HEIGHT - 108f, cornerPaint)

        val centerX = WIDTH / 2f

        // 4. Decorative header stars
        val starsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFB300")
            textSize = 44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.25f
        }
        canvas.drawText("★ ★ ★ ★ ★", centerX, 178f, starsPaint)

        // 5. Main Heading: CERTIFICATE OF ACHIEVEMENT
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF795548")
            textSize = 52f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            letterSpacing = 0.10f
        }
        canvas.drawText("CERTIFICATE OF ACHIEVEMENT", centerX, 252f, headerPaint)

        // 6. Subtitle
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF8D6E63")
            textSize = 28f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(cert.subtitle, centerX, 300f, subtitlePaint)

        // 7. "THIS IS PROUDLY PRESENTED TO"
        val presentedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF9E9E9E")
            textSize = 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("THIS IS PROUDLY PRESENTED TO", centerX, 388f, presentedPaint)

        // 8. Recipient Name (auto-sized for long names)
        val cleanRecipient = recipient.trim().ifBlank { "Little Explorer" }
        val nameTextSize = when {
            cleanRecipient.length > 20 -> 64f
            cleanRecipient.length > 14 -> 76f
            else -> 90f
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF1B5E20")
            textSize = nameTextSize
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(cleanRecipient, centerX, 492f, namePaint)

        // Golden underline under recipient name
        val underlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFD54F")
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
        }
        val halfLineWidth = (namePaint.measureText(cleanRecipient) * 0.58f).coerceIn(220f, 520f)
        canvas.drawLine(centerX - halfLineWidth, 520f, centerX + halfLineWidth, 520f, underlinePaint)

        // 9. Honor Title
        val honorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF0D47A1")
            textSize = 52f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(cert.title, centerX, 608f, honorPaint)

        // 10. Wrapped Description
        val descTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF424242")
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val descWidth = WIDTH - 320
        val descLayout = StaticLayout.Builder
            .obtain(cert.description, 0, cert.description.length, descTextPaint, descWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.0f)
            .setMaxLines(3)
            .build()

        canvas.save()
        canvas.translate(160f, 646f)
        descLayout.draw(canvas)
        canvas.restore()

        // 11. Footer: Date Issued (Left) | 3D Gold Seal (Center) | Academy Signature (Right)
        val footerY = 892f
        val footerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF757575")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF212121")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Left: Date Issued
        footerLabelPaint.textAlign = Paint.Align.LEFT
        footerValuePaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Date Issued:", 156f, footerY, footerLabelPaint)
        canvas.drawText(dateIssued, 156f, footerY + 40f, footerValuePaint)
        canvas.drawLine(156f, footerY + 56f, 470f, footerY + 56f, innerBorderPaint)

        // Right: Certified By
        val signatureValuePaint = Paint(footerValuePaint).apply {
            color = Color.parseColor("#FF1565C0")
            textAlign = Paint.Align.RIGHT
        }
        footerLabelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Certified By:", WIDTH - 156f, footerY, footerLabelPaint)
        canvas.drawText("Tiny Trails Academy ✨", WIDTH - 156f, footerY + 40f, signatureValuePaint)
        canvas.drawLine(WIDTH - 520f, footerY + 56f, WIDTH - 156f, footerY + 56f, innerBorderPaint)

        // Center: Official 3D Gold Ribbon Seal
        val sealCenterY = 900f
        val sealRadius = 92f

        // Ribbon tails behind seal
        val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFF8F00")
            style = Paint.Style.FILL
        }
        val leftRibbon = android.graphics.Path().apply {
            moveTo(centerX - 48f, sealCenterY + 56f)
            lineTo(centerX - 78f, sealCenterY + 148f)
            lineTo(centerX - 38f, sealCenterY + 128f)
            lineTo(centerX - 10f, sealCenterY + 148f)
            lineTo(centerX - 4f, sealCenterY + 62f)
            close()
        }
        val rightRibbon = android.graphics.Path().apply {
            moveTo(centerX + 48f, sealCenterY + 56f)
            lineTo(centerX + 78f, sealCenterY + 148f)
            lineTo(centerX + 38f, sealCenterY + 128f)
            lineTo(centerX + 10f, sealCenterY + 148f)
            lineTo(centerX + 4f, sealCenterY + 62f)
            close()
        }
        canvas.drawPath(leftRibbon, ribbonPaint)
        canvas.drawPath(rightRibbon, ribbonPaint)

        // Gold medallion circle
        val sealFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                centerX - 20f,
                sealCenterY - 20f,
                sealRadius * 1.2f,
                Color.parseColor("#FFFFF3C4"),
                Color.parseColor("#FFFFB300"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(centerX, sealCenterY, sealRadius, sealFillPaint)

        val sealStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.parseColor("#FFFF8F00")
        }
        canvas.drawCircle(centerX, sealCenterY, sealRadius, sealStrokePaint)
        canvas.drawCircle(centerX, sealCenterY, sealRadius - 12f, innerBorderPaint)

        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 62f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(cert.badgeEmoji, centerX, sealCenterY + 10f, emojiPaint)

        val sealAwardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF4E342E")
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("AWARD", centerX, sealCenterY + 54f, sealAwardPaint)

        return bitmap
    }
}
