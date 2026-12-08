package com.metrik.app.ui.calculators.form

import androidx.annotation.StringRes
import com.metrik.app.ui.common.parseDecimal
import com.metrik.app.ui.common.plainNumber
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.Opening
import com.metrik.domain.calculator.convert.Converter
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.model.UnitSystem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One door/window row, kept as typed text. */
@Serializable
data class OpeningText(val width: String = "", val height: String = "", val count: String = "1")

/**
 * Everything the user typed in a calculator, as text, plus the unit chosen for
 * each length field (`"<id>.unit"`). Stored as JSON in the BOQ item so it can
 * be reopened and edited exactly as entered.
 */
@Serializable
data class FormState(
    val values: Map<String, String> = emptyMap(),
    val openings: List<OpeningText> = emptyList(),
) {
    operator fun get(id: String): String = values[id].orEmpty()
    fun with(id: String, value: String) = copy(values = values + (id to value))
    fun unit(id: String): LengthUnit? = values["$id$UNIT_SUFFIX"]?.let { n -> LengthUnit.entries.firstOrNull { it.name == n } }

    fun toJson(): String = JSON.encodeToString(serializer(), this)

    companion object {
        const val UNIT_SUFFIX = ".unit"
        const val OPENING_UNIT = "opening"
        private val JSON = Json { ignoreUnknownKeys = true }
        fun fromJson(json: String?): FormState? = json?.let { runCatching { JSON.decodeFromString(serializer(), it) }.getOrNull() }
    }
}

enum class FieldKind { LENGTH, NUMBER, PERCENT, INTEGER }

/**
 * @param id matches the calculator's [com.metrik.domain.calculator.common.Field] id
 *   so validation errors land under the right input.
 * @param default value in [metricUnit] for LENGTH fields.
 * @param suffix fixed unit text for NUMBER fields (e.g. "kg/m³").
 */
data class FieldSpec(
    val id: String,
    @StringRes val label: Int,
    val kind: FieldKind,
    val default: String,
    val metricUnit: LengthUnit = LengthUnit.M,
    val imperialUnit: LengthUnit = if (metricUnit == LengthUnit.M) LengthUnit.FT else LengthUnit.IN,
    val suffix: String? = null,
    /** Short symbol shown in the diagram, e.g. "L". */
    val symbol: String? = null,
    /** Domain validation id, when it differs from the form key (e.g. "slab.length" → "length"). */
    val errorId: String = id,
    /** Optional fields may be left blank (the calculator then uses its default). */
    val optional: Boolean = false,
    @StringRes val helper: Int? = null,
    /** Unit the domain calculator receives this length in (for range messages). */
    val domainUnit: LengthUnit = LengthUnit.M,
)

data class ChoiceOption(val value: String, @StringRes val label: Int)

data class ChoiceSpec(val id: String, @StringRes val label: Int, val options: List<ChoiceOption>, val default: String)

/** Value conversions applied to the text form before a calculation. */
class ParsedForm(val form: FormState) {
    /** Length in metres; NaN when empty or not a number (reported as "enter a number"). */
    fun meters(id: String, fallbackUnit: LengthUnit = LengthUnit.M): Double {
        val v = parseDecimal(form[id])
        val unit = form.unit(id) ?: fallbackUnit
        return Converter.convert(v, unit, LengthUnit.M)
    }

    /** Blank optional length → null (use the calculator's default). */
    fun optionalMeters(id: String, fallbackUnit: LengthUnit = LengthUnit.M): Double? =
        if (form[id].isBlank()) null else meters(id, fallbackUnit)

    fun number(id: String): Double = parseDecimal(form[id])
    fun optionalNumber(id: String): Double? = if (form[id].isBlank()) null else number(id)
    fun int(id: String): Int = parseDecimal(form[id]).let { if (it.isNaN() || it % 1.0 != 0.0) 0 else it.toInt() }
    fun choice(id: String): String = form[id]
    fun bool(id: String): Boolean = form[id] == "true"

    fun openings(): List<Opening> {
        val unit = form.unit(FormState.OPENING_UNIT) ?: LengthUnit.M
        return form.openings.map {
            Opening(
                Converter.convert(parseDecimal(it.width), unit, LengthUnit.M),
                Converter.convert(parseDecimal(it.height), unit, LengthUnit.M),
                parseDecimal(it.count).let { c -> if (c.isNaN() || c % 1.0 != 0.0) 0 else c.toInt() },
            )
        }
    }
}

/** Units used to display results; imperial equivalents are shown when chosen. */
enum class ResultUnit { M3, M2, M, KG, TONNE, LITRE, BAGS, PIECES, BARS, BUCKETS, BOXES, SHEETS, TRUCKS, PER_M2, FACTOR, KG_PER_M }

data class ResultRow(@StringRes val label: Int, val value: Double, val unit: ResultUnit, val highlight: Boolean = false, val labelArg: String? = null)

/** Output of one calculator run, ready for display and for saving to the BOQ. */
data class CalcOutput(
    val rows: List<ResultRow>,
    val materials: List<MaterialLine>,
    val warnings: List<CalcWarning> = emptyList(),
)

/** Initial form for a calculator: defaults in the user's unit system. */
fun initialForm(fields: List<FieldSpec>, choices: List<ChoiceSpec>, units: UnitSystem, extra: Map<String, String> = emptyMap()): FormState {
    val values = mutableMapOf<String, String>()
    choices.forEach { values[it.id] = it.default }
    fields.forEach { f ->
        if (f.kind == FieldKind.LENGTH) {
            val unit = if (units == UnitSystem.IMPERIAL) f.imperialUnit else f.metricUnit
            val v = parseDecimal(f.default)
            values[f.id] = if (unit == f.metricUnit) f.default else plainNumber(Converter.convert(v, f.metricUnit, unit), 3)
            values[f.id + FormState.UNIT_SUFFIX] = unit.name
        } else {
            values[f.id] = f.default
        }
    }
    values[FormState.OPENING_UNIT + FormState.UNIT_SUFFIX] = if (units == UnitSystem.IMPERIAL) LengthUnit.FT.name else LengthUnit.M.name
    return FormState(values + extra)
}
