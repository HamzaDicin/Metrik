package com.metrik.domain.cost

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.calculate
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** One priced BOQ / DQE line. [quantity] is the measured quantity before waste. */
data class CostLine(
    val quantity: Double,
    val unitPrice: Double,
    val wastePercent: Double = 0.0,
)

sealed interface LaborCost {
    data class Flat(val amount: Double) : LaborCost
    data class PercentOfMaterials(val percent: Double) : LaborCost
}

data class CostSettings(
    val labor: LaborCost = LaborCost.PercentOfMaterials(0.0),
    val contingencyPercent: Double = 0.0,
    val taxPercent: Double = 0.0,
)

data class CostBreakdown(
    val lineAmounts: List<BigDecimal>,
    val materials: BigDecimal,
    val labor: BigDecimal,
    /** Materials + labour. */
    val subtotal: BigDecimal,
    val contingency: BigDecimal,
    /** Subtotal + contingency: the amount tax (TVA / VAT) is charged on. */
    val totalBeforeTax: BigDecimal,
    val tax: BigDecimal,
    val grandTotal: BigDecimal,
)

object CostEngine {

    private val HUNDRED = BigDecimal(100)

    const val FIELD_QUANTITY = "quantity"
    const val FIELD_UNIT_PRICE = "unitPrice"
    const val FIELD_WASTE = "waste"
    const val FIELD_LABOR = "labor"
    const val FIELD_CONTINGENCY = "contingency"
    const val FIELD_TAX = "tax"

    /**
     * Each line is rounded to the currency's [decimals] first so that the
     * printed lines always add up to the printed totals.
     *
     *  line        = qty × (1 + waste%) × unit price
     *  labour      = flat, or materials × labour%
     *  contingency = (materials + labour) × contingency%
     *  tax         = (subtotal + contingency) × tax%
     *
     * Line errors use indexed field ids, e.g. `unitPrice[3]`.
     */
    fun compute(lines: List<CostLine>, settings: CostSettings, decimals: Int): CalcResult<CostBreakdown> = calculate(
        checks = {
            lines.forEachIndexed { i, l ->
                nonNegative("$FIELD_QUANTITY[$i]", l.quantity)
                nonNegative("$FIELD_UNIT_PRICE[$i]", l.unitPrice)
                percent("$FIELD_WASTE[$i]", l.wastePercent)
            }
            when (val lab = settings.labor) {
                is LaborCost.Flat -> nonNegative(FIELD_LABOR, lab.amount)
                is LaborCost.PercentOfMaterials -> percent(FIELD_LABOR, lab.percent, max = 1000.0)
            }
            percent(FIELD_CONTINGENCY, settings.contingencyPercent)
            percent(FIELD_TAX, settings.taxPercent)
        },
    ) {
        fun r(x: BigDecimal) = x.setScale(decimals, RoundingMode.HALF_UP)
        fun bd(d: Double) = BigDecimal.valueOf(d)
        // Explicit precision: Kotlin's `/` would keep the dividend's scale (5.0 / 100 -> 0.0).
        fun pct(base: BigDecimal, percent: Double) = (base * bd(percent)).divide(HUNDRED, MathContext.DECIMAL64)

        val amounts = lines.map { l -> r(bd(l.quantity) * bd(l.unitPrice) + pct(bd(l.quantity) * bd(l.unitPrice), l.wastePercent)) }
        val materials = amounts.fold(r(BigDecimal.ZERO), BigDecimal::add)
        val labor = when (val lab = settings.labor) {
            is LaborCost.Flat -> r(bd(lab.amount))
            is LaborCost.PercentOfMaterials -> r(pct(materials, lab.percent))
        }
        val subtotal = materials + labor
        val contingency = r(pct(subtotal, settings.contingencyPercent))
        val beforeTax = subtotal + contingency
        val tax = r(pct(beforeTax, settings.taxPercent))
        CalcResult.Success(CostBreakdown(amounts, materials, labor, subtotal, contingency, beforeTax, tax, beforeTax + tax))
    }
}
