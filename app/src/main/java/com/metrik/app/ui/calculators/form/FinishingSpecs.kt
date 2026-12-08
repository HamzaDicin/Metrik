package com.metrik.app.ui.calculators.form

import com.metrik.app.R
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.calculator.finishing.PaintCalculator
import com.metrik.domain.calculator.finishing.PaintInput
import com.metrik.domain.calculator.finishing.PlasterCalculator
import com.metrik.domain.calculator.finishing.PlasterInput
import com.metrik.domain.calculator.finishing.Surface
import com.metrik.domain.calculator.finishing.TileLayout
import com.metrik.domain.calculator.finishing.TilingCalculator
import com.metrik.domain.calculator.finishing.TilingInput
import com.metrik.domain.model.CalculatorType

private const val SURFACE = "surface"
private const val FACES = "faces"
private const val WALL = "WALL"
private const val CEILING = "CEILING"

private val surfaceChoice = ChoiceSpec(SURFACE, R.string.choice_surface,
    listOf(ChoiceOption(WALL, R.string.surface_wall), ChoiceOption(CEILING, R.string.surface_ceiling)), WALL)
private val facesChoice = ChoiceSpec(FACES, R.string.choice_faces,
    listOf(ChoiceOption("1", R.string.faces_one), ChoiceOption("2", R.string.faces_two)), "1")

private val surfLength = lengthField(Field.LENGTH, R.string.field_length, "10", "L")
private val surfHeight = lengthField(Field.HEIGHT, R.string.field_height, "3", "H")
private val surfWidth = lengthField("ceiling.width", R.string.field_width, "4", "W", errorId = Field.HEIGHT)

private fun isCeiling(form: FormState) = form[SURFACE] == CEILING

private fun surfaceOf(form: FormState): Surface {
    val p = ParsedForm(form)
    return if (isCeiling(form)) Surface(p.meters(surfLength.id), p.meters(surfWidth.id), p.openings(), 1)
    else Surface(p.meters(surfLength.id), p.meters(surfHeight.id), p.openings(), p.int(FACES))
}

private fun surfaceFields(form: FormState) = if (isCeiling(form)) listOf(surfLength, surfWidth) else listOf(surfLength, surfHeight)

private fun surfaceChoices(form: FormState) = if (isCeiling(form)) listOf(surfaceChoice) else listOf(surfaceChoice, facesChoice)

private fun surfaceDiagram(form: FormState): DiagramModel {
    val p = ParsedForm(form)
    return if (isCeiling(form)) {
        DiagramModel.Box(DiagramModel.BoxKind.SLAB, p.meters(surfLength.id), p.meters(surfWidth.id), Double.NaN,
            mapOf("L" to form.labelOf(surfLength), "W" to form.labelOf(surfWidth)))
    } else {
        DiagramModel.Wall(p.meters(surfLength.id), p.meters(surfHeight.id), p.openings().map { it.widthM to it.heightM }, null, null,
            mapOf("L" to form.labelOf(surfLength), "H" to form.labelOf(surfHeight)))
    }
}

object PlasterSpec : CalculatorSpec {
    override val type = CalculatorType.PLASTER
    override val usesOpenings = true
    private const val MORTAR = "mortar"

    override val choices = listOf(surfaceChoice, facesChoice, ChoiceSpec(MORTAR, R.string.choice_mortar, MORTAR_MIXES, "4"))

    private val thickness = lengthField(Field.THICKNESS, R.string.field_plaster_thickness, "15", "t", unit = LengthUnit.MM, domainUnit = LengthUnit.MM)
    private val dry = numberField(Field.DRY_FACTOR, R.string.field_dry_factor, "1.27", "×")
    private val waste = percentField(Field.WASTE, R.string.field_waste, "5")
    private val bag = numberField(Field.BAG_SIZE, R.string.field_bag_size, "50", "kg")

