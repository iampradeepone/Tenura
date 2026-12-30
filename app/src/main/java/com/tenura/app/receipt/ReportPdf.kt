package com.tenura.app.receipt

import com.tenura.app.domain.BusinessProfile
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.tenura.app.R
import com.tenura.app.domain.Periods
import java.io.File
import java.time.LocalDate

/** [pill] draws the value as a coloured status pill ("Paid", "Overdue" …). */
data class PdfColumn(val title: String, val weight: Float, val alignRight: Boolean = false, val pill: Boolean = false)

data class PdfTable(
    val title: String?,
    val columns: List<PdfColumn>,
    val rows: List<List<String>>,
    /** Bold last row on a tinted band, e.g. "Total". */
    val totals: List<String>? = null,
    /** Small status pill shown at the right of the section title (e.g. "Paid" for a statement month). */
    val badge: String? = null,
)

/** The business shown in the header of every PDF. */
data class PdfBusiness(val name: String, val address: String, val phone: String, val email: String = "", val pan: String = "")

/** A large result box under the title, e.g. "Refund to tenant ₹61,500". [good] = green, otherwise red. */
data class PdfHighlight(val label: String, val value: String, val note: String = "", val good: Boolean = true)

/** Colours and fonts shared by every PDF. Always light: PDFs get printed. */
internal object PdfStyle {
    private val whitespace = Regex("\\s+")
    val TEAL = Color.rgb(0x0E, 0x4A, 0x57)
    val TEAL_DEEP = Color.rgb(0x0A, 0x35, 0x40)
    val TEAL_TEXT = Color.rgb(0x0E, 0x53, 0x63)
    val TEAL_TINT = Color.rgb(0xE6, 0xF2, 0xF3)
    val BRASS = Color.rgb(0xE9, 0xAE, 0x62)
    val BRASS_TEXT = Color.rgb(0x9A, 0x5B, 0x12)
    val BRASS_TINT = Color.rgb(0xFB, 0xF0, 0xDF)
    val INK = Color.rgb(0x13, 0x20, 0x1F)
    val MUTED = Color.rgb(0x5D, 0x6B, 0x6C)
    val ZEBRA = Color.rgb(0xF7, 0xFA, 0xFA)
    val LINE = Color.rgb(0xE1, 0xE9, 0xE9)
    val GREEN = Color.rgb(0x1F, 0x7A, 0x50)
    val GREEN_TINT = Color.rgb(0xE3, 0xF4, 0xEA)
    val RED = Color.rgb(0xB6, 0x3E, 0x14)
    val RED_TINT = Color.rgb(0xFD, 0xEB, 0xE4)
    val GREY_TINT = Color.rgb(0xEF, 0xEE, 0xF3)

    class Fonts(val regular: Typeface, val bold: Typeface, val extraBold: Typeface)

