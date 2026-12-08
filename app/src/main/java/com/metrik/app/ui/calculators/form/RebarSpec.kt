package com.metrik.app.ui.calculators.form

import com.metrik.app.R
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.calculator.rebar.Rebar
import com.metrik.domain.calculator.rebar.RebarCalculator
import com.metrik.domain.calculator.rebar.RebarElement
import com.metrik.domain.calculator.rebar.RebarInput
import com.metrik.domain.calculator.rebar.RebarResult
import com.metrik.domain.model.CalculatorType

object RebarSpec : CalculatorSpec {
    override val type = CalculatorType.REBAR

    enum class Element(val label: Int) {
        STRAIGHT(R.string.rebar_straight), STIRRUPS(R.string.rebar_stirrups), MESH(R.string.rebar_mesh), CAGE(R.string.rebar_cage),
    }

    const val ELEMENT = "element"
    const val MAIN_D = "mainDiameter"
    const val SECOND_D = "secondDiameter"

    private val diameters = Rebar.STANDARD_DIAMETERS.map { ChoiceOption(it.toString(), R.string.diameter_option) }

    override val choices = listOf(
        ChoiceSpec(ELEMENT, R.string.choice_rebar_element, Element.entries.map { ChoiceOption(it.name, it.label) }, Element.STRAIGHT.name),
        ChoiceSpec(MAIN_D, R.string.choice_main_diameter, diameters, "12"),
        ChoiceSpec(SECOND_D, R.string.choice_second_diameter, diameters, "8"),
    )

    private val straightLength = lengthField("straight.length", R.string.field_bar_length, "6", "L", errorId = Field.BAR_LENGTH)
    private val straightCount = intField("straight.count", R.string.field_bar_count, "10", errorId = Field.COUNT)
    private val lap = lengthField(Field.LAP, R.string.field_lap, "", unit = LengthUnit.CM, optional = true, helper = R.string.helper_lap_auto)
    private val hook = lengthField(Field.HOOK, R.string.field_hook, "", unit = LengthUnit.CM, optional = true, helper = R.string.helper_hook_auto)
    private val memberWidth = lengthField("member.width", R.string.field_section_width, "0.3", "b", unit = LengthUnit.M, errorId = Field.WIDTH)
    private val memberDepth = lengthField("member.depth", R.string.field_section_depth, "0.5", "h", errorId = Field.DEPTH)
    private val memberLength = lengthField("member.length", R.string.field_member_length, "5", "L", errorId = Field.LENGTH)
    private val cover = lengthField(Field.COVER, R.string.field_cover, "2.5", "c", unit = LengthUnit.CM)
    private val spacing = lengthField(Field.SPACING, R.string.field_link_spacing, "15", "s", unit = LengthUnit.CM)
    private val meshX = lengthField("mesh.lx", R.string.field_mesh_lx, "5", "Lx", errorId = Field.LENGTH)
    private val meshY = lengthField("mesh.ly", R.string.field_mesh_ly, "4", "Ly", errorId = Field.WIDTH)
    private val mainSpacing = lengthField("mesh.mainSpacing", R.string.field_main_spacing, "15", "s1", unit = LengthUnit.CM, errorId = Field.SPACING)
    private val distSpacing = lengthField(Field.DIST_SPACING, R.string.field_dist_spacing, "20", "s2", unit = LengthUnit.CM)
    private val longCount = intField("cage.count", R.string.field_long_bars, "4", errorId = Field.COUNT)
    private val anchorage = lengthField(Field.ANCHORAGE, R.string.field_anchorage, "0.6", errorId = Field.ANCHORAGE)
    private val quantity = intField("quantity", R.string.field_elements, "1", errorId = Field.COUNT)
    private val waste = percentField(Field.WASTE, R.string.field_waste, "5")
    private val stock = lengthField(Field.STOCK_LENGTH, R.string.field_stock_length, "12")

    override val allFields = listOf(straightLength, straightCount, lap, hook, memberWidth, memberDepth, memberLength, cover, spacing,
        meshX, meshY, mainSpacing, distSpacing, longCount, anchorage, quantity, waste, stock)

    fun element(form: FormState) = Element.entries.firstOrNull { it.name == form[ELEMENT] } ?: Element.STRAIGHT

    override fun visibleChoices(form: FormState) = when (element(form)) {
        Element.STRAIGHT, Element.STIRRUPS -> choices.take(2)
        else -> choices
    }

