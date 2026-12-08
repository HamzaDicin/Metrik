package com.metrik.app.ui.calculators.form

import com.metrik.app.R
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.calculator.masonry.BlockPreset
import com.metrik.domain.calculator.masonry.BlockSize
import com.metrik.domain.calculator.masonry.MasonryCalculator
import com.metrik.domain.calculator.masonry.MasonryInput
import com.metrik.domain.model.CalculatorType

/** Mortar / plaster mixes 1:n shared by masonry and plaster. */
internal val MORTAR_MIXES = listOf(
    ChoiceOption("3", R.string.mortar_1_3), ChoiceOption("4", R.string.mortar_1_4),
    ChoiceOption("5", R.string.mortar_1_5), ChoiceOption("6", R.string.mortar_1_6),
)

object MasonrySpec : CalculatorSpec {
    override val type = CalculatorType.MASONRY
    override val usesOpenings = true

    const val BLOCK = "block"
    const val MORTAR = "mortar"
    private const val CUSTOM = "CUSTOM"

    private val blockLabels = mapOf(
        BlockPreset.HOLLOW_10 to R.string.block_hollow_10, BlockPreset.HOLLOW_15 to R.string.block_hollow_15,
        BlockPreset.HOLLOW_20 to R.string.block_hollow_20, BlockPreset.SOLID_15 to R.string.block_solid_15,
        BlockPreset.CLAY_BRICK to R.string.block_clay_brick,
    )

    override val choices = listOf(
        ChoiceSpec(BLOCK, R.string.choice_block, blockLabels.map { (k, v) -> ChoiceOption(k.name, v) } + ChoiceOption(CUSTOM, R.string.block_custom), BlockPreset.HOLLOW_15.name),
        ChoiceSpec(MORTAR, R.string.choice_mortar, MORTAR_MIXES, "4"),
    )

    private val length = lengthField(Field.LENGTH, R.string.field_wall_length, "10", "L")
    private val height = lengthField(Field.HEIGHT, R.string.field_wall_height, "3", "H")
    private val bl = lengthField(Field.BLOCK_LENGTH, R.string.field_block_length, "40", unit = LengthUnit.CM)
    private val bh = lengthField(Field.BLOCK_HEIGHT, R.string.field_block_height, "20", unit = LengthUnit.CM)
    private val bt = lengthField(Field.BLOCK_THICKNESS, R.string.field_block_thickness, "15", unit = LengthUnit.CM)
    private val joint = lengthField(Field.JOINT, R.string.field_joint, "12", unit = LengthUnit.MM)
    private val dry = numberField(Field.DRY_FACTOR, R.string.field_dry_factor, "1.33", "×")
    private val waste = percentField(Field.WASTE, R.string.field_waste, "5")

    override val allFields = listOf(length, height, bl, bh, bt, joint, dry, waste)

    override fun visibleFields(form: FormState) =
        listOf(length, height) + (if (form[BLOCK] == CUSTOM) listOf(bl, bh, bt) else emptyList()) + listOf(joint, dry, waste)

    private fun block(form: FormState): BlockSize {
        BlockPreset.entries.firstOrNull { it.name == form[BLOCK] }?.let { return it.size }
        val p = ParsedForm(form)
        return BlockSize(p.meters(bl.id, LengthUnit.CM), p.meters(bh.id, LengthUnit.CM), p.meters(bt.id, LengthUnit.CM))
    }

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        val input = MasonryInput(
            wallLengthM = p.meters(length.id), wallHeightM = p.meters(height.id), block = block(form),
            openings = p.openings(), jointM = p.meters(joint.id, LengthUnit.MM),
            sandParts = p.number(MORTAR), dryFactor = p.number(Field.DRY_FACTOR), wastePercent = p.number(Field.WASTE),
        )
        return when (val r = MasonryCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> {
                val v = r.value
                CalcResult.Success(
                    CalcOutput(
                        listOf(
                            ResultRow(R.string.res_gross_area, v.grossAreaM2, ResultUnit.M2),
                            ResultRow(R.string.res_openings_area, v.openingsAreaM2, ResultUnit.M2),
                            ResultRow(R.string.res_net_area, v.netAreaM2, ResultUnit.M2, highlight = true),
                            ResultRow(R.string.res_blocks_per_m2, v.blocksPerM2, ResultUnit.PER_M2),
                            ResultRow(R.string.res_blocks, v.blocks.toDouble(), ResultUnit.PIECES, highlight = true),
                            ResultRow(R.string.res_mortar, v.mortarWetM3, ResultUnit.M3),
                            ResultRow(R.string.res_cement_bags, v.cementBags.toDouble(), ResultUnit.BAGS, highlight = true, labelArg = "50"),
                            ResultRow(R.string.res_cement, v.cementKg, ResultUnit.KG),
                            ResultRow(R.string.res_sand, v.sandM3, ResultUnit.M3, highlight = true),
                        ),
                        v.materials(), r.warnings,
                    ),
                    r.warnings,
                )
            }
        }
    }

    override fun diagram(form: FormState): DiagramModel {
        val p = ParsedForm(form)
        val b = runCatching { block(form) }.getOrNull()
        return DiagramModel.Wall(
            p.meters(length.id), p.meters(height.id), p.openings().map { it.widthM to it.heightM },
            b?.lengthM, b?.heightM, mapOf("L" to form.labelOf(length), "H" to form.labelOf(height)),
        )
    }

    override fun titleRes(form: FormState) = R.string.title_masonry
}