    override val allFields = listOf(surfLength, surfHeight, surfWidth, thickness, dry, waste, bag)
    override fun visibleChoices(form: FormState) = surfaceChoices(form) + choices.last()
    override fun visibleFields(form: FormState) = surfaceFields(form) + listOf(thickness, dry, waste, bag)

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        val thickMm = p.meters(thickness.id, LengthUnit.MM) * 1000.0
        val input = PlasterInput(surfaceOf(form), thickMm, p.number(MORTAR), p.number(dry.id), p.number(waste.id), p.number(bag.id))
        return when (val r = PlasterCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> {
                val v = r.value
                CalcResult.Success(CalcOutput(listOf(
                    ResultRow(R.string.res_net_area, v.netAreaM2, ResultUnit.M2, highlight = true),
                    ResultRow(R.string.res_wet_volume, v.wetVolumeM3, ResultUnit.M3),
                    ResultRow(R.string.res_dry_volume, v.dryVolumeM3, ResultUnit.M3),
                    ResultRow(R.string.res_cement_bags, v.cementBags.toDouble(), ResultUnit.BAGS, highlight = true, labelArg = form[bag.id]),
                    ResultRow(R.string.res_cement, v.cementKg, ResultUnit.KG),
                    ResultRow(R.string.res_sand, v.sandM3, ResultUnit.M3, highlight = true),
                ), v.materials(), r.warnings), r.warnings)
            }
        }
    }

    override fun diagram(form: FormState) = surfaceDiagram(form)
    override fun titleRes(form: FormState) = if (isCeiling(form)) R.string.title_plaster_ceiling else R.string.title_plaster_wall
}

object PaintSpec : CalculatorSpec {
    override val type = CalculatorType.PAINTING
    override val usesOpenings = true
    private const val PRIMER = "primer"

    override val choices = listOf(surfaceChoice, facesChoice,
        ChoiceSpec(PRIMER, R.string.choice_primer, listOf(ChoiceOption("true", R.string.yes), ChoiceOption("false", R.string.no)), "true"))

    private val coats = intField(Field.COATS, R.string.field_coats, "2")
    private val coverage = numberField(Field.COVERAGE, R.string.field_coverage, "10", "m²/L")
    private val primerCoverage = numberField(Field.PRIMER_COVERAGE, R.string.field_primer_coverage, "12", "m²/L")
    private val bucket = numberField(Field.BUCKET_SIZE, R.string.field_bucket, "20", "L")
    private val waste = percentField(Field.WASTE, R.string.field_waste, "5")

    override val allFields = listOf(surfLength, surfHeight, surfWidth, coats, coverage, primerCoverage, bucket, waste)
    override fun visibleChoices(form: FormState) = surfaceChoices(form) + choices.last()
    override fun visibleFields(form: FormState) = surfaceFields(form) + listOf(coats, coverage) +
        (if (form[PRIMER] == "true") listOf(primerCoverage) else emptyList()) + listOf(bucket, waste)

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        val primer = p.bool(PRIMER)
        val input = PaintInput(surfaceOf(form), p.int(coats.id), p.number(coverage.id), primer,
            if (primer) p.number(primerCoverage.id) else 12.0, 1, p.number(bucket.id), p.number(waste.id))
        return when (val r = PaintCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> {
                val v = r.value
                val rows = buildList {
                    add(ResultRow(R.string.res_net_area, v.netAreaM2, ResultUnit.M2, highlight = true))
                    add(ResultRow(R.string.res_paint, v.paintLiters, ResultUnit.LITRE))
                    add(ResultRow(R.string.res_paint_buckets, v.paintBuckets.toDouble(), ResultUnit.BUCKETS, highlight = true, labelArg = form[bucket.id]))
                    if (primer) {
                        add(ResultRow(R.string.res_primer, v.primerLiters, ResultUnit.LITRE))
                        add(ResultRow(R.string.res_primer_buckets, v.primerBuckets.toDouble(), ResultUnit.BUCKETS, highlight = true, labelArg = form[bucket.id]))
                    }
                }
                CalcResult.Success(CalcOutput(rows, v.materials().filter { it.quantity > 0 }, r.warnings), r.warnings)
            }
        }
    }

    override fun diagram(form: FormState) = surfaceDiagram(form)
    override fun titleRes(form: FormState) = if (isCeiling(form)) R.string.title_paint_ceiling else R.string.title_paint_wall
}

object TilingSpec : CalculatorSpec {
    override val type = CalculatorType.TILING
    private const val LAYOUT = "layout"

