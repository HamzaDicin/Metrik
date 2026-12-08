package com.metrik.app.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.metrik.domain.currency.CurrencyFormatter
import com.metrik.domain.export.ReportDocument
import com.metrik.domain.export.ReportLabel
import java.io.OutputStream
import java.math.BigDecimal

/** Where pages go: a PDF file, or bitmaps in tests and previews. */
interface PageSink {
    fun begin(pageNumber: Int, width: Int, height: Int): Canvas
    fun end()
}

class PdfPageSink(private val pdf: PdfDocument) : PageSink {
    private var page: PdfDocument.Page? = null
    override fun begin(pageNumber: Int, width: Int, height: Int): Canvas =
        pdf.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create()).also { page = it }.canvas
    override fun end() { page?.let(pdf::finishPage); page = null }
}

/**
 * Lays a [ReportDocument] out on A4 pages (in PostScript points): company
 * header, BOQ by phase, material list, cost summary, notes and a footer with
 * page numbers. Tables repeat their header row after a page break.
 */
class PdfReportRenderer(private val logo: Bitmap? = null) {

    companion object {
        const val PAGE_W = 595
        const val PAGE_H = 842
        private const val MARGIN = 40f
        private const val CONTENT_W = PAGE_W - 2 * MARGIN
        private const val FOOTER_H = 34f
        private const val CELL_PAD_X = 4f
        private const val CELL_PAD_Y = 3f

        private val NAVY = Color.rgb(0x14, 0x25, 0x4A)
        private val ORANGE = Color.rgb(0xF7, 0x81, 0x1E)
        private val INK = Color.rgb(0x15, 0x1B, 0x26)
        private val GREY = Color.rgb(0x5D, 0x65, 0x72)
        private val RULE = Color.rgb(0xD5, 0xDA, 0xE3)
        private val HEAD_FILL = Color.rgb(0xE6, 0xEA, 0xF1)
        private val ZEBRA = Color.rgb(0xF6, 0xF8, 0xFB)
        private val PHASE_FILL = Color.rgb(0xFF, 0xF1, 0xE4)

        /** Writes the document as a PDF; returns the page count. */
        fun writePdf(doc: ReportDocument, logo: Bitmap?, out: OutputStream): Int {
            val pdf = PdfDocument()
            try {
                val pages = PdfReportRenderer(logo).render(doc, PdfPageSink(pdf))
                pdf.writeTo(out)
                return pages
            } finally {
                pdf.close()
            }
        }
    }

