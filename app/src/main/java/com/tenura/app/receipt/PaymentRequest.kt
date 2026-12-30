package com.tenura.app.receipt

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.tenura.app.R
import com.tenura.app.domain.Money
import java.io.File

/** QR codes, drawn from the raw module grid so they stay sharp at any size. */
object Qr {
    /** One cell per QR module, no quiet zone (callers add their own white border). */
    fun matrix(text: String): BitMatrix = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.CHARACTER_SET to "UTF-8"),
    )

    fun draw(canvas: Canvas, matrix: BitMatrix, left: Float, top: Float, size: Float, color: Int = Color.BLACK) {
        val cell = size / matrix.width
        val paint = Paint().apply { this.color = color; style = Paint.Style.FILL; isAntiAlias = false }
        for (yy in 0 until matrix.height) for (xx in 0 until matrix.width) {
            if (matrix.get(xx, yy)) canvas.drawRect(left + xx * cell, top + yy * cell, left + (xx + 1) * cell + 0.5f, top + (yy + 1) * cell + 0.5f, paint)
        }
    }
}

/**
 * A shareable "Rent payment request" image: amount, tenant/unit and a UPI QR code any UPI app can scan.
 * Sent through WhatsApp, the tenant can scan it from another phone or open it in Google Pay / PhonePe from the gallery.
 */
object PaymentRequestImage {

    private const val W = 1080
    private const val H = 1500

    fun write(
        context: Context,
        upiUri: String,
        upiId: String,
        businessName: String,
        tenantName: String,
        unitLabel: String,
        forLabel: String,
        amountPaise: Long?,
    ): File {
        val regular = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans_regular) }.getOrNull() ?: Typeface.SANS_SERIF
        val bold = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans_extrabold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        fun text(color: Int, size: Float, face: Typeface = regular) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = face; textAlign = Paint.Align.CENTER }

        fun fit(label: String, paint: Paint, maxWidth: Float): Paint {
            val width = paint.measureText(label)
            if (width > maxWidth) paint.textSize *= maxWidth / width
            return paint
        }

        val teal = Color.rgb(0x0E, 0x4A, 0x57)
        val brass = Color.rgb(0xE9, 0xAE, 0x62)
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawColor(Color.rgb(0xF2, 0xF6, 0xF6))
        c.drawRect(0f, 0f, W.toFloat(), 360f, Paint().apply { color = teal })
        c.drawRect(0f, 360f, W.toFloat(), 372f, Paint().apply { color = brass })
        c.drawText(businessName, W / 2f, 120f, fit(businessName, text(Color.WHITE, 54f, bold), W - 120f))
        c.drawText("RENT PAYMENT REQUEST", W / 2f, 190f, text(brass, 34f, bold).apply { letterSpacing = 0.12f })
        val tenantAndUnit = "$tenantName · $unitLabel"
        c.drawText(tenantAndUnit, W / 2f, 260f, fit(tenantAndUnit, text(Color.argb(220, 255, 255, 255), 38f), W - 100f))
        if (forLabel.isNotBlank()) c.drawText(forLabel, W / 2f, 310f, text(Color.argb(180, 255, 255, 255), 32f))

        val card = RectF(90f, 420f, W - 90f, 1330f)
        c.drawRoundRect(card, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawText(if (amountPaise != null) Money.format(amountPaise) else "Enter amount in your UPI app", W / 2f, 540f,
            text(teal, if (amountPaise != null) 96f else 40f, bold))
        val qrSize = 640f
        Qr.draw(c, Qr.matrix(upiUri), (W - qrSize) / 2f, 600f, qrSize)
        c.drawText("Scan with any UPI app", W / 2f, 1300f - 20f, text(Color.rgb(0x5D, 0x6B, 0x6C), 36f))
        c.drawText("UPI ID: $upiId", W / 2f, 1410f, fit("UPI ID: $upiId", text(teal, 40f, bold), W - 100f))
        c.drawText("GPay · PhonePe · Paytm · BHIM · any bank app", W / 2f, 1460f, text(Color.rgb(0x5D, 0x6B, 0x6C), 28f))

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File.createTempFile("Rent-payment-", ".png", dir)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }
}
