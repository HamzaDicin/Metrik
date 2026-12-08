package com.metrik.app.ui.calculators.form

import androidx.annotation.StringRes
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.model.CalculatorType

/**
 * Declarative description of one calculator screen: its inputs, how they map
 * to the domain calculator, what results to show and what to draw.
 */
interface CalculatorSpec {
    val type: CalculatorType
    /** Every field the calculator can show, across all modes (used for defaults). */
    val allFields: List<FieldSpec>
    val choices: List<ChoiceSpec>
    val usesOpenings: Boolean get() = false

    fun visibleChoices(form: FormState): List<ChoiceSpec> = choices
    fun visibleFields(form: FormState): List<FieldSpec>
    fun compute(form: FormState): CalcResult<CalcOutput>
    fun diagram(form: FormState): DiagramModel

    /** Default BOQ line title for the current mode. */
    @StringRes fun titleRes(form: FormState): Int
}

/** Text like "5 m" or "350 kg/m³" for diagram labels. */
internal fun FormState.labelOf(field: FieldSpec): String {
    val v = this[field.id].ifBlank { "?" }
    return when (field.kind) {
        FieldKind.LENGTH -> "$v ${(unit(field.id) ?: field.metricUnit).symbol}"
        FieldKind.PERCENT -> "$v %"
        else -> field.suffix?.let { "$v $it" } ?: v
    }
}

internal fun ParsedForm.metersOrNaN(f: FieldSpec): Double = meters(f.id, f.metricUnit)


internal fun lengthField(
    id: String, label: Int, def: String, symbol: String? = null, unit: LengthUnit = LengthUnit.M, errorId: String = id,
    optional: Boolean = false, helper: Int? = null, domainUnit: LengthUnit = LengthUnit.M,
) = FieldSpec(id, label, FieldKind.LENGTH, def, unit, if (unit == LengthUnit.M) LengthUnit.FT else LengthUnit.IN, null, symbol, errorId, optional, helper, domainUnit)

internal fun numberField(id: String, label: Int, def: String, suffix: String? = null, errorId: String = id, optional: Boolean = false, helper: Int? = null) =
    FieldSpec(id, label, FieldKind.NUMBER, def, suffix = suffix, errorId = errorId, optional = optional, helper = helper)

internal fun percentField(id: String, label: Int, def: String, errorId: String = id, optional: Boolean = false, helper: Int? = null) =
    FieldSpec(id, label, FieldKind.PERCENT, def, suffix = "%", errorId = errorId, optional = optional, helper = helper)

internal fun intField(id: String, label: Int, def: String, symbol: String? = null, errorId: String = id) =
    FieldSpec(id, label, FieldKind.INTEGER, def, symbol = symbol, errorId = errorId)
