package com.tenura.app.receipt

import android.content.Context
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.tenura.app.data.ReceiptData
import com.tenura.app.domain.Money
import com.tenura.app.domain.Phone
import com.tenura.app.domain.ReceiptBreakdown
import com.tenura.app.domain.ReceiptSeal
import java.io.File

/**
 * A5 rent receipt PDF matching the in-app ticket design:
 * teal header with logo, amount panel with status badge, perforation, details grid,
 * breakdown table and a round official seal. Always light, because tenants may print it.
 */
object ReceiptPdf {

    private const val W = 420f // A5 in points (1/72")
    private const val H = 595f
    private const val M = 28f  // side margin

    private val TEAL = Color.rgb(0x0E, 0x4A, 0x57)
    private val TEAL_TEXT = Color.rgb(0x0E, 0x53, 0x63)
    private val TEAL_TINT = Color.rgb(0xE2, 0xF0, 0xF1)
    private val BRASS = Color.rgb(0xE9, 0xAE, 0x62)
    private val BRASS_TEXT = Color.rgb(0x9A, 0x5B, 0x12)
    private val INK = Color.rgb(0x13, 0x20, 0x1F)
    private val MUTED = Color.rgb(0x5D, 0x6B, 0x6C)
    private val PANEL = Color.rgb(0xF4, 0xF8, 0xF8)
    private val LINE = Color.rgb(0xE3, 0xEA, 0xEA)
    private val GREEN = Color.rgb(0x1F, 0x7A, 0x50)
    private val GREEN_TINT = Color.rgb(0xE3, 0xF4, 0xEA)
    private val RED = Color.rgb(0xB6, 0x3E, 0x14)
    private val RED_TINT = Color.rgb(0xFD, 0xEB, 0xE4)

    fun write(context: Context, data: ReceiptData): File {
        val fonts = PdfStyle.fonts(context)
        val regular = fonts.regular
        val bold = fonts.bold
        val extraBold = fonts.extraBold
        fun text(color: Int, size: Float, face: Typeface = regular, align: Paint.Align = Paint.Align.LEFT, spacing: Float = 0f) =
            PdfStyle.text(color, size, face, align, spacing)
        fun fill(color: Int) = PdfStyle.fill(color)
        fun stroke(color: Int, width: Float) = PdfStyle.stroke(color, width)

        val contactLayout = PdfStyle.contactLayout(
            data.businessAddress, data.businessPhone, data.businessEmail, data.ownerPan,
            text(Color.rgb(0xDF, 0xEB, 0xEB), 8.5f), W - M - 200f,
        )
        val headerHeight = maxOf(104f, 52f + contactLayout.height + 12f)
        val extraHeight = headerHeight - 104f
        val pageHeight = H + extraHeight

        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(W.toInt(), pageHeight.toInt(), 1).create())
        val c = page.canvas
        val statusColor = if (data.reversed) RED else GREEN
        val statusTint = if (data.reversed) RED_TINT else GREEN_TINT

        // Watermark
        BrandPdf.drawMark(c, W / 2, 360f, 220f, Color.argb(9, 0x0E, 0x53, 0x63))

