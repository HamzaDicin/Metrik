package com.metrik.app.ui.calculators.form

import com.metrik.app.R
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.concrete.ConcreteCalculator
import com.metrik.domain.calculator.concrete.ConcreteInput
import com.metrik.domain.calculator.concrete.ConcreteShape
import com.metrik.domain.calculator.concrete.MixDesign
import com.metrik.domain.model.CalculatorType

object ConcreteSpec : CalculatorSpec {
    override val type = CalculatorType.CONCRETE

    enum class Shape(val label: Int) {
        FOOTING(R.string.shape_footing), TRAPEZOID(R.string.shape_trapezoid), RECT_COLUMN(R.string.shape_rect_column),
        CIRC_COLUMN(R.string.shape_circ_column), BEAM(R.string.shape_beam), SLAB(R.string.shape_slab),
        RETAINING(R.string.shape_retaining_wall), STAIR(R.string.shape_stair),
    }

    const val SHAPE = "shape"
    const val MIX_MODE = "mixMode"
    const val MIX_PRESET = "mixPreset"
    private const val RATIO = "RATIO"
    private const val DOSAGE = "DOSAGE"
    private const val CUSTOM = "CUSTOM"

    private val presets = mapOf("1:1.5:3" to MixDesign.M20, "1:2:4" to MixDesign.M15, "1:3:6" to MixDesign.M7_5)

    override val choices = listOf(
        ChoiceSpec(SHAPE, R.string.choice_shape, Shape.entries.map { ChoiceOption(it.name, it.label) }, Shape.SLAB.name),
        ChoiceSpec(MIX_MODE, R.string.choice_mix_mode, listOf(ChoiceOption(RATIO, R.string.mix_ratio), ChoiceOption(DOSAGE, R.string.mix_dosage)), RATIO),
        ChoiceSpec(
            MIX_PRESET, R.string.choice_mix_ratio,
            listOf(
                ChoiceOption("1:1.5:3", R.string.mix_1_15_3), ChoiceOption("1:2:4", R.string.mix_1_2_4),
                ChoiceOption("1:3:6", R.string.mix_1_3_6), ChoiceOption(CUSTOM, R.string.mix_custom),
            ),
            "1:2:4",
        ),
    )

    private fun f(shape: Shape, field: String, label: Int, def: String, symbol: String) =
        lengthField("${shape.name}.$field", label, def, symbol, errorId = field)

    private val shapeFields: Map<Shape, List<FieldSpec>> = mapOf(
        Shape.FOOTING to listOf(f(Shape.FOOTING, Field.LENGTH, R.string.field_length, "1.5", "L"), f(Shape.FOOTING, Field.WIDTH, R.string.field_width, "1.5", "W"), f(Shape.FOOTING, Field.HEIGHT, R.string.field_height, "0.4", "H")),
        Shape.TRAPEZOID to listOf(
            f(Shape.TRAPEZOID, Field.LENGTH, R.string.field_length, "2", "L"), f(Shape.TRAPEZOID, Field.WIDTH, R.string.field_width, "2", "W"),
            f(Shape.TRAPEZOID, Field.BASE_HEIGHT, R.string.field_base_height, "0.3", "h1"),
            f(Shape.TRAPEZOID, Field.TOP_LENGTH, R.string.field_top_length, "0.5", "a"), f(Shape.TRAPEZOID, Field.TOP_WIDTH, R.string.field_top_width, "0.5", "b"),
            f(Shape.TRAPEZOID, Field.SLOPE_HEIGHT, R.string.field_slope_height, "0.4", "h2"),
        ),
        Shape.RECT_COLUMN to listOf(f(Shape.RECT_COLUMN, Field.WIDTH, R.string.field_width, "0.3", "b"), f(Shape.RECT_COLUMN, Field.DEPTH, R.string.field_section_depth, "0.3", "d"), f(Shape.RECT_COLUMN, Field.HEIGHT, R.string.field_height, "3", "H")),
        Shape.CIRC_COLUMN to listOf(f(Shape.CIRC_COLUMN, Field.DIAMETER, R.string.field_diameter, "0.4", "D"), f(Shape.CIRC_COLUMN, Field.HEIGHT, R.string.field_height, "3", "H")),
        Shape.BEAM to listOf(f(Shape.BEAM, Field.WIDTH, R.string.field_width, "0.2", "b"), f(Shape.BEAM, Field.DEPTH, R.string.field_section_depth, "0.4", "h"), f(Shape.BEAM, Field.LENGTH, R.string.field_length, "5", "L")),
        Shape.SLAB to listOf(f(Shape.SLAB, Field.LENGTH, R.string.field_length, "5", "L"), f(Shape.SLAB, Field.WIDTH, R.string.field_width, "4", "W"), f(Shape.SLAB, Field.THICKNESS, R.string.field_thickness, "0.15", "T")),
        Shape.RETAINING to listOf(
            f(Shape.RETAINING, Field.LENGTH, R.string.field_length, "10", "L"), f(Shape.RETAINING, Field.HEIGHT, R.string.field_height, "2.5", "H"),
            f(Shape.RETAINING, Field.BASE_THICKNESS, R.string.field_base_thickness, "0.3", "tb"), f(Shape.RETAINING, Field.TOP_THICKNESS, R.string.field_top_thickness, "0.2", "tt"),
        ),
        Shape.STAIR to listOf(
            f(Shape.STAIR, Field.WIDTH, R.string.field_stair_width, "1.2", "w"),
            intField("${Shape.STAIR.name}.${Field.STEPS}", R.string.field_steps, "17", "n", errorId = Field.STEPS),
            f(Shape.STAIR, Field.RISER, R.string.field_riser, "0.17", "R"), f(Shape.STAIR, Field.TREAD, R.string.field_tread, "0.28", "T"),
            f(Shape.STAIR, Field.WAIST, R.string.field_waist, "0.15", "t"),
        ),
    )

