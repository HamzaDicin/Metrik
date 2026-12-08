package com.metrik.app.ui.calculators.form

import com.metrik.app.R
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.calculator.roofing.RoofType
import com.metrik.domain.calculator.roofing.RoofingCalculator
import com.metrik.domain.calculator.roofing.RoofingInput
import com.metrik.domain.model.CalculatorType

object RoofingSpec : CalculatorSpec {
    override val type = CalculatorType.ROOFING
    private const val ROOF = "roof"

    override val choices = listOf(ChoiceSpec(ROOF, R.string.choice_roof,
        listOf(ChoiceOption(RoofType.GABLE.name, R.string.roof_gable), ChoiceOption(RoofType.MONO_PITCH.name, R.string.roof_mono)), RoofType.GABLE.name))

    private val length = lengthField(Field.LENGTH, R.string.field_building_length, "12", "L")
    private val width = lengthField(Field.WIDTH, R.string.field_building_width, "8", "W")
    private val pitch = numberField(Field.PITCH, R.string.field_pitch, "15", "°")
    private val overhang = lengthField(Field.OVERHANG, R.string.field_overhang, "0.5", "o")
    private val sheetL = lengthField(Field.SHEET_LENGTH, R.string.field_sheet_length, "3")
    private val sheetW = lengthField(Field.SHEET_WIDTH, R.string.field_sheet_width, "90", unit = LengthUnit.CM)
    private val side = lengthField(Field.SIDE_OVERLAP, R.string.field_side_overlap, "7.6", unit = LengthUnit.CM)
    private val end = lengthField(Field.END_OVERLAP, R.string.field_end_overlap, "15", unit = LengthUnit.CM)
    private val ridgeL = lengthField(Field.RIDGE_LENGTH, R.string.field_ridge_length, "1.8")
    private val ridgeO = lengthField(Field.RIDGE_OVERLAP, R.string.field_ridge_overlap, "15", unit = LengthUnit.CM)
    private val waste = percentField(Field.WASTE, R.string.field_waste, "5")

    override val allFields = listOf(length, width, pitch, overhang, sheetL, sheetW, side, end, ridgeL, ridgeO, waste)
    override fun visibleFields(form: FormState) = allFields

    private fun roof(form: FormState) = RoofType.entries.firstOrNull { it.name == form[ROOF] } ?: RoofType.GABLE

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        fun m(f: FieldSpec) = p.meters(f.id, f.metricUnit)
        val input = RoofingInput(roof(form), m(length), m(width), p.number(pitch.id), m(overhang), m(sheetL), m(sheetW),
            m(side), m(end), m(ridgeL), m(ridgeO), p.number(waste.id))
        return when (val r = RoofingCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> {
                val v = r.value
                val rows = buildList {
                    add(ResultRow(R.string.res_plan_area, v.planAreaM2, ResultUnit.M2))
                    add(ResultRow(R.string.res_slope_factor, v.slopeMultiplier, ResultUnit.FACTOR))
                    add(ResultRow(R.string.res_roof_area, v.roofAreaM2, ResultUnit.M2, highlight = true))
                    add(ResultRow(R.string.res_rafter, v.rafterLengthM, ResultUnit.M))
                    add(ResultRow(R.string.res_sheets_across, v.sheetsAcross.toDouble(), ResultUnit.SHEETS))
                    add(ResultRow(R.string.res_sheets_down, v.sheetsDown.toDouble(), ResultUnit.SHEETS))
                    add(ResultRow(R.string.res_sheets, v.sheets.toDouble(), ResultUnit.SHEETS, highlight = true))
                    if (v.ridgeCaps > 0) {
                        add(ResultRow(R.string.res_ridge_length, v.ridgeLengthM, ResultUnit.M))
                        add(ResultRow(R.string.res_ridge_caps, v.ridgeCaps.toDouble(), ResultUnit.PIECES, highlight = true))
                    }
                }
                CalcResult.Success(CalcOutput(rows, v.materials().filter { it.quantity > 0 }, r.warnings), r.warnings)
            }
        }
    }

    override fun diagram(form: FormState): DiagramModel {
        val p = ParsedForm(form)
        return DiagramModel.Roof(roof(form) == RoofType.GABLE, p.meters(width.id), p.number(pitch.id),
            mapOf("W" to form.labelOf(width), "L" to form.labelOf(length), "α" to form.labelOf(pitch), "o" to form.labelOf(overhang)))
    }

    override fun titleRes(form: FormState) = if (roof(form) == RoofType.GABLE) R.string.roof_gable else R.string.roof_mono
}
