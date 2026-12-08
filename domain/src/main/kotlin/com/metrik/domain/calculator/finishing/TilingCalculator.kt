package com.metrik.domain.calculator.finishing

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.calculator.common.withWaste

enum class TileLayout(val defaultWastePercent: Double) { STRAIGHT(10.0), DIAGONAL(15.0) }

data class TilingInput(
    val lengthM: Double,
    val widthM: Double,
    val tileLengthCm: Double,
    val tileWidthCm: Double,
    val groutGapMm: Double = 3.0,
    val tileThicknessMm: Double = 8.0,
    val layout: TileLayout = TileLayout.STRAIGHT,
    /** Null = the layout's default (10 % straight, 15 % diagonal). */
    val wastePercent: Double? = null,
    val m2PerBox: Double = 1.44,
    val adhesiveKgPerM2: Double = 5.0,
    val adhesiveBagKg: Double = 25.0,
    /** Grout density, kg/dm³. */
    val groutDensity: Double = 1.6,
)

data class TilingResult(
    val areaM2: Double,
    val orderAreaM2: Double,
    val wastePercent: Double,
    val tiles: Int,
    val boxes: Int,
    val adhesiveKg: Double,
    val adhesiveBags: Int,
    val groutKg: Double,
    val tileSpec: String,
) {
    fun materials() = listOf(
        MaterialLine(MaterialType.TILE, tiles.toDouble(), tileSpec),
        MaterialLine(MaterialType.TILE_ADHESIVE, adhesiveKg),
        MaterialLine(MaterialType.GROUT, groutKg),
    )
}

object TilingCalculator {
    /**
     * Tiles = area × (1 + waste) / ((l + g)(w + g)).
     * Grout kg/m² = (L + W)/(L·W) × T × J × ρ with L, W, T, J in mm and ρ in kg/dm³.
     */
    fun calculate(input: TilingInput): CalcResult<TilingResult> = calculate(
        checks = {
            positive(Field.LENGTH, input.lengthM); positive(Field.WIDTH, input.widthM)
            range(Field.TILE_LENGTH, input.tileLengthCm, 1.0, 400.0)
            range(Field.TILE_WIDTH, input.tileWidthCm, 1.0, 400.0)
            range(Field.GROUT_GAP, input.groutGapMm, 0.0, 30.0)
            range(Field.TILE_THICKNESS, input.tileThicknessMm, 2.0, 50.0)
            input.wastePercent?.let { percent(Field.WASTE, it) }
            positive(Field.BOX_COVERAGE, input.m2PerBox)
            nonNegative(Field.ADHESIVE_RATE, input.adhesiveKgPerM2)
            positive(Field.BAG_SIZE, input.adhesiveBagKg)
            positive(Field.DENSITY, input.groutDensity)
        },
    ) {
        val waste = input.wastePercent ?: input.layout.defaultWastePercent
        val area = input.lengthM * input.widthM
        val order = withWaste(area, waste)
        val gap = input.groutGapMm / 1000.0
        val module = (input.tileLengthCm / 100 + gap) * (input.tileWidthCm / 100 + gap)
        val lMm = input.tileLengthCm * 10
        val wMm = input.tileWidthCm * 10
        val groutPerM2 = (lMm + wMm) / (lMm * wMm) * input.tileThicknessMm * input.groutGapMm * input.groutDensity
        val adhesive = order * input.adhesiveKgPerM2
        CalcResult.Success(
            TilingResult(
                areaM2 = area,
                orderAreaM2 = order,
                wastePercent = waste,
                tiles = ceilUnits(order / module),
                boxes = ceilUnits(order / input.m2PerBox),
                adhesiveKg = adhesive,
                adhesiveBags = ceilUnits(adhesive / input.adhesiveBagKg),
                groutKg = order * groutPerM2,
                tileSpec = "${trim(input.tileLengthCm)}x${trim(input.tileWidthCm)}",
            ),
            if (area <= 0.0) listOf(CalcWarning.ZERO_QUANTITY) else emptyList(),
        )
    }

    private fun trim(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
}