    override val choices = listOf(ChoiceSpec(LAYOUT, R.string.choice_layout,
        listOf(ChoiceOption(TileLayout.STRAIGHT.name, R.string.layout_straight), ChoiceOption(TileLayout.DIAGONAL.name, R.string.layout_diagonal)),
        TileLayout.STRAIGHT.name))

    private val length = lengthField(Field.LENGTH, R.string.field_room_length, "5", "L")
    private val width = lengthField(Field.WIDTH, R.string.field_room_width, "4", "W")
    private val tileL = lengthField(Field.TILE_LENGTH, R.string.field_tile_length, "60", "a", unit = LengthUnit.CM, domainUnit = LengthUnit.CM)
    private val tileW = lengthField(Field.TILE_WIDTH, R.string.field_tile_width, "60", "b", unit = LengthUnit.CM, domainUnit = LengthUnit.CM)
    private val gap = lengthField(Field.GROUT_GAP, R.string.field_grout_gap, "3", unit = LengthUnit.MM, domainUnit = LengthUnit.MM)
    private val tileT = lengthField(Field.TILE_THICKNESS, R.string.field_tile_thickness, "8", unit = LengthUnit.MM, domainUnit = LengthUnit.MM)
    private val waste = percentField(Field.WASTE, R.string.field_waste, "", optional = true, helper = R.string.helper_tile_waste)
    private val box = numberField(Field.BOX_COVERAGE, R.string.field_box_coverage, "1.44", "m²")
    private val adhesive = numberField(Field.ADHESIVE_RATE, R.string.field_adhesive_rate, "5", "kg/m²")
    private val bag = numberField(Field.BAG_SIZE, R.string.field_adhesive_bag, "25", "kg")

    override val allFields = listOf(length, width, tileL, tileW, gap, tileT, waste, box, adhesive, bag)
    override fun visibleFields(form: FormState) = allFields

    private fun layout(form: FormState) = TileLayout.entries.firstOrNull { it.name == form[LAYOUT] } ?: TileLayout.STRAIGHT

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        val input = TilingInput(
            p.meters(length.id), p.meters(width.id),
            p.meters(tileL.id, LengthUnit.CM) * 100, p.meters(tileW.id, LengthUnit.CM) * 100,
            p.meters(gap.id, LengthUnit.MM) * 1000, p.meters(tileT.id, LengthUnit.MM) * 1000,
            layout(form), p.optionalNumber(waste.id), p.number(box.id), p.number(adhesive.id), p.number(bag.id),
        )
        return when (val r = TilingCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> {
                val v = r.value
                CalcResult.Success(CalcOutput(listOf(
                    ResultRow(R.string.res_floor_area, v.areaM2, ResultUnit.M2),
                    ResultRow(R.string.res_order_area, v.orderAreaM2, ResultUnit.M2, highlight = true, labelArg = plainPercent(v.wastePercent)),
                    ResultRow(R.string.res_tiles, v.tiles.toDouble(), ResultUnit.PIECES, highlight = true),
                    ResultRow(R.string.res_boxes, v.boxes.toDouble(), ResultUnit.BOXES, highlight = true),
                    ResultRow(R.string.res_adhesive, v.adhesiveKg, ResultUnit.KG),
                    ResultRow(R.string.res_adhesive_bags, v.adhesiveBags.toDouble(), ResultUnit.BAGS, labelArg = form[bag.id]),
                    ResultRow(R.string.res_grout, v.groutKg, ResultUnit.KG),
                ), v.materials(), r.warnings), r.warnings)
            }
        }
    }

    private fun plainPercent(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

    override fun diagram(form: FormState): DiagramModel {
        val p = ParsedForm(form)
        return DiagramModel.Tiles(p.meters(length.id), p.meters(width.id), p.meters(tileL.id, LengthUnit.CM), p.meters(tileW.id, LengthUnit.CM),
            layout(form) == TileLayout.DIAGONAL,
            mapOf("L" to form.labelOf(length), "W" to form.labelOf(width), "a" to form.labelOf(tileL), "b" to form.labelOf(tileW)))
    }

    override fun titleRes(form: FormState) = R.string.title_tiling
}