    private val count = intField(Field.COUNT, R.string.field_count, "1")
    private val mixC = numberField(Field.MIX_CEMENT, R.string.field_mix_cement, "1")
    private val mixS = numberField(Field.MIX_SAND, R.string.field_mix_sand, "2")
    private val mixG = numberField(Field.MIX_GRAVEL, R.string.field_mix_gravel, "4")
    private val dosage = numberField(Field.DOSAGE, R.string.field_dosage, "350", "kg/m³")
    private val dosageSand = numberField("dosageSand", R.string.field_dosage_sand, "400", "L/m³", errorId = Field.MIX_SAND)
    private val dosageGravel = numberField("dosageGravel", R.string.field_dosage_gravel, "800", "L/m³", errorId = Field.MIX_GRAVEL)
    private val waste = percentField(Field.WASTE, R.string.field_waste, "5")
    private val dry = numberField(Field.DRY_FACTOR, R.string.field_dry_factor, "1.54", "×")
    private val wc = numberField(Field.WATER_CEMENT, R.string.field_water_cement, "0.5")
    private val bag = numberField(Field.BAG_SIZE, R.string.field_bag_size, "50", "kg")

    override val allFields = shapeFields.values.flatten() + listOf(count, mixC, mixS, mixG, dosage, dosageSand, dosageGravel, waste, dry, wc, bag)

    fun shape(form: FormState) = Shape.entries.firstOrNull { it.name == form[SHAPE] } ?: Shape.SLAB

    override fun visibleChoices(form: FormState) = if (form[MIX_MODE] == DOSAGE) choices.take(2) else choices

    override fun visibleFields(form: FormState): List<FieldSpec> = buildList {
        addAll(shapeFields.getValue(shape(form)))
        add(count)
        when {
            form[MIX_MODE] == DOSAGE -> addAll(listOf(dosage, dosageSand, dosageGravel))
            form[MIX_PRESET] == CUSTOM -> addAll(listOf(mixC, mixS, mixG))
        }
        add(waste)
        if (form[MIX_MODE] != DOSAGE) add(dry)
        addAll(listOf(wc, bag))
    }

