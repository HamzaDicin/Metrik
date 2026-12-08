package com.metrik.domain.export

import java.text.DecimalFormatSymbols

/**
 * Writes a report as CSV that opens straight in Excel or Google Sheets:
 * UTF-8 with a byte-order mark (so accents survive), CRLF line ends, and
 * ";" as separator wherever the decimal mark is a comma (French Excel).
 * Numbers are plain (no grouping) so they stay numbers in the sheet.
 */
object CsvWriter {

    fun separatorFor(doc: ReportDocument): Char =
        if (DecimalFormatSymbols.getInstance(doc.text.locale).decimalSeparator == ',') ';' else ','

    fun write(doc: ReportDocument): String {
        val sep = separatorFor(doc)
        val rows = mutableListOf<List<String>>()
        fun row(vararg cells: String) { rows += cells.toList() }
        fun blank() { rows += emptyList<String>() }
        fun l(k: ReportLabel) = doc.label(k)

        row(doc.title, doc.projectName)
        if (doc.company.name.isNotBlank()) row(doc.company.name)
        doc.info.forEach { row(it.label, it.value) }
        blank()

        row(l(ReportLabel.SECTION_BOQ))
        if (doc.includePrices) row(l(ReportLabel.COL_REF), l(ReportLabel.COL_DESCRIPTION), l(ReportLabel.COL_QUANTITY), l(ReportLabel.COL_UNIT), l(ReportLabel.COL_UNIT_PRICE), l(ReportLabel.COL_AMOUNT))
        else row(l(ReportLabel.COL_REF), l(ReportLabel.COL_DESCRIPTION), l(ReportLabel.COL_QUANTITY), l(ReportLabel.COL_UNIT))
        doc.sections.forEach { s ->
            row(s.title)
            s.rows.forEach { r ->
                val desc = listOf(r.description, r.detail).filter { it.isNotBlank() }.joinToString(" — ")
                val q = r.quantity?.let { doc.plain(it, 3) }.orEmpty()
                if (doc.includePrices) row(r.ref, desc, q, r.unit, r.unitPrice?.let(doc::plain).orEmpty(), r.amount?.let(doc::plain).orEmpty())
                else row(r.ref, desc, q, r.unit)
            }
        }
        blank()

        row(l(ReportLabel.SECTION_MATERIALS))
        if (doc.includePrices) row(l(ReportLabel.COL_MATERIAL), l(ReportLabel.COL_QUANTITY), l(ReportLabel.COL_UNIT), l(ReportLabel.COL_TO_BUY), "", l(ReportLabel.COL_UNIT_PRICE), l(ReportLabel.COL_AMOUNT), "")
        else row(l(ReportLabel.COL_MATERIAL), l(ReportLabel.COL_QUANTITY), l(ReportLabel.COL_UNIT), l(ReportLabel.COL_TO_BUY), "")
        doc.materials.forEach { m ->
            val base = arrayOf(m.name, doc.plain(m.quantity, m.quantityDecimals), m.unit, m.packs?.let { doc.plain(it, m.packsDecimals) }.orEmpty(), m.packUnit)
            if (doc.includePrices) row(*base, m.unitPrice?.let(doc::plain).orEmpty(), m.amount?.let(doc::plain).orEmpty(), m.remark)
            else row(*base)
        }

        if (doc.totals.isNotEmpty()) {
            blank()
            row(l(ReportLabel.SECTION_SUMMARY), doc.currency.code)
            doc.totals.forEach { row(it.label, doc.plain(it.amount)) }
            doc.amountInWords?.let { row(it) }
        }
        if (doc.notes.isNotEmpty()) {
            blank()
            row(l(ReportLabel.NOTES))
            doc.notes.forEach { row(it) }
        }
        return "﻿" + rows.joinToString("\r\n", postfix = "\r\n") { cells -> cells.joinToString(sep.toString()) { escape(it, sep) } }
    }

    /** RFC 4180 quoting; also neutralises cells that a spreadsheet would run as a formula. */
    fun escape(value: String, sep: Char): String {
        var v = value
        if (v.isNotEmpty() && v[0] in "=+-@\t\r" && v.toDoubleOrNull() == null && v.replace(',', '.').toDoubleOrNull() == null) v = "'$v"
        val needsQuotes = v.any { it == sep || it == '"' || it == '\n' || it == '\r' } || v != v.trim()
        return if (needsQuotes) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }
}
