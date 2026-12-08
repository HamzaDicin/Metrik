package com.metrik.domain.export

import com.metrik.domain.currency.CurrencyFormatter

/**
 * A short plain-text summary for WhatsApp (or SMS): *bold* and _italic_ use
 * WhatsApp's own markup and read fine anywhere else.
 */
object WhatsAppText {

    /** WhatsApp accepts long messages, but a site summary should stay readable on a phone. */
    const val MAX_MATERIALS = 30

    fun write(doc: ReportDocument): String = buildString {
        appendLine("*${doc.title}: ${doc.projectName}*")
        val meta = doc.info.filter { it.label != doc.label(ReportLabel.CURRENCY) }.joinToString(" · ") { it.value }
        if (meta.isNotEmpty()) appendLine(meta)

        if (doc.materials.isNotEmpty()) {
            appendLine()
            appendLine("*${doc.label(ReportLabel.SECTION_MATERIALS)}*")
            doc.materials.take(MAX_MATERIALS).forEach { m ->
                val qty = "${doc.qty(m.quantity, m.quantityDecimals)} ${m.unit}"
                val buy = m.packs?.takeIf { m.packUnit.isNotEmpty() && m.packUnit != m.unit }?.let { " → ${doc.qty(it, m.packsDecimals)} ${m.packUnit}" }.orEmpty()
                val price = m.amount?.let { " = ${CurrencyFormatter.format(it, doc.currency)}" }.orEmpty()
                appendLine("• ${m.name}: $qty$buy$price")
            }
            if (doc.materials.size > MAX_MATERIALS) appendLine("• …")
        }

        val custom = doc.sections.flatMap { it.rows }.filter { it.quantity != null }
        if (custom.isNotEmpty()) {
            appendLine()
            appendLine("*${doc.label(ReportLabel.SECTION_BOQ)}*")
            custom.take(MAX_MATERIALS).forEach { r ->
                val price = r.amount?.let { " = ${CurrencyFormatter.format(it, doc.currency)}" }.orEmpty()
                appendLine("• ${r.description}: ${doc.qty(r.quantity!!, 3)} ${r.unit}$price".trimEnd())
            }
        }

        if (doc.totals.isNotEmpty()) {
            appendLine()
            doc.totals.forEach { t ->
                val line = "${t.label}: ${CurrencyFormatter.format(t.amount, doc.currency)}"
                appendLine(if (t.grand) "*$line*" else line)
            }
        }
        doc.unpricedNote?.let {
            appendLine()
            appendLine("_${it}_")
        }
        if (doc.company.name.isNotBlank()) {
            appendLine()
            append(doc.company.name.trim())
            if (doc.company.phone.isNotBlank()) append(" · ${doc.company.phone.trim()}")
            appendLine()
        }
        append("_${doc.label(ReportLabel.GENERATED_WITH)}_")
    }
}