    fun fonts(context: Context): Fonts {
        val regular = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans_regular) }.getOrNull() ?: Typeface.SANS_SERIF
        val bold = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val extra = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans_extrabold) }.getOrNull() ?: bold
        return Fonts(regular, bold, extra)
    }

    fun text(color: Int, size: Float, face: Typeface, align: Paint.Align = Paint.Align.LEFT, spacing: Float = 0f) =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.color = color
            textSize = size
            typeface = face
            textAlign = align
            letterSpacing = spacing
            if (Build.VERSION.SDK_INT >= 29) wordSpacing = size * 0.10f
        }
    fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = width }

    fun contactLayout(address: String, phone: String, email: String, pan: String, paint: Paint, width: Float): StaticLayout {
        val lines = BusinessProfile.receiptContactLines(address, phone, email) +
            listOfNotNull(pan.takeIf { it.isNotBlank() }?.let { "Owner PAN: $it" })
        val contact = lines.joinToString("\n")
        return StaticLayout.Builder.obtain(contact, 0, contact.length, TextPaint(paint), width.toInt())
            .setIncludePad(false).build()
    }

    fun drawDate(c: Canvas, label: String, date: LocalDate, right: Float, labelBaseline: Float, f: Fonts) {
        val rightAligned = Paint.Align.RIGHT
        c.drawText(label, right, labelBaseline, text(Color.rgb(0xCD, 0xDF, 0xE0), 8f, f.regular, rightAligned))
        c.drawText(Periods.dateLabel(date), right, labelBaseline + 13f, text(Color.WHITE, 10f, f.bold, rightAligned))
    }

    /** Text and background colours for a status word, so "Overdue" is red and "Paid" green everywhere. */
    fun pillColors(value: String): Pair<Int, Int> {
        val v = value.lowercase()
        return when {
            v.startsWith("paid") || v == "settled" || v.startsWith("cleared") || v == "received" -> GREEN to GREEN_TINT
            v.startsWith("overdue") || v.startsWith("reversed") || v.startsWith("unpaid") || v.startsWith("owes") -> RED to RED_TINT
            v.startsWith("part") || v.startsWith("due") -> BRASS_TEXT to BRASS_TINT
            v.startsWith("advance") -> TEAL_TEXT to TEAL_TINT
            else -> MUTED to GREY_TINT
        }
    }

    fun drawPill(c: Canvas, text: String, x: Float, centerY: Float, f: Fonts, alignRight: Boolean = false, size: Float = 7.5f, maxWidth: Float = Float.MAX_VALUE) {
        if (maxWidth <= 8f) return
        val (fg, bg) = pillColors(text)
        val p = text(fg, size, f.bold, spacing = 0.04f)
        val padding = if (p.measureText(text) + 12f <= maxWidth) 6f else 4f
        val available = maxWidth - 2 * padding
        val measured = p.measureText(text)
        if (measured > available) p.textSize = (size * available / measured).coerceAtLeast(6f)
        val label = fit(text, p, available)
        val w = p.measureText(label) + 2 * padding
        val left = if (alignRight) x - w else x
        c.drawRoundRect(RectF(left, centerY - 7f, left + w, centerY + 7f), 7f, 7f, fill(bg))
        c.drawText(label, left + padding, centerY + p.textSize * 0.36f, p)
    }

    fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end = text.offsetByCodePoints(end, -1)
        }
        if (end == 0 && paint.measureText("…") > maxWidth) return ""
        return text.substring(0, end) + "…"
    }

    fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val clean = text.trim().replace(whitespace, " ")
        if (clean.isEmpty() || maxWidth < 1f) return emptyList()
        if (paint.measureText(clean) <= maxWidth) return listOf(clean)
        val layout = StaticLayout.Builder.obtain(clean, 0, clean.length, TextPaint(paint), maxWidth.toInt()).build()
        return List(layout.lineCount) { i -> clean.substring(layout.getLineStart(i), layout.getLineEnd(i)).trim() }
    }
}

/**
 * A4 document in the app's style: a teal letterhead with the brand seal, a large title, an optional result box,
 * summary tiles, then tables that continue across pages (headings repeat on every page). Status words are drawn
 * as coloured pills. The footer shows "Page x of y". Used for every report, the tenant statement and the deposit
 * settlement.
 */
object ReportPdf {

    private const val W = 595f
    private const val H = 842f
    private const val M = 36f
    private const val ROW = 22f
    private const val FOOTER = 50f