        // ---------------- Header: teal gradient letterhead, seal, name; document type and number on the right
        val band = fill(TEAL).apply { shader = android.graphics.LinearGradient(0f, 0f, W, headerHeight, TEAL, Color.rgb(0x0A, 0x35, 0x40), android.graphics.Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, W, headerHeight, band)
        BrandPdf.drawMark(c, W - 52f, 78f, 150f, Color.argb(18, 0xE9, 0xAE, 0x62))
        BrandPdf.drawSeal(c, M + 25f, 46f, 52f)
        c.drawText(fit(data.businessName, text(Color.WHITE, 16f, extraBold), W - M - 200f), M + 60f, 44f, text(Color.WHITE, 16f, extraBold))
        c.save()
        c.translate(M + 60f, 52f)
        contactLayout.draw(c)
        c.restore()
        c.drawText("RENT RECEIPT", W - M, 34f, text(BRASS, 9f, bold, Paint.Align.RIGHT, 0.04f))
        val noPaint = text(Color.WHITE, 11f, bold, Paint.Align.RIGHT)
        c.drawText(fit(data.receiptNo, noPaint, 130f), W - M, 51f, noPaint)
        PdfStyle.drawDate(c, "Payment date", data.date, W - M, 68f, fonts)
        c.drawRect(0f, headerHeight, W, headerHeight + 3f, fill(BRASS))

        // ---------------- Amount panel: label, big amount, words, status stamp
        var y = 126f + extraHeight
        val panel = RectF(M, y, W - M, y + 100f)
        c.drawRoundRect(panel, 16f, 16f, fill(PANEL))
        c.drawRoundRect(panel, 16f, 16f, stroke(LINE, 1f))
        c.drawRoundRect(RectF(M, y + 18f, M + 4f, y + 82f), 2f, 2f, fill(BRASS))
        c.drawText(if (data.reversed) "AMOUNT (REVERSED)" else "AMOUNT RECEIVED", M + 18f, y + 26f, text(MUTED, 8f, bold, spacing = 0.1f))
        val amountPaint = text(TEAL_TEXT, 30f, extraBold)
        amountPaint.isStrikeThruText = data.reversed
        c.drawText(Money.format(data.amount), M + 18f, y + 62f, amountPaint)
        val words = text(MUTED, 8.5f, Typeface.create(regular, Typeface.ITALIC))
        c.drawText(fit(data.amountInWords, words, W - 2 * M - 130f), M + 18f, y + 82f, words)
        val badge = ReceiptSeal.status(data.reversed, data.balanceDue)
        val badgePaint = text(statusColor, 11f, extraBold, Paint.Align.CENTER, 0.12f)
        val bw = badgePaint.measureText(badge) + 26f
        val bx = W - M - 18f - bw
        c.drawRoundRect(RectF(bx, y + 38f, bx + bw, y + 62f), 12f, 12f, fill(statusTint))
        c.drawRoundRect(RectF(bx, y + 38f, bx + bw, y + 62f), 12f, 12f, stroke(statusColor, 1.2f))
        c.drawText(badge, bx + bw / 2, y + 54f, badgePaint)
        c.drawText(data.mode.label, bx + bw / 2, y + 78f, text(MUTED, 8f, align = Paint.Align.CENTER))

        // ---------------- Perforation
        y = 246f
        val dash = stroke(LINE, 1.4f).apply { pathEffect = DashPathEffect(floatArrayOf(6f, 5f), 0f) }
        c.drawLine(M, y, W - M, y, dash)
        c.drawCircle(0f, y, 10f, fill(TEAL_TINT))
        c.drawCircle(W, y, 10f, fill(TEAL_TINT))

        // ---------------- Details grid (2 columns)
        val cells = buildList {
            add("Received from" to data.tenantName)
            add("Mobile" to Phone.display(data.tenantPhone))
            add("Property" to data.propertyName)
            add("Unit" to data.unitLabel + " · " + data.unitType)
            add("For the period" to data.periodLabel)
            add("Paid via" to data.mode.label)
            if (data.reference.isNotBlank()) add("Reference" to data.reference)
            if (data.note.isNotBlank()) add("Note" to data.note)
        }
        val colW = (W - 2 * M) / 2
        y = 270f
        val label = text(MUTED, 8f)
        val value = text(INK, 10.5f, bold)
        cells.chunked(2).forEach { row ->
            row.forEachIndexed { i, (k, v) ->
                val x = M + i * colW
                c.drawText(k, x, y, label)
                c.drawText(fit(v, value, colW - 10f), x, y + 14f, value)
            }
            c.drawLine(M, y + 22f, W - M, y + 22f, stroke(LINE, 0.6f))
            y += 32f
        }

        // ---------------- Breakdown table
        y += 4f
        val rows = ReceiptBreakdown.rows(data.periodLabel, data.amount, data.rentPart, data.maintenancePart)
            .map { (label, amount) -> label to Money.format(amount) }
        val rowH = 20f
        val table = RectF(M, y, W - M, y + rows.size * rowH + 24f)
        c.drawRoundRect(table, 10f, 10f, stroke(LINE, 1f))
        var ry = y
        rows.forEach { (k, v) ->
            c.drawText(k, M + 12f, ry + 14f, text(MUTED, 9.5f))
            c.drawText(v, W - M - 12f, ry + 14f, text(INK, 10f, bold, Paint.Align.RIGHT))
            ry += rowH
            c.drawLine(M, ry, W - M, ry, stroke(LINE, 1f))
        }
        c.save()
        val clip = Path().apply { addRoundRect(table, 10f, 10f, Path.Direction.CW) }
        c.clipPath(clip)
        c.drawRect(M, ry, W - M, table.bottom, fill(TEAL_TINT))
        c.restore()
        c.drawText("Total received", M + 12f, ry + 16f, text(TEAL_TEXT, 10.5f, bold))
        c.drawText(Money.format(data.amount), W - M - 12f, ry + 16f, text(TEAL_TEXT, 12f, extraBold, Paint.Align.RIGHT))
        if (data.balanceDue > 0) {
            c.drawText("Balance still due", M + 12f, table.bottom + 16f, text(RED, 10.5f, bold))
            c.drawText(Money.format(data.balanceDue), W - M - 12f, table.bottom + 16f, text(RED, 12f, extraBold, Paint.Align.RIGHT))
        }

        // ---------------- Seal + signature (anchored near the bottom)
        val sealY = pageHeight - 72f
        val sealX = M + 40f
        c.save()
        c.rotate(-10f, sealX, sealY)
        c.drawCircle(sealX, sealY, 36f, stroke(statusColor, 2f))
        c.drawCircle(sealX, sealY, 31f, stroke(Color.argb(150, Color.red(statusColor), Color.green(statusColor), Color.blue(statusColor)), 0.8f))
        c.drawText(ReceiptSeal.initials(data.businessName), sealX, sealY - 11f, text(statusColor, 7.5f, bold, Paint.Align.CENTER, 0.07f))
        c.drawText(badge, sealX, sealY + 5f, text(statusColor, if (badge.length > 4) 10f else 15f, extraBold, Paint.Align.CENTER))
        c.drawText(ReceiptSeal.dateStamp(data.date.dayOfMonth, data.date.monthValue, data.date.year), sealX, sealY + 18f, text(statusColor, 7f, bold, Paint.Align.CENTER))
        c.restore()

        val forPaint = text(TEAL_TEXT, 10.5f, bold, Paint.Align.RIGHT)
        c.drawText(fit("for " + data.businessName, forPaint, 200f), W - M, sealY - 16f, forPaint)
        c.drawLine(W - M - 150f, sealY + 8f, W - M, sealY + 8f, stroke(BRASS, 1f))
        c.drawText("Authorised signatory", W - M, sealY + 21f, text(MUTED, 8.5f, align = Paint.Align.RIGHT))

        c.drawText("Thank you for your payment", W / 2, pageHeight - 22f, text(INK, 9.5f, bold, Paint.Align.CENTER))
        c.drawText("Computer-generated receipt · no signature required", W / 2, pageHeight - 10f, text(MUTED, 7.5f, align = Paint.Align.CENTER))

        document.finishPage(page)
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "Receipt-" + data.receiptNo.replace("/", "-") + ".pdf")
        file.outputStream().use { document.writeTo(it) }
        document.close()
        return file
    }

    /** Shortens [text] with an ellipsis so it fits in [maxWidth]. */
    private fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }

}
