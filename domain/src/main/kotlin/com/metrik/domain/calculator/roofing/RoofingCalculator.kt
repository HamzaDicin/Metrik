package com.metrik.domain.calculator.roofing

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.calculator.common.withWaste
import kotlin.math.cos

enum class RoofType(val slopes: Int) {
    /** Two slopes meeting at a ridge (toit à deux pans). */
    GABLE(2),
    /** Single slope (appentis / mono-pente). */
    MONO_PITCH(1),
}

data class RoofingInput(
    val type: RoofType,
    /** Building length along the ridge, m. */
    val lengthM: Double,
    /** Building width (span) across the ridge, m. */
    val widthM: Double,
    val pitchDeg: Double,
    /** Eaves and gable overhang added on every side, m. */
    val overhangM: Double = 0.0,
    val sheetLengthM: Double = 3.0,
    /** Overall (not effective) sheet width, m. */
    val sheetWidthM: Double = 0.9,
    val sideOverlapM: Double = 0.076,
    val endOverlapM: Double = 0.15,
    val ridgeCapLengthM: Double = 1.8,
    val ridgeCapOverlapM: Double = 0.15,
    val wastePercent: Double = 5.0,
)

data class RoofingResult(
    val slopeMultiplier: Double,
    val planAreaM2: Double,
    val roofAreaM2: Double,
    val rafterLengthM: Double,
    val sheetsAcross: Int,
    val sheetsDown: Int,
    val sheets: Int,
    val ridgeLengthM: Double,
    val ridgeCaps: Int,
) {
    fun materials() = listOf(
        MaterialLine(MaterialType.ROOF_SHEET, sheets.toDouble()),
        MaterialLine(MaterialType.RIDGE_CAP, ridgeCaps.toDouble()),
    )
}

object RoofingCalculator {
    /**
     * Slope multiplier = 1 / cos(pitch). Sheets needed to cover a run D with
     * sheets of size S overlapping by o: n = ⌈(D − o) / (S − o)⌉.
     */
    fun calculate(input: RoofingInput): CalcResult<RoofingResult> = calculate(
        checks = {
            positive(Field.LENGTH, input.lengthM); positive(Field.WIDTH, input.widthM)
            range(Field.PITCH, input.pitchDeg, 0.0, 75.0)
            nonNegative(Field.OVERHANG, input.overhangM)
            positive(Field.SHEET_LENGTH, input.sheetLengthM); positive(Field.SHEET_WIDTH, input.sheetWidthM)
            nonNegative(Field.SIDE_OVERLAP, input.sideOverlapM); nonNegative(Field.END_OVERLAP, input.endOverlapM)
            positive(Field.RIDGE_LENGTH, input.ridgeCapLengthM); nonNegative(Field.RIDGE_OVERLAP, input.ridgeCapOverlapM)
            percent(Field.WASTE, input.wastePercent)
            if (isValid) {
                fits(Field.SIDE_OVERLAP, input.sideOverlapM < input.sheetWidthM)
                fits(Field.END_OVERLAP, input.endOverlapM < input.sheetLengthM)
                fits(Field.RIDGE_OVERLAP, input.ridgeCapOverlapM < input.ridgeCapLengthM)
            }
        },
    ) {
        val length = input.lengthM + 2 * input.overhangM
        val span = input.widthM + 2 * input.overhangM
        val multiplier = 1.0 / cos(Math.toRadians(input.pitchDeg))
        val rafter = span / input.type.slopes * multiplier
        val across = covering(length, input.sheetWidthM, input.sideOverlapM)
        val down = covering(rafter, input.sheetLengthM, input.endOverlapM)
        val ridge = if (input.type == RoofType.GABLE) length else 0.0
        CalcResult.Success(
            RoofingResult(
                slopeMultiplier = multiplier,
                planAreaM2 = length * span,
                roofAreaM2 = length * span * multiplier,
                rafterLengthM = rafter,
                sheetsAcross = across,
                sheetsDown = down,
                sheets = ceilUnits(withWaste((input.type.slopes * across * down).toDouble(), input.wastePercent)),
                ridgeLengthM = ridge,
                ridgeCaps = if (ridge > 0) covering(ridge, input.ridgeCapLengthM, input.ridgeCapOverlapM) else 0,
            ),
        )
    }

    private fun covering(run: Double, size: Double, overlap: Double): Int =
        if (run <= size) 1 else ceilUnits((run - overlap) / (size - overlap))
}