    fun write(
        context: Context,
        fileName: String,
        business: PdfBusiness,
        title: String,
        subtitle: String,
        summary: List<Pair<String, String>>,
        tables: List<PdfTable>,
        footnote: String? = null,
        signatures: List<String> = emptyList(),
        /** Short document type in the letterhead, e.g. "DUES LIST". Defaults to the title. */
        kicker: String = title.substringBefore(" · "),
        highlight: PdfHighlight? = null,
    ): File {
        val fonts = PdfStyle.fonts(context)
        val preparedOn = LocalDate.now()
        // Two passes: the first only counts pages, so the footer can say "Page 2 of 5".
        val dry = Writer(fonts, business, title, kicker, preparedOn, totalPages = null)
        dry.render(subtitle, summary, tables, footnote, signatures, highlight)
        val pages = dry.pageNo
        dry.document.close()

        val writer = Writer(fonts, business, title, kicker, preparedOn, totalPages = pages)
        writer.render(subtitle, summary, tables, footnote, signatures, highlight)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, Sharing.safeName(fileName))
        file.outputStream().use { writer.document.writeTo(it) }
        writer.document.close()
        return file
    }

    private class Writer(
        val f: PdfStyle.Fonts,
        val business: PdfBusiness,
        val title: String,
        val kicker: String,
        val preparedOn: LocalDate,
        val totalPages: Int?,
    ) {
        val document = PdfDocument()
        lateinit var page: PdfDocument.Page
        lateinit var canvas: Canvas
        var y = 0f
        var pageNo = 0

        fun text(color: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT, spacing: Float = 0f) =
            PdfStyle.text(color, size, if (bold) f.bold else f.regular, align, spacing)

        fun render(
            subtitle: String, summary: List<Pair<String, String>>, tables: List<PdfTable>,
            footnote: String?, signatures: List<String>, highlight: PdfHighlight?,
        ) {
            newPage(first = true)
            val c = canvas
            // ---- title block
            val titlePaint = PdfStyle.text(PdfStyle.INK, 21f, f.extraBold)
            PdfStyle.wrap(title, titlePaint, W - 2 * M).take(2).forEach { line -> c.drawText(line, M, y, titlePaint); y += 24f }
            y -= 4f
            if (subtitle.isNotBlank()) {
                PdfStyle.wrap(subtitle, text(PdfStyle.MUTED, 10f), W - 2 * M).take(2).forEach { line ->
                    c.drawText(line, M, y + 12f, text(PdfStyle.MUTED, 10f)); y += 14f
                }
            }
            y += 20f

            highlight?.let { h ->
                val box = RectF(M, y, W - M, y + 64f)
                val (fg, bg) = if (h.good) PdfStyle.GREEN to PdfStyle.GREEN_TINT else PdfStyle.RED to PdfStyle.RED_TINT
                c.drawRoundRect(box, 14f, 14f, PdfStyle.fill(bg))
                c.drawRoundRect(RectF(M, y, M + 5f, y + 64f), 3f, 3f, PdfStyle.fill(fg))
                c.drawText(h.label.uppercase(), M + 20f, y + 22f, text(fg, 8.5f, bold = true, spacing = 0.04f))
                c.drawText(h.value, M + 20f, y + 48f, PdfStyle.text(fg, 22f, f.extraBold))
                if (h.note.isNotBlank()) {
                    val np = text(PdfStyle.MUTED, 9f, align = Paint.Align.RIGHT)
                    c.drawText(PdfStyle.fit(h.note, np, (W - 2 * M) / 2), W - M - 16f, y + 46f, np)
                }
                y += 80f
            }

            if (summary.isNotEmpty()) {
                summary.chunked(4).forEachIndexed { rowIndex, row ->
                    val gap = 10f
                    val tileW = (W - 2 * M - gap * 3) / 4
                    row.forEachIndexed { i, (label, value) ->
                        val x = M + i * (tileW + gap)
                        val rect = RectF(x, y, x + tileW, y + 54f)
                        val lead = rowIndex == 0 && i == 0 && highlight == null
                        if (lead) {
                            c.drawRoundRect(rect, 12f, 12f, PdfStyle.fill(PdfStyle.TEAL))
                        } else {
                            c.drawRoundRect(rect, 12f, 12f, PdfStyle.fill(Color.WHITE))
                            c.drawRoundRect(rect, 12f, 12f, PdfStyle.stroke(PdfStyle.LINE, 1f))
                            c.drawRoundRect(RectF(x + 10f, y + 10f, x + 26f, y + 13f), 1.5f, 1.5f, PdfStyle.fill(PdfStyle.BRASS))
                        }
                        val lp = text(if (lead) Color.argb(200, 255, 255, 255) else PdfStyle.MUTED, 7.5f, bold = true, spacing = 0.035f)
                        c.drawText(PdfStyle.fit(label.uppercase(), lp, tileW - 20f), x + 10f, y + 25f, lp)
                        val vp = PdfStyle.text(if (lead) Color.WHITE else PdfStyle.TEAL_TEXT, 14f, f.extraBold)
                        c.drawText(PdfStyle.fit(value, vp, tileW - 20f), x + 10f, y + 44f, vp)
                    }
                    y += 64f
                }
                y += 8f
            }

            tables.forEach { table(it) }

            footnote?.let { note ->
                ensure(40f)
                val box = PdfStyle.wrap(note, text(PdfStyle.MUTED, 8.5f), W - 2 * M - 24f)
                val h = box.size * 12f + 16f
                ensure(h)
                canvas.drawRoundRect(RectF(M, y - 4f, W - M, y - 4f + h), 10f, 10f, PdfStyle.fill(PdfStyle.ZEBRA))
                box.forEach { line -> canvas.drawText(line, M + 12f, y + 10f, text(PdfStyle.MUTED, 8.5f)); y += 12f }
                y += 20f
            }

            if (signatures.isNotEmpty()) {
                ensure(90f)
                y += 54f
                val slot = (W - 2 * M) / signatures.size
                signatures.forEachIndexed { i, label ->
                    val x = M + i * slot
                    canvas.drawLine(x, y, x + slot - 36f, y, PdfStyle.stroke(PdfStyle.BRASS, 1f))
                    canvas.drawText(PdfStyle.fit(label, text(PdfStyle.MUTED, 9f), slot - 36f), x, y + 14f, text(PdfStyle.MUTED, 9f))
                    canvas.drawText("Signature & date", x, y + 26f, text(PdfStyle.MUTED, 7.5f))
                }
                y += 30f
            }
            finishPage()
        }

        fun newPage(first: Boolean = false) {
            if (pageNo > 0) finishPage()
            pageNo++
            page = document.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), pageNo).create())
            canvas = page.canvas
            val c = canvas
            if (first) {
                // letterhead: deep teal gradient, brand watermark, seal, name and contact; document type on the right
                val businessX = M + 60f
                val metadataWidth = 152f
                val businessWidth = W - M - metadataWidth - 20f - businessX
                val contact = PdfStyle.contactLayout(
                    business.address, business.phone, business.email, business.pan,
                    text(Color.rgb(0xDF, 0xEB, 0xEB), 8.5f), businessWidth,
                )
                val bandHeight = maxOf(100f, 52f + contact.height + 14f)
                val band = PdfStyle.fill(Color.WHITE).apply { shader = LinearGradient(0f, 0f, W, bandHeight, PdfStyle.TEAL, PdfStyle.TEAL_DEEP, Shader.TileMode.CLAMP) }
                c.drawRect(0f, 0f, W, bandHeight, band)
                BrandPdf.drawMark(c, W - 70f, 70f, 190f, Color.argb(16, 0xE9, 0xAE, 0x62))
                BrandPdf.drawSeal(c, M + 24f, 46f, 50f)
                val name = PdfStyle.text(Color.WHITE, 16f, f.extraBold)
                c.drawText(PdfStyle.fit(business.name, name, businessWidth), businessX, 44f, name)
                c.save()
                c.translate(businessX, 52f)
                contact.draw(c)
                c.restore()
                val kp = text(PdfStyle.BRASS, 9f, bold = true, align = Paint.Align.RIGHT, spacing = 0.04f)
                c.drawText(PdfStyle.fit(kicker.uppercase(), kp, metadataWidth), W - M, 36f, kp)
                PdfStyle.drawDate(c, "Prepared on", preparedOn, W - M, 55f, f)
                c.drawRect(0f, bandHeight, W, bandHeight + 3f, PdfStyle.fill(PdfStyle.BRASS))
                y = bandHeight + 38f
            } else {
                c.drawRect(0f, 0f, W, 6f, PdfStyle.fill(PdfStyle.TEAL))
                c.drawRect(0f, 6f, W, 7.5f, PdfStyle.fill(PdfStyle.BRASS))
                BrandPdf.drawMark(c, M + 9f, 30f, 22f, PdfStyle.TEAL)
                c.drawText(PdfStyle.fit(business.name + "  ·  " + title, text(PdfStyle.MUTED, 9f, bold = true), W - 2 * M - 30f), M + 26f, 34f, text(PdfStyle.MUTED, 9f, bold = true))
                c.drawLine(M, 46f, W - M, 46f, PdfStyle.stroke(PdfStyle.LINE, 1f))
                y = 70f
            }
        }

        private fun finishPage() {
            val c = canvas
            c.drawLine(M, H - 34f, W - M, H - 34f, PdfStyle.stroke(PdfStyle.LINE, 0.8f))
            val pageLabel = if (totalPages != null) "Page $pageNo of $totalPages" else "Page $pageNo"
            val pagePaint = text(PdfStyle.INK, 8f, bold = true, align = Paint.Align.RIGHT)
            val detailPaint = text(PdfStyle.MUTED, 8f)
            val credit = "Made with Tenura"
            val creditX = W - M - pagePaint.measureText(pageLabel) - 16f - detailPaint.measureText(credit)
            c.drawText(PdfStyle.fit(business.name + " · " + title, detailPaint, creditX - M - 16f), M, H - 20f, detailPaint)
            c.drawText(credit, creditX, H - 20f, detailPaint)
            c.drawText(pageLabel, W - M, H - 20f, pagePaint)
            document.finishPage(page)
        }

        /** Starts a new page when fewer than [needed] points remain. Returns true if it did. */
        fun ensure(needed: Float): Boolean {
            if (y + needed <= H - FOOTER) return false
            newPage()
            return true
        }

        fun table(t: PdfTable) {
            val total = t.columns.sumOf { it.weight.toDouble() }.toFloat()
            val widths = t.columns.map { (W - 2 * M) * it.weight / total }
            val starts = widths.runningFold(M) { x, width -> x + width }
            val lineHeight = 11f
            fun rowHeight(lines: List<List<String>>): Float =
                ROW + ((lines.maxOfOrNull { it.size } ?: 1) - 1).coerceAtLeast(0) * lineHeight
            fun labelX(i: Int, rightAligned: Boolean) = if (rightAligned) starts[i + 1] - 8f else starts[i] + 8f
            fun drawLines(lines: List<String>, paint: Paint, x: Float, height: Float) {
                val baseline = y + (height - lines.size * lineHeight) / 2f + 9f
                lines.forEachIndexed { row, line -> canvas.drawText(line, x, baseline + row * lineHeight, paint) }
            }
            val headerPaints = t.columns.map { col ->
                text(PdfStyle.TEAL_TEXT, 8f, bold = true, align = if (col.alignRight) Paint.Align.RIGHT else Paint.Align.LEFT, spacing = 0.03f)
            }
            val headerLines = t.columns.mapIndexed { i, col -> PdfStyle.wrap(col.title, headerPaints[i], widths[i] - 12f) }
            val headerHeight = rowHeight(headerLines)
            val bodyPaints = t.columns.map { col -> text(PdfStyle.INK, 8.5f, align = if (col.alignRight) Paint.Align.RIGHT else Paint.Align.LEFT) }
            val totalPaints = t.columns.map { col -> text(PdfStyle.TEAL_TEXT, 8.5f, bold = true, align = if (col.alignRight) Paint.Align.RIGHT else Paint.Align.LEFT) }
            fun cellLines(cells: List<String>, isTotal: Boolean): List<List<String>> {
                val firstValue = if (isTotal) {
                    (1 until widths.size).firstOrNull { !cells.getOrNull(it).isNullOrBlank() } ?: widths.size
                } else 1
                return t.columns.mapIndexed { i, col ->
                    if (col.pill && !isTotal) return@mapIndexed emptyList()
                    val width = (if (i == 0) starts[firstValue] - M else widths[i]) - 16f
                    val paint = if (isTotal) totalPaints[i] else bodyPaints[i]
                    val lines = PdfStyle.wrap(cells.getOrElse(i) { "" }, paint, width)
                    if (lines.size <= 3) lines else lines.take(2) + PdfStyle.fit(lines.drop(2).joinToString(" "), paint, width)
                }
            }
            val firstRow = t.rows.firstOrNull()?.let { rowHeight(cellLines(it, false)) } ?: ROW
            ensure(headerHeight + firstRow + if (t.title == null) 8f else 20f)
            t.title?.let { title ->
                canvas.drawRoundRect(RectF(M, y - 8f, M + 4f, y + 2f), 2f, 2f, PdfStyle.fill(PdfStyle.BRASS))
                val tp = text(PdfStyle.INK, 10.5f, bold = true)
                canvas.drawText(PdfStyle.fit(title, tp, W - 2 * M - 90f), M + 10f, y + 1f, tp)
                t.badge?.let { PdfStyle.drawPill(canvas, it, W - M, y - 3f, f, alignRight = true, size = 8f) }
                y += 12f
            }
            fun header() {
                val rect = RectF(M, y, W - M, y + headerHeight)
                canvas.drawRoundRect(rect, 8f, 8f, PdfStyle.fill(PdfStyle.TEAL_TINT))
                t.columns.forEachIndexed { i, col ->
                    drawLines(headerLines[i], headerPaints[i], labelX(i, col.alignRight), headerHeight)
                }
                y += headerHeight + 2f
            }
            fun row(cells: List<String>, index: Int, isTotal: Boolean) {
                val lines = cellLines(cells, isTotal)
                val height = rowHeight(lines)
                if (ensure(height + 6f)) header()
                if (isTotal) {
                    canvas.drawRect(M, y, W - M, y + height, PdfStyle.fill(PdfStyle.TEAL_TINT))
                    canvas.drawLine(M, y, W - M, y, PdfStyle.stroke(PdfStyle.TEAL, 1.2f))
                } else if (index % 2 == 1) {
                    canvas.drawRect(M, y, W - M, y + height, PdfStyle.fill(PdfStyle.ZEBRA))
                }
                t.columns.forEachIndexed { i, col ->
                    val value = cells.getOrElse(i) { "" }
                    val x = labelX(i, col.alignRight)
                    if (col.pill && !isTotal && value.isNotBlank()) {
                        PdfStyle.drawPill(canvas, value, x, y + height / 2, f, col.alignRight, maxWidth = widths[i] - 16f)
                    } else {
                        drawLines(lines[i], if (isTotal) totalPaints[i] else bodyPaints[i], x, height)
                    }
                }
                if (!isTotal) canvas.drawLine(M + 4f, y + height, W - M - 4f, y + height, PdfStyle.stroke(PdfStyle.LINE, 0.6f))
                y += height
            }
            header()
            if (t.rows.isEmpty()) {
                canvas.drawText("Nothing to show for this period", M + 8f, y + 14.5f, text(PdfStyle.MUTED, 8.5f))
                y += ROW
            }
            t.rows.forEachIndexed { i, cells -> row(cells, i, false) }
            t.totals?.let { row(it, 0, true) }
            y += 24f
        }
    }
}
