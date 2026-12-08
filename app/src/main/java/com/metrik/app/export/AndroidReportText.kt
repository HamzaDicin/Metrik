package com.metrik.app.export

import android.content.Context
import androidx.core.os.ConfigurationCompat
import com.metrik.app.R
import com.metrik.app.ui.common.labelRes
import com.metrik.app.ui.calculators.titleRes
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.MaterialUnit
import com.metrik.domain.export.ReportLabel
import com.metrik.domain.export.ReportText
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.PackUnit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Report texts read from a localized [Context] (an Activity, so it follows the
 * in-app language even where the application context does not).
 */
class AndroidReportText(private val context: Context) : ReportText {

    override val locale: Locale = ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()

    private fun s(id: Int, vararg args: Any) = context.getString(id, *args)

    override fun label(key: ReportLabel, vararg args: Any): String = when (key) {
        ReportLabel.TITLE_ESTIMATE -> s(R.string.rpt_title_estimate)
        ReportLabel.TITLE_TAKEOFF -> s(R.string.rpt_title_takeoff)
        ReportLabel.CLIENT -> s(R.string.rpt_client)
        ReportLabel.LOCATION -> s(R.string.rpt_location)
        ReportLabel.DATE -> s(R.string.rpt_date)
        ReportLabel.CURRENCY -> s(R.string.rpt_currency)
        ReportLabel.TAX_ID -> s(R.string.rpt_tax_id, *args)
        ReportLabel.SECTION_BOQ -> s(R.string.rpt_section_boq)
        ReportLabel.SECTION_MATERIALS -> s(R.string.rpt_section_materials)
        ReportLabel.SECTION_SUMMARY -> s(R.string.rpt_section_summary)
        ReportLabel.NOTES -> s(R.string.rpt_notes)
        ReportLabel.COL_REF -> s(R.string.rpt_col_ref)
        ReportLabel.COL_DESCRIPTION -> s(R.string.rpt_col_description)
        ReportLabel.COL_QUANTITY -> s(R.string.rpt_col_quantity)
        ReportLabel.COL_UNIT -> s(R.string.rpt_col_unit)
        ReportLabel.COL_UNIT_PRICE -> s(R.string.rpt_col_unit_price)
        ReportLabel.COL_AMOUNT -> s(R.string.rpt_col_amount)
        ReportLabel.COL_MATERIAL -> s(R.string.rpt_col_material)
        ReportLabel.COL_TO_BUY -> s(R.string.rpt_col_to_buy)
        ReportLabel.LABOR_PERCENT -> s(R.string.cost_labor_pct, *args)
        ReportLabel.LABOR -> s(R.string.cost_labor)
        ReportLabel.MATERIALS_TOTAL -> s(R.string.cost_materials)
        ReportLabel.SUBTOTAL -> s(R.string.cost_subtotal)
        ReportLabel.CONTINGENCY -> s(R.string.cost_contingency, *args)
        ReportLabel.TOTAL_BEFORE_TAX -> s(R.string.cost_before_tax)
        ReportLabel.TAX -> s(R.string.cost_tax, *args)
        ReportLabel.GRAND_TOTAL -> s(R.string.cost_total)
        ReportLabel.NOT_PRICED -> s(R.string.rpt_not_priced)
        ReportLabel.UNPRICED_NOTE -> (args[0] as Int).let { n -> context.resources.getQuantityString(R.plurals.unpriced_note, n, n) }
        ReportLabel.CONCRETE_INFO_NOTE -> s(R.string.rpt_concrete_note)
        ReportLabel.AMOUNT_IN_WORDS -> s(R.string.rpt_amount_in_words, *args)
        ReportLabel.PAGE -> s(R.string.rpt_page, *args)
        ReportLabel.GENERATED_WITH -> s(R.string.rpt_generated_with)
        ReportLabel.EMPTY_BOQ -> s(R.string.rpt_empty_boq)
    }

    override fun phase(phase: WorkPhase): String = s(phase.titleRes)

    override fun material(type: MaterialType, spec: String): String {
        val base = s(type.labelRes)
        return when {
            spec.isEmpty() -> base
            type == MaterialType.REBAR -> "$base Ø$spec"
            else -> "$base $spec"
        }
    }

    override fun unit(unit: MaterialUnit): String = when (unit) {
        MaterialUnit.KG -> "kg"
        MaterialUnit.M3 -> "m³"
        MaterialUnit.M2 -> "m²"
        MaterialUnit.M -> "m"
        MaterialUnit.L -> "L"
        MaterialUnit.PCS -> s(R.string.unit_pcs)
    }

    override fun pack(unit: PackUnit): String = s(
        when (unit) {
            PackUnit.BAG -> R.string.pack_short_bag
            PackUnit.M3 -> R.string.pack_short_m3
            PackUnit.M2 -> R.string.pack_short_m2
            PackUnit.TON -> R.string.pack_short_ton
            PackUnit.KG -> R.string.pack_short_kg
            PackUnit.PIECE -> R.string.pack_short_piece
            PackUnit.LITRE -> R.string.pack_short_litre
            PackUnit.BUCKET -> R.string.pack_short_bucket
            PackUnit.BAR -> R.string.pack_short_bar
            PackUnit.BOX -> R.string.pack_short_box
        },
    )

    override fun date(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
}
