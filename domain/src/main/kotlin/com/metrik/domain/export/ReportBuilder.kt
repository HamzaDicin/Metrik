package com.metrik.domain.export

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.MaterialUnit
import com.metrik.domain.cost.CostBreakdown
import com.metrik.domain.cost.ProjectCostReport
import com.metrik.domain.currency.Currency
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.LaborMode
import com.metrik.domain.project.Project
import java.math.BigDecimal
import java.math.RoundingMode

object ReportBuilder {

    fun decimalsFor(unit: MaterialUnit): Int = when (unit) {
        MaterialUnit.PCS -> 0
        MaterialUnit.KG, MaterialUnit.L -> 1
        MaterialUnit.M3 -> 3
        MaterialUnit.M2, MaterialUnit.M -> 2
    }

    /**
     * @param includePrices false gives a quantity take-off (no prices or totals),
     *   e.g. to send to suppliers for quotes.
     */
    fun build(
        project: Project,
        items: List<BoqItem>,
        report: ProjectCostReport,
        currency: Currency,
        company: CompanyProfile,
        text: ReportText,
        includePrices: Boolean,
    ): ReportDocument {
        fun r(x: BigDecimal) = x.setScale(currency.decimals, RoundingMode.HALF_UP)
        val breakdown = (report.breakdown as? CalcResult.Success<CostBreakdown>)?.value
        val priced = includePrices && breakdown != null

        val info = buildList {
            if (project.client.isNotBlank()) add(InfoField(text.label(ReportLabel.CLIENT), project.client.trim()))
            if (project.location.isNotBlank()) add(InfoField(text.label(ReportLabel.LOCATION), project.location.trim()))
            add(InfoField(text.label(ReportLabel.DATE), text.date(project.dateEpochDay)))
            if (priced) add(InfoField(text.label(ReportLabel.CURRENCY), "${currency.displayName(text.locale.language)} (${currency.code})"))
        }

        val sections = items.groupBy { it.phase }.toSortedMap(compareBy { it.ordinal }).entries
            .mapIndexed { pi, (phase, list) ->
                BoqSection(
                    title = text.phase(phase),
                    rows = list.sortedWith(compareBy({ it.sortOrder }, { it.createdAt }, { it.id })).mapIndexed { ii, item ->
                        val ref = "${pi + 1}.${ii + 1}"
                        val c = item.custom
                        if (c != null) {
                            val price = r(BigDecimal.valueOf(c.unitPrice))
                            val q = BigDecimal.valueOf(c.quantity)
                            val amount = r(q * BigDecimal.valueOf(c.unitPrice) * (BigDecimal.ONE + BigDecimal.valueOf(c.wastePercent).movePointLeft(2)))
                            BoqRow(ref, item.title, item.summary, c.quantity, c.unit,
                                unitPrice = price.takeIf { includePrices }, amount = amount.takeIf { includePrices })
                        } else BoqRow(ref, item.title, item.summary)
                    },
                )
            }

        val materials = report.materials.map { pm ->
            val m = pm.material
            val p = pm.priceItem
            val infoOnly = pm.infoOnly
            val amount = if (p != null && p.isPriced && pm.packs != null) r(BigDecimal.valueOf(pm.packs) * BigDecimal.valueOf(p.price)) else null
            MaterialRow(
                name = p?.name?.takeIf { it.isNotBlank() } ?: text.material(m.type, m.spec),
                quantity = m.quantity,
                quantityDecimals = decimalsFor(m.unit),
                unit = text.unit(m.unit),
                packs = pm.packs.takeIf { p != null },
                packsDecimals = if (p?.wholePacks == true) 0 else 2,
                packUnit = p?.let { text.pack(it.packUnit) }.orEmpty(),
                unitPrice = if (includePrices && p != null && p.isPriced) r(BigDecimal.valueOf(p.price)) else null,
                amount = if (includePrices) amount else null,
                remark = when {
                    !includePrices -> ""
                    infoOnly -> "*"
                    amount == null -> text.label(ReportLabel.NOT_PRICED)
                    else -> ""
                },
                unpriced = includePrices && !infoOnly && amount == null,
                infoOnly = includePrices && infoOnly,
            )
        }

        val totals = if (!priced) emptyList() else buildList {
            val b = breakdown!!
            val s = project.costSettings
            fun pct(v: Double) = text.number(v, 2)
            add(TotalRow(text.label(ReportLabel.MATERIALS_TOTAL), b.materials))
            if (b.labor.signum() != 0) add(TotalRow(
                if (s.laborMode == LaborMode.PERCENT) text.label(ReportLabel.LABOR_PERCENT, pct(s.laborValue)) else text.label(ReportLabel.LABOR),
                b.labor,
            ))
            if (b.labor.signum() != 0 || b.contingency.signum() != 0) add(TotalRow(text.label(ReportLabel.SUBTOTAL), b.subtotal))
            if (b.contingency.signum() != 0) add(TotalRow(text.label(ReportLabel.CONTINGENCY, pct(s.contingencyPercent)), b.contingency))
            if (b.tax.signum() != 0) {
                add(TotalRow(text.label(ReportLabel.TOTAL_BEFORE_TAX), b.totalBeforeTax))
                add(TotalRow(text.label(ReportLabel.TAX, pct(s.taxPercent)), b.tax))
            }
            add(TotalRow(text.label(ReportLabel.GRAND_TOTAL), b.grandTotal, grand = true))
        }

        val words = if (priced) {
            val lang = text.locale.language
            AmountInWords.of(breakdown!!.grandTotal, currency.decimals, lang)?.let {
                text.label(ReportLabel.AMOUNT_IN_WORDS, it, currency.code)
            }
        } else null

        val unpriced = materials.count { it.unpriced }
        val unpricedNote = if (includePrices && unpriced > 0) text.label(ReportLabel.UNPRICED_NOTE, unpriced) else null
        val notes = buildList {
            if (materials.any { it.infoOnly }) add("* " + text.label(ReportLabel.CONCRETE_INFO_NOTE))
            unpricedNote?.let(::add)
            if (project.notes.isNotBlank()) add(project.notes.trim())
        }

        return ReportDocument(
            title = text.label(if (includePrices) ReportLabel.TITLE_ESTIMATE else ReportLabel.TITLE_TAKEOFF),
            company = company,
            projectName = project.name.trim(),
            info = info,
            currency = currency,
            includePrices = includePrices,
            sections = sections,
            materials = materials,
            totals = totals,
            amountInWords = words,
            notes = notes,
            unpricedNote = unpricedNote,
            text = text,
        )
    }

    /** File name without extension: "Estimate - Villa Haramous - 2026-12-08". Safe on every file system. */
    fun fileName(doc: ReportDocument, isoDate: String): String = fileName(doc.title, doc.projectName, isoDate)

    fun fileName(title: String, projectName: String, isoDate: String): String {
        val raw = "$title - ${projectName.trim()} - $isoDate"
        val safe = raw.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").replace(Regex("\\s+"), " ").trim()
        return safe.take(100).trimEnd('.', ' ').ifEmpty { "Metrik" }
    }
}