    private fun shapeOf(form: FormState): ConcreteShape {
        val p = ParsedForm(form)
        val s = shape(form)
        fun m(field: String) = p.meters("${s.name}.$field")
        return when (s) {
            Shape.FOOTING -> ConcreteShape.RectangularFooting(m(Field.LENGTH), m(Field.WIDTH), m(Field.HEIGHT))
            Shape.TRAPEZOID -> ConcreteShape.TrapezoidalFooting(m(Field.LENGTH), m(Field.WIDTH), m(Field.BASE_HEIGHT), m(Field.TOP_LENGTH), m(Field.TOP_WIDTH), m(Field.SLOPE_HEIGHT))
            Shape.RECT_COLUMN -> ConcreteShape.RectangularColumn(m(Field.WIDTH), m(Field.DEPTH), m(Field.HEIGHT))
            Shape.CIRC_COLUMN -> ConcreteShape.CircularColumn(m(Field.DIAMETER), m(Field.HEIGHT))
            Shape.BEAM -> ConcreteShape.Beam(m(Field.WIDTH), m(Field.DEPTH), m(Field.LENGTH))
            Shape.SLAB -> ConcreteShape.Slab(m(Field.LENGTH), m(Field.WIDTH), m(Field.THICKNESS))
            Shape.RETAINING -> ConcreteShape.RetainingWall(m(Field.LENGTH), m(Field.HEIGHT), m(Field.BASE_THICKNESS), m(Field.TOP_THICKNESS))
            Shape.STAIR -> ConcreteShape.Staircase(m(Field.WIDTH), p.int("${s.name}.${Field.STEPS}"), m(Field.RISER), m(Field.TREAD), m(Field.WAIST))
        }
    }

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        val mix: MixDesign = when {
            form[MIX_MODE] == DOSAGE -> MixDesign.Dosage(p.number(Field.DOSAGE), p.number("dosageSand") / 1000.0, p.number("dosageGravel") / 1000.0)
            form[MIX_PRESET] == CUSTOM -> MixDesign.Ratio(p.number(Field.MIX_CEMENT), p.number(Field.MIX_SAND), p.number(Field.MIX_GRAVEL))
            else -> presets[form[MIX_PRESET]] ?: MixDesign.M15
        }
        val input = ConcreteInput(
            shape = shapeOf(form), count = p.int(Field.COUNT), mix = mix,
            dryVolumeFactor = if (form[MIX_MODE] == DOSAGE) 1.54 else p.number(Field.DRY_FACTOR),
            wastePercent = p.number(Field.WASTE), waterCementRatio = p.number(Field.WATER_CEMENT), bagSizeKg = p.number(Field.BAG_SIZE),
        )
        return when (val r = ConcreteCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> {
                val v = r.value
                val bagArg = form[Field.BAG_SIZE]
                CalcResult.Success(
                    CalcOutput(
                        rows = buildList {
                            if (v.wetVolume != v.netWetVolume) add(ResultRow(R.string.res_net_volume, v.netWetVolume, ResultUnit.M3))
                            add(ResultRow(R.string.res_wet_volume, v.wetVolume, ResultUnit.M3, highlight = true))
                            add(ResultRow(R.string.res_dry_volume, v.dryVolume, ResultUnit.M3))
                            add(ResultRow(R.string.res_cement_bags, v.cementBags.toDouble(), ResultUnit.BAGS, highlight = true, labelArg = bagArg))
                            add(ResultRow(R.string.res_cement, v.cementKg, ResultUnit.KG))
                            add(ResultRow(R.string.res_sand, v.sandM3, ResultUnit.M3, highlight = true))
                            add(ResultRow(R.string.res_sand, v.sandTons, ResultUnit.TONNE))
                            add(ResultRow(R.string.res_gravel, v.gravelM3, ResultUnit.M3, highlight = true))
                            add(ResultRow(R.string.res_gravel, v.gravelTons, ResultUnit.TONNE))
                            add(ResultRow(R.string.res_water, v.waterLiters, ResultUnit.LITRE))
                            add(ResultRow(R.string.res_formwork, v.formworkM2, ResultUnit.M2))
                        },
                        materials = v.materials(),
                        warnings = r.warnings,
                    ),
                    r.warnings,
                )
            }
        }
    }

    override fun diagram(form: FormState): DiagramModel {
        val s = shape(form)
        val fields = shapeFields.getValue(s)
        val p = ParsedForm(form)
        val labels = fields.filter { it.symbol != null }.associate { it.symbol!! to form.labelOf(it) }
        fun m(field: String) = p.meters("${s.name}.$field")
        return when (s) {
            Shape.FOOTING -> DiagramModel.Box(DiagramModel.BoxKind.FOOTING, m(Field.LENGTH), m(Field.WIDTH), m(Field.HEIGHT), labels)
            Shape.TRAPEZOID -> DiagramModel.TrapezoidFooting(m(Field.LENGTH), m(Field.BASE_HEIGHT), m(Field.TOP_LENGTH), m(Field.SLOPE_HEIGHT), labels)
            Shape.RECT_COLUMN -> DiagramModel.Box(DiagramModel.BoxKind.COLUMN, m(Field.WIDTH), m(Field.DEPTH), m(Field.HEIGHT),
                mapOf("L" to labels["b"].orEmpty(), "W" to labels["d"].orEmpty(), "H" to labels["H"].orEmpty()))
            Shape.CIRC_COLUMN -> DiagramModel.Cylinder(m(Field.DIAMETER), m(Field.HEIGHT), labels)
            Shape.BEAM -> DiagramModel.Box(DiagramModel.BoxKind.BEAM, m(Field.LENGTH), m(Field.WIDTH), m(Field.DEPTH),
                mapOf("L" to labels["L"].orEmpty(), "W" to labels["b"].orEmpty(), "H" to labels["h"].orEmpty()))
            Shape.SLAB -> DiagramModel.Box(DiagramModel.BoxKind.SLAB, m(Field.LENGTH), m(Field.WIDTH), m(Field.THICKNESS),
                mapOf("L" to labels["L"].orEmpty(), "W" to labels["W"].orEmpty(), "H" to labels["T"].orEmpty()))
            Shape.RETAINING -> DiagramModel.RetainingWall(m(Field.HEIGHT), m(Field.BASE_THICKNESS), m(Field.TOP_THICKNESS), labels)
            Shape.STAIR -> DiagramModel.Stair(p.int("${s.name}.${Field.STEPS}"), m(Field.RISER), m(Field.TREAD), m(Field.WAIST), labels)
        }
    }

    override fun titleRes(form: FormState) = shape(form).label
}
