package com.metrik.domain.calculator.finishing

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Defaults
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.NetArea
import com.metrik.domain.calculator.common.Opening
import com.metrik.domain.calculator.common.Validator
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.calculator.common.netArea
import com.metrik.domain.calculator.common.validateOpenings
import com.metrik.domain.calculator.common.withWaste

/**
 * A wall (length × height) or ceiling (length × width) surface, minus openings,
 * times the number of faces treated (1 = one side, 2 = both sides).
 */
data class Surface(
    val lengthM: Double,
    val heightM: Double,
    val openings: List<Opening> = emptyList(),
    val faces: Int = 1,
) {
    internal fun validate(v: Validator) {
        v.positive(Field.LENGTH, lengthM); v.positive(Field.HEIGHT, heightM)
        v.positiveInt(Field.FACES, faces)
        v.validateOpenings(openings)
    }

    internal fun net(): NetArea = netArea(lengthM * heightM, openings).let {
        it.copy(gross = it.gross * faces, openings = it.openings * faces, net = it.net * faces)
    }
}

internal fun NetArea.warnings() = buildList {
    if (openingsExceedArea) add(CalcWarning.OPENINGS_EXCEED_AREA)
    if (net <= 0.0) add(CalcWarning.ZERO_QUANTITY)
}

data class PlasterInput(
    val surface: Surface,
    val thicknessMm: Double = 15.0,
    /** Mix 1 : [sandParts]. */
    val sandParts: Double = 4.0,
    val dryFactor: Double = Defaults.PLASTER_DRY_FACTOR,
    val wastePercent: Double = 5.0,
    val bagSizeKg: Double = Defaults.CEMENT_BAG_KG,
    val cementDensity: Double = Defaults.CEMENT_DENSITY,
)

data class PlasterResult(
    val netAreaM2: Double,
    val wetVolumeM3: Double,
    val dryVolumeM3: Double,
    val cementKg: Double,
    val cementBags: Int,
    val sandM3: Double,
) {
    fun materials() = listOf(MaterialLine(MaterialType.CEMENT, cementKg), MaterialLine(MaterialType.SAND, sandM3))
}

object PlasterCalculator {
    /** Wet volume = area × thickness; dry = wet × 1.27; cement = dry / (1 + n). */
    fun calculate(input: PlasterInput): CalcResult<PlasterResult> = calculate(
        checks = {
            input.surface.validate(this)
            range(Field.THICKNESS, input.thicknessMm, 1.0, 100.0)
            positive(Field.MIX_SAND, input.sandParts)
            range(Field.DRY_FACTOR, input.dryFactor, 1.0, 2.0)
            percent(Field.WASTE, input.wastePercent)
            positive(Field.BAG_SIZE, input.bagSizeKg)
        },
    ) {
        val area = input.surface.net()
        val wet = withWaste(area.net * input.thicknessMm / 1000.0, input.wastePercent)
        val dry = wet * input.dryFactor
        val parts = 1 + input.sandParts
        val cementKg = dry / parts * input.cementDensity
        CalcResult.Success(
            PlasterResult(
                netAreaM2 = area.net,
                wetVolumeM3 = wet,
                dryVolumeM3 = dry,
                cementKg = cementKg,
                cementBags = ceilUnits(cementKg / input.bagSizeKg),
                sandM3 = dry * input.sandParts / parts,
            ),
            area.warnings(),
        )
    }
}
