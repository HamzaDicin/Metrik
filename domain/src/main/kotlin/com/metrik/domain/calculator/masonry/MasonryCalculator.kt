package com.metrik.domain.calculator.masonry

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Defaults
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.Opening
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.calculator.common.netArea
import com.metrik.domain.calculator.common.validateOpenings
import com.metrik.domain.calculator.common.withWaste

/** Unit size in metres: length along the wall, height of a course, thickness of the wall. */
data class BlockSize(val lengthM: Double, val heightM: Double, val thicknessM: Double) {
    val spec: String get() = "${cm(lengthM)}x${cm(heightM)}x${cm(thicknessM)}"
    private fun cm(m: Double): String {
        val v = m * 100
        return if (kotlin.math.abs(v - Math.round(v)) < 1e-6) Math.round(v).toString() else "%.1f".format(java.util.Locale.ROOT, v)
    }
}

enum class BlockPreset(val size: BlockSize) {
    /** Hollow concrete block (agglo / parpaing creux) 10 × 20 × 40 cm. */
    HOLLOW_10(BlockSize(0.40, 0.20, 0.10)),
    HOLLOW_15(BlockSize(0.40, 0.20, 0.15)),
    HOLLOW_20(BlockSize(0.40, 0.20, 0.20)),
    /** Solid concrete block 15 × 20 × 40 cm. */
    SOLID_15(BlockSize(0.40, 0.20, 0.15)),
    /** Standard clay brick 215 × 102.5 × 65 mm. */
    CLAY_BRICK(BlockSize(0.215, 0.065, 0.1025)),
}

data class MasonryInput(
    val wallLengthM: Double,
    val wallHeightM: Double,
    val block: BlockSize,
    val openings: List<Opening> = emptyList(),
    val jointM: Double = 0.012,
    /** Mortar ratio 1 : [sandParts] (cement : sand by volume). */
    val sandParts: Double = 4.0,
    val dryFactor: Double = Defaults.MORTAR_DRY_FACTOR,
    val wastePercent: Double = 5.0,
    val bagSizeKg: Double = Defaults.CEMENT_BAG_KG,
    val cementDensity: Double = Defaults.CEMENT_DENSITY,
)

data class MasonryResult(
    val grossAreaM2: Double,
    val openingsAreaM2: Double,
    val netAreaM2: Double,
    val blocksPerM2: Double,
    /** Blocks to order, waste included, rounded up. */
    val blocks: Int,
    val mortarWetM3: Double,
    val mortarDryM3: Double,
    val cementKg: Double,
    val cementBags: Int,
    val sandM3: Double,
    val blockSpec: String,
) {
    fun materials() = listOf(
        MaterialLine(MaterialType.BLOCK, blocks.toDouble(), blockSpec),
        MaterialLine(MaterialType.CEMENT, cementKg),
        MaterialLine(MaterialType.SAND, sandM3),
    )
}

object MasonryCalculator {

    /**
     * Blocks per m² = 1 / ((l + j)(h + j)).
     * Mortar (wet) = net area × thickness × (1 − l·h / ((l + j)(h + j))):
     * the wall volume not taken by blocks. Hollow blocks are treated as solid
     * (mortar bed on the shells), the usual site practice.
     */
    fun calculate(input: MasonryInput): CalcResult<MasonryResult> = calculate(
        checks = {
            positive(Field.LENGTH, input.wallLengthM); positive(Field.HEIGHT, input.wallHeightM)
            positive(Field.BLOCK_LENGTH, input.block.lengthM); positive(Field.BLOCK_HEIGHT, input.block.heightM)
            positive(Field.BLOCK_THICKNESS, input.block.thicknessM)
            range(Field.JOINT, input.jointM, 0.0, 0.05)
            positive(Field.MIX_SAND, input.sandParts)
            range(Field.DRY_FACTOR, input.dryFactor, 1.0, 2.0)
            percent(Field.WASTE, input.wastePercent)
            positive(Field.BAG_SIZE, input.bagSizeKg)
            validateOpenings(input.openings)
        },
    ) {
        val b = input.block
        val area = netArea(input.wallLengthM * input.wallHeightM, input.openings)
        val module = (b.lengthM + input.jointM) * (b.heightM + input.jointM)
        val perM2 = 1.0 / module
        val mortarWet = withWaste(area.net * b.thicknessM * (1 - b.lengthM * b.heightM / module), input.wastePercent)
        val dry = mortarWet * input.dryFactor
        val parts = 1.0 + input.sandParts
        val cementKg = dry / parts * input.cementDensity
        val warnings = buildList {
            if (area.openingsExceedArea) add(CalcWarning.OPENINGS_EXCEED_AREA)
            if (area.net <= 0.0) add(CalcWarning.ZERO_QUANTITY)
        }
        CalcResult.Success(
            MasonryResult(
                grossAreaM2 = area.gross,
                openingsAreaM2 = area.openings,
                netAreaM2 = area.net,
                blocksPerM2 = perM2,
                blocks = ceilUnits(withWaste(area.net * perM2, input.wastePercent)),
                mortarWetM3 = mortarWet,
                mortarDryM3 = dry,
                cementKg = cementKg,
                cementBags = ceilUnits(cementKg / input.bagSizeKg),
                sandM3 = dry * input.sandParts / parts,
                blockSpec = b.spec,
            ),
            warnings,
        )
    }
}