    override fun visibleFields(form: FormState): List<FieldSpec> = when (element(form)) {
        Element.STRAIGHT -> listOf(straightLength, straightCount, lap)
        Element.STIRRUPS -> listOf(memberWidth, memberDepth, memberLength, cover, spacing, hook)
        Element.MESH -> listOf(meshX, meshY, cover, mainSpacing, distSpacing, lap)
        Element.CAGE -> listOf(memberLength, memberWidth, memberDepth, cover, longCount, anchorage, spacing, lap)
    } + listOf(quantity, waste, stock)

    private fun elementOf(form: FormState): RebarElement {
        val p = ParsedForm(form)
        val d1 = p.number(MAIN_D)
        val d2 = p.number(SECOND_D)
        val lapM = p.optionalMeters(Field.LAP, LengthUnit.CM)
        fun m(f: FieldSpec) = p.meters(f.id, f.metricUnit)
        return when (element(form)) {
            Element.STRAIGHT -> RebarElement.StraightBars(d1, m(straightLength), p.int(straightCount.id), lapM)
            Element.STIRRUPS -> RebarElement.Stirrups(d1, m(memberWidth), m(memberDepth), m(cover), m(memberLength), m(spacing), p.optionalMeters(Field.HOOK, LengthUnit.CM))
            Element.MESH -> RebarElement.SlabMesh(m(meshX), m(meshY), m(cover), d1, m(mainSpacing), d2, m(distSpacing), lapM)
            Element.CAGE -> RebarElement.Cage(m(memberLength), m(memberWidth), m(memberDepth), m(cover), d1, p.int(longCount.id), m(anchorage), d2, m(spacing), lapM)
        }
    }

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        val input = RebarInput(elementOf(form), p.int(quantity.id), p.number(Field.WASTE), p.meters(Field.STOCK_LENGTH))
        return when (val r = RebarCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> CalcResult.Success(CalcOutput(rows(r.value, form[Field.STOCK_LENGTH]), r.value.materials(), r.warnings), r.warnings)
        }
    }

    private fun rows(v: RebarResult, stock: String) = buildList {
        v.byDiameter.forEach { line ->
            val d = RebarResult.diameterSpec(line.diameterMm)
            add(ResultRow(R.string.res_rebar_length_d, line.totalLengthM, ResultUnit.M, labelArg = d))
            add(ResultRow(R.string.res_rebar_bars_d, line.stockBars.toDouble(), ResultUnit.BARS, highlight = true, labelArg = d))
            add(ResultRow(R.string.res_rebar_weight_d, line.weightKg, ResultUnit.KG, labelArg = d))
        }
        if (v.byDiameter.size > 1) {
            add(ResultRow(R.string.res_total_length, v.totalLengthM, ResultUnit.M))
            add(ResultRow(R.string.res_total_bars, v.totalStockBars.toDouble(), ResultUnit.BARS, labelArg = stock))
        }
        add(ResultRow(R.string.res_total_weight, v.totalWeightKg, ResultUnit.KG, highlight = true))
        add(ResultRow(R.string.res_total_weight, v.totalTons, ResultUnit.TONNE))
    }

    override fun diagram(form: FormState): DiagramModel {
        val p = ParsedForm(form)
        fun m(f: FieldSpec) = p.meters(f.id, f.metricUnit)
        fun l(vararg f: FieldSpec) = f.filter { it.symbol != null }.associate { it.symbol!! to form.labelOf(it) }
        return when (element(form)) {
            Element.STRAIGHT -> DiagramModel.StraightBar(m(straightLength), l(straightLength) + ("Ø" to "Ø${form[MAIN_D]}"))
            Element.STIRRUPS -> DiagramModel.Stirrup(m(memberWidth), m(memberDepth), m(cover), l(memberWidth, memberDepth, cover, spacing) + ("Ø" to "Ø${form[MAIN_D]}"))
            Element.MESH -> DiagramModel.Mesh(m(meshX), m(meshY), m(mainSpacing), m(distSpacing), l(meshX, meshY, mainSpacing, distSpacing))
            Element.CAGE -> DiagramModel.Cage(m(memberWidth), m(memberDepth), p.int(longCount.id),
                l(memberWidth, memberDepth, cover) + ("Ø" to "${form[longCount.id]} Ø${form[MAIN_D]} + Ø${form[SECOND_D]}"))
        }
    }

    override fun titleRes(form: FormState) = element(form).label
}