    private fun paint(size: Float, color: Int = INK, bold: Boolean = false, italic: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.SANS_SERIF, when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        })
    }

    private val body = paint(8.5f)
    private val bodyBold = paint(8.5f, bold = true)
    private val small = paint(7.5f, GREY)
    private val smallItalic = paint(7.5f, GREY, italic = true)
    private val headCell = paint(7.5f, NAVY, bold = true)
    private val fill = Paint().apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.6f; color = RULE }

    // ---------------------------------------------------------------- page flow

    private class Pass(val sink: PageSink?, val total: Int)

    private lateinit var pass: Pass
    private lateinit var doc: ReportDocument
    private var canvas: Canvas? = null
    private var page = 0
    private var y = 0f

    private val bottom get() = PAGE_H - MARGIN - FOOTER_H - footerTextHeight
    private var footerTextHeight = 0f

    /** Renders every page into [sink]; returns the page count. */
    fun render(doc: ReportDocument, sink: PageSink): Int {
        this.doc = doc
        footerTextHeight = if (doc.company.footer.isBlank()) 0f
        else wrap(doc.company.footer, small, CONTENT_W).size * lineH(small) + 4f
        // Pass 1 counts pages so the footer can say "Page 1 of N".
        pass = Pass(null, 0)
        layout()
        val total = page
        pass = Pass(sink, total)
        layout()
        return total
    }

    private fun layout() {
        page = 0
        newPage()
        header()
        boqTable()
        materialsTable()
        totals()
        notes()
        finishPage()
    }

    private fun newPage() {
        if (page > 0) finishPage()
        page++
        canvas = pass.sink?.begin(page, PAGE_W, PAGE_H)
        canvas?.drawColor(Color.WHITE)
        y = MARGIN
        if (page > 1) {
            // Running head on continuation pages.
            text("${doc.title} · ${doc.projectName}", MARGIN, y + 8f, small)
            y += 16f
            line(MARGIN, y, PAGE_W - MARGIN, y, RULE, 0.6f)
            y += 10f
        }
    }

    private fun finishPage() {
        val c = canvas
        if (c != null) {
            var fy = PAGE_H - MARGIN - footerTextHeight
            if (footerTextHeight > 0) {
                wrap(doc.company.footer, small, CONTENT_W).forEach { l ->
                    fy += lineH(small)
                    text(l, MARGIN + (CONTENT_W - small.measureText(l)) / 2, fy - 2f, small)
                }
            }
            val baseline = PAGE_H - MARGIN + 8f
            line(MARGIN, baseline - 12f, PAGE_W - MARGIN, baseline - 12f, RULE, 0.6f)
            text(doc.label(ReportLabel.GENERATED_WITH), MARGIN, baseline, small)
            val p = doc.label(ReportLabel.PAGE, page, pass.total)
            text(p, PAGE_W - MARGIN - small.measureText(p), baseline, small)
            pass.sink?.end()
        }
        canvas = null
    }

    /** Starts a new page when [h] does not fit; returns true if it did. */
    private fun ensure(h: Float): Boolean {
        if (y + h <= bottom) return false
        newPage()
        return true
    }

    // ------------------------------------------------------------------ header

    private fun header() {
        val c = doc.company
        val leftW = CONTENT_W * 0.5f
        var ly = y
        if (logo != null && logo.width > 0 && logo.height > 0) {
            val scale = minOf(56f / logo.height, 150f / logo.width)
            val w = logo.width * scale
            val h = logo.height * scale
            canvas?.drawBitmap(logo, null, RectF(MARGIN, ly, MARGIN + w, ly + h), Paint(Paint.FILTER_BITMAP_FLAG))
            ly += h + 6f
        }
        if (c.name.isNotBlank()) {
            val p = paint(12f, NAVY, bold = true)
            wrap(c.name, p, leftW).forEach { l -> ly += lineH(p); text(l, MARGIN, ly - 3f, p) }
        }
        (c.contactLines + listOfNotNull(c.taxId.takeIf { it.isNotBlank() }?.let { doc.label(ReportLabel.TAX_ID, it.trim()) })).forEach { l ->
            wrap(l, small, leftW).forEach { w -> ly += lineH(small); text(w, MARGIN, ly - 2f, small) }
        }

        // Right column: title, project, details.
        val right = PAGE_W - MARGIN
        val rightW = CONTENT_W * 0.48f
        var ry = y
        val titleP = paint(18f, NAVY, bold = true)
        ry += 18f
        textRight(doc.title.uppercase(doc.text.locale), right, ry, titleP)
        ry += 4f
        val projP = paint(11.5f, INK, bold = true)
        wrap(doc.projectName, projP, rightW).forEach { l -> ry += lineH(projP); textRight(l, right, ry - 3f, projP) }
        doc.info.forEach { f ->
            // French typography puts a space before the colon.
            val l = if (doc.text.locale.language == "fr") "${f.label} : ${f.value}" else "${f.label}: ${f.value}"
            wrap(l, body, rightW).forEach { w -> ry += lineH(body); textRight(w, right, ry - 3f, body) }
        }
        y = maxOf(ly, ry) + 8f
        line(MARGIN, y, PAGE_W - MARGIN, y, ORANGE, 2f)
        y += 12f
    }

    // ------------------------------------------------------------------ tables

    private class Col(val title: String, val width: Float, val right: Boolean = false)

    private class Cell(val text: String, val paint: Paint, val sub: String = "", val subPaint: Paint? = null)

    private fun sectionTitle(title: String) {
        ensure(60f)
        val p = paint(11f, NAVY, bold = true)
        text(title.uppercase(doc.text.locale), MARGIN, y + 9f, p)
        y += 13f
        line(MARGIN, y, MARGIN + 28f, y, ORANGE, 2f)
        y += 7f
    }

    private fun money(v: BigDecimal) = CurrencyFormatter.formatNumber(v, doc.currency.decimals, doc.currency.numberStyle)

    private fun flexCols(fixed: List<Col>, flexIndex: Int, flexTitle: String): List<Col> {
        val used = fixed.sumOf { it.width.toDouble() }.toFloat()
        return fixed.toMutableList().apply { add(flexIndex, Col(flexTitle, CONTENT_W - used)) }
    }

    private fun tableHeader(cols: List<Col>) {
        val h = cols.maxOf { wrap(it.title, headCell, it.width - 2 * CELL_PAD_X).size } * lineH(headCell) + 2 * CELL_PAD_Y
        fill.color = HEAD_FILL
        canvas?.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, fill)
        var x = MARGIN
        cols.forEach { col ->
            var ty = y + CELL_PAD_Y
            wrap(col.title, headCell, col.width - 2 * CELL_PAD_X).forEach { l ->
                ty += lineH(headCell)
                cellText(l, x, col, ty - 2f, headCell)
            }
            x += col.width
        }
        y += h
    }

    private fun rowHeight(cols: List<Col>, cells: List<Cell>): Float = cols.indices.maxOf { i ->
        val c = cells[i]
        val w = cols[i].width - 2 * CELL_PAD_X
        var h = wrap(c.text, c.paint, w).size * lineH(c.paint)
        if (c.sub.isNotEmpty()) h += wrap(c.sub, c.subPaint ?: small, w).size * lineH(c.subPaint ?: small)
        h
    } + 2 * CELL_PAD_Y

    private fun row(cols: List<Col>, cells: List<Cell>, zebra: Boolean) {
        val h = rowHeight(cols, cells)
        if (ensure(h)) tableHeader(cols)
        if (zebra) {
            fill.color = ZEBRA
            canvas?.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, fill)
        }
        var x = MARGIN
        cols.forEachIndexed { i, col ->
            val c = cells[i]
            val w = col.width - 2 * CELL_PAD_X
            var ty = y + CELL_PAD_Y
            wrap(c.text, c.paint, w).forEach { l -> ty += lineH(c.paint); cellText(l, x, col, ty - 2f, c.paint) }
            if (c.sub.isNotEmpty()) {
                val sp = c.subPaint ?: small
                wrap(c.sub, sp, w).forEach { l -> ty += lineH(sp); cellText(l, x, col, ty - 2f, sp) }
            }
            x += col.width
        }
        y += h
        line(MARGIN, y, PAGE_W - MARGIN, y, RULE, 0.5f)
    }

    private fun groupRow(title: String, cols: List<Col>) {
        val h = lineH(bodyBold) + 2 * CELL_PAD_Y
        // Keep a phase heading with at least its first line.
        if (ensure(h + 24f)) tableHeader(cols)
        fill.color = PHASE_FILL
        canvas?.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, fill)
        text(title, MARGIN + CELL_PAD_X, y + CELL_PAD_Y + lineH(bodyBold) - 2f, paint(8.5f, NAVY, bold = true))
        y += h
    }

    private fun boqTable() {
        sectionTitle(doc.label(ReportLabel.SECTION_BOQ))
        val sym = doc.currency.symbol
        val cols = if (doc.includePrices) flexCols(
            listOf(
                Col(doc.label(ReportLabel.COL_REF), 30f),
                Col(doc.label(ReportLabel.COL_QUANTITY), 48f, right = true),
                Col(doc.label(ReportLabel.COL_UNIT), 42f),
                Col("${doc.label(ReportLabel.COL_UNIT_PRICE)} ($sym)", 70f, right = true),
                Col("${doc.label(ReportLabel.COL_AMOUNT)} ($sym)", 80f, right = true),
            ),
            1, doc.label(ReportLabel.COL_DESCRIPTION),
        ) else flexCols(
            listOf(
                Col(doc.label(ReportLabel.COL_REF), 30f),
                Col(doc.label(ReportLabel.COL_QUANTITY), 60f, right = true),
                Col(doc.label(ReportLabel.COL_UNIT), 60f),
            ),
            1, doc.label(ReportLabel.COL_DESCRIPTION),
        )
        if (doc.sections.isEmpty()) {
            text(doc.label(ReportLabel.EMPTY_BOQ), MARGIN, y + 10f, smallItalic)
            y += 22f
            return
        }
        ensure(60f)
        tableHeader(cols)
        doc.sections.forEach { s ->
            groupRow(s.title, cols)
            s.rows.forEachIndexed { i, r ->
                val cells = mutableListOf(
                    Cell(r.ref, small),
                    Cell(r.description, body, r.detail, small),
                    Cell(r.quantity?.let { doc.qty(it, 3) }.orEmpty(), body),
                    Cell(r.unit, body),
                )
                if (doc.includePrices) {
                    cells += Cell(r.unitPrice?.let(::money).orEmpty(), body)
                    cells += Cell(r.amount?.let(::money).orEmpty(), bodyBold)
                }
                row(cols, cells, zebra = i % 2 == 1)
            }
        }
        y += 12f
    }

    private fun materialsTable() {
        if (doc.materials.isEmpty()) return
        sectionTitle(doc.label(ReportLabel.SECTION_MATERIALS))
        val sym = doc.currency.symbol
        val cols = if (doc.includePrices) flexCols(
            listOf(
                Col(doc.label(ReportLabel.COL_QUANTITY), 62f, right = true),
                Col(doc.label(ReportLabel.COL_UNIT), 30f),
                Col(doc.label(ReportLabel.COL_TO_BUY), 72f, right = true),
                Col("${doc.label(ReportLabel.COL_UNIT_PRICE)} ($sym)", 66f, right = true),
                Col("${doc.label(ReportLabel.COL_AMOUNT)} ($sym)", 80f, right = true),
            ),
            0, doc.label(ReportLabel.COL_MATERIAL),
        ) else flexCols(
            listOf(
                Col(doc.label(ReportLabel.COL_QUANTITY), 80f, right = true),
                Col(doc.label(ReportLabel.COL_UNIT), 44f),
                Col(doc.label(ReportLabel.COL_TO_BUY), 100f, right = true),
            ),
            0, doc.label(ReportLabel.COL_MATERIAL),
        )
        ensure(60f)
        tableHeader(cols)
        doc.materials.forEachIndexed { i, m ->
            val buy = m.packs?.let { "${doc.qty(it, m.packsDecimals)} ${m.packUnit}".trim() } ?: "—"
            val cells = mutableListOf(
                Cell(m.name + if (m.infoOnly) " *" else "", body),
                Cell(doc.qty(m.quantity, m.quantityDecimals), body),
                Cell(m.unit, body),
                Cell(buy, body),
            )
            if (doc.includePrices) {
                cells += Cell(m.unitPrice?.let(::money).orEmpty(), body)
                cells += when {
                    m.amount != null -> Cell(money(m.amount!!), bodyBold)
                    m.unpriced -> Cell(m.remark, smallItalic)
                    else -> Cell("", body)
                }
            }
            row(cols, cells, zebra = i % 2 == 1)
        }
        y += 14f
    }

    private fun totals() {
        if (doc.totals.isEmpty()) return
        val boxW = 270f
        val left = PAGE_W - MARGIN - boxW
        val rowH = 15f
        val wordsLines = doc.amountInWords?.let { wrap(it, smallItalic, CONTENT_W) }.orEmpty()
        // Keep the summary table together (the amount in words may follow on the next page).
        ensure(24f + doc.totals.size * rowH + 8f)
        sectionTitle(doc.label(ReportLabel.SECTION_SUMMARY))
        doc.totals.forEach { t ->
            if (t.grand) {
                fill.color = NAVY
                canvas?.drawRect(left, y + 2f, PAGE_W - MARGIN, y + rowH + 6f, fill)
                val p = paint(10f, Color.WHITE, bold = true)
                text(t.label, left + 8f, y + rowH, p)
                textRight(CurrencyFormatter.format(t.amount, doc.currency), PAGE_W - MARGIN - 8f, y + rowH, p)
                y += rowH + 8f
            } else {
                text(t.label, left + 8f, y + rowH - 4f, body)
                textRight(CurrencyFormatter.format(t.amount, doc.currency), PAGE_W - MARGIN - 8f, y + rowH - 4f, body)
                y += rowH
                line(left, y, PAGE_W - MARGIN, y, RULE, 0.5f)
            }
        }
        if (wordsLines.isNotEmpty()) {
            y += 6f
            wordsLines.forEach { l -> ensure(lineH(smallItalic)); y += lineH(smallItalic); text(l, MARGIN, y - 2f, paint(7.5f, INK, italic = true)) }
        }
        y += 12f
    }

    private fun notes() {
        if (doc.notes.isEmpty()) return
        val lines = doc.notes.flatMap { wrap(it, small, CONTENT_W) }
        ensure(30f + minOf(lines.size, 4) * lineH(small))
        text(doc.label(ReportLabel.NOTES), MARGIN, y + 9f, paint(9f, NAVY, bold = true))
        y += 14f
        doc.notes.forEach { n ->
            wrap(n, small, CONTENT_W).forEach { l ->
                ensure(lineH(small))
                y += lineH(small)
                text(l, MARGIN, y - 2f, small)
            }
            y += 3f
        }
    }

    // ---------------------------------------------------------------- drawing

    private fun lineH(p: Paint) = p.textSize * 1.3f

    private fun text(s: String, x: Float, baseline: Float, p: Paint) { canvas?.drawText(s, x, baseline, p) }

    private fun textRight(s: String, right: Float, baseline: Float, p: Paint) = text(s, right - p.measureText(s), baseline, p)

    private fun cellText(s: String, x: Float, col: Col, baseline: Float, p: Paint) =
        if (col.right) textRight(s, x + col.width - CELL_PAD_X, baseline, p) else text(s, x + CELL_PAD_X, baseline, p)

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        stroke.color = color
        stroke.strokeWidth = width
        canvas?.drawLine(x1, y1, x2, y2, stroke)
    }

    /** Word wrap; words longer than the width are cut. Honours line breaks. */
    internal fun wrap(text: String, p: Paint, width: Float): List<String> {
        if (text.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        text.split('\n').forEach { para ->
            var line = ""
            para.split(' ').filter { it.isNotEmpty() }.forEach { word ->
                var w = word
                val candidate = if (line.isEmpty()) w else "$line $w"
                if (p.measureText(candidate) <= width) { line = candidate; return@forEach }
                if (line.isNotEmpty()) { out += line; line = "" }
                while (p.measureText(w) > width && w.length > 1) {
                    var n = w.length - 1
                    while (n > 1 && p.measureText(w, 0, n) > width) n--
                    out += w.substring(0, n)
                    w = w.substring(n)
                }
                line = w
            }
            out += line
        }
        return out.ifEmpty { listOf("") }
    }
}
