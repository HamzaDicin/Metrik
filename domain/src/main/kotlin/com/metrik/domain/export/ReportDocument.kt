package com.metrik.domain.export

import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.MaterialUnit
import com.metrik.domain.currency.Currency
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.PackUnit
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Fixed texts of an exported report. The app resolves them from its string resources. */
enum class ReportLabel {
    TITLE_ESTIMATE, TITLE_TAKEOFF,
    CLIENT, LOCATION, DATE, CURRENCY, TAX_ID,
    SECTION_BOQ, SECTION_MATERIALS, SECTION_SUMMARY, NOTES,
    COL_REF, COL_DESCRIPTION, COL_QUANTITY, COL_UNIT, COL_UNIT_PRICE, COL_AMOUNT, COL_MATERIAL, COL_TO_BUY,

    /** Arg: formatted percentage. */
    LABOR_PERCENT,
    LABOR, MATERIALS_TOTAL, SUBTOTAL,

    /** Arg: formatted percentage. */
    CONTINGENCY,
    TOTAL_BEFORE_TAX,

    /** Arg: formatted percentage. */
    TAX,
    GRAND_TOTAL,
    NOT_PRICED,

    /** Arg: count of unpriced materials. */
    UNPRICED_NOTE,
    CONCRETE_INFO_NOTE,

    /** Args: amount in words, currency code. */
    AMOUNT_IN_WORDS,

    /** Args: page, page count. */
    PAGE,
    GENERATED_WITH,
    EMPTY_BOQ,
}

/** Localized words and names a report needs. */
interface ReportText {
    val locale: Locale
    fun label(key: ReportLabel, vararg args: Any): String
    fun phase(phase: WorkPhase): String
    fun material(type: MaterialType, spec: String): String
    fun unit(unit: MaterialUnit): String

    /** Short pack name for a table cell: "bag", "sac", "m³". */
    fun pack(unit: PackUnit): String
    fun date(epochDay: Long): String

    /** "1 234,5" in French, "1,234.5" in English. */
    fun number(value: Double, maxDecimals: Int, minDecimals: Int = 0): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val df = DecimalFormat.getNumberInstance(locale) as DecimalFormat
        df.maximumFractionDigits = maxDecimals
        df.minimumFractionDigits = minDecimals
        df.roundingMode = RoundingMode.HALF_UP
        val v = if (kotlin.math.abs(value) < 0.5 * Math.pow(10.0, -maxDecimals.toDouble())) 0.0 else value
        return df.format(v)
    }
}

data class InfoField(val label: String, val value: String)

/** One BOQ line. Calculated lines carry their results in [detail]; custom lines are priced. */
data class BoqRow(
    val ref: String,
    val description: String,
    val detail: String,
    val quantity: Double? = null,
    val unit: String = "",
    val unitPrice: BigDecimal? = null,
    val amount: BigDecimal? = null,
)

data class BoqSection(val title: String, val rows: List<BoqRow>)

data class MaterialRow(
    val name: String,
    /** Measured quantity in [unit] (kg, m³, …). */
    val quantity: Double,
    val quantityDecimals: Int,
    val unit: String,
    /** Packs to buy, or null when there is no price book entry. */
    val packs: Double? = null,
    val packsDecimals: Int = 0,
    val packUnit: String = "",
    val unitPrice: BigDecimal? = null,
    val amount: BigDecimal? = null,
    /** "Not priced", "*" (information only), or empty. */
    val remark: String = "",
    val unpriced: Boolean = false,
    /** Listed for information, priced through its constituents (ready-mix concrete). */
    val infoOnly: Boolean = false,
)

data class TotalRow(val label: String, val amount: BigDecimal, val grand: Boolean = false)

/**
 * A ready-to-print estimate: every label is already translated, so the PDF,
 * CSV and WhatsApp writers only lay it out.
 */
data class ReportDocument(
    val title: String,
    val company: CompanyProfile,
    val projectName: String,
    val info: List<InfoField>,
    val currency: Currency,
    val includePrices: Boolean,
    val sections: List<BoqSection>,
    val materials: List<MaterialRow>,
    val totals: List<TotalRow>,
    /** "This estimate amounts to …", or null without prices. */
    val amountInWords: String?,
    val notes: List<String>,
    /** "3 materials have no price…", also in [notes]; null when everything is priced. */
    val unpricedNote: String? = null,
    val text: ReportText,
) {
    val grandTotal: BigDecimal? get() = totals.lastOrNull { it.grand }?.amount

    fun label(key: ReportLabel, vararg args: Any) = text.label(key, *args)
    fun qty(value: Double, decimals: Int) = text.number(value, decimals)

    /** Plain decimal for CSV cells: no grouping, locale decimal mark. */
    fun plain(value: Double, decimals: Int): String = plain(BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP))

    fun plain(value: BigDecimal): String {
        val s = value.stripTrailingZerosSafe().toPlainString()
        val mark = DecimalFormatSymbols.getInstance(text.locale).decimalSeparator
        return if (mark == '.') s else s.replace('.', mark)
    }

    private fun BigDecimal.stripTrailingZerosSafe(): BigDecimal =
        if (signum() == 0) BigDecimal.ZERO else stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
}
