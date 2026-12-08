package com.metrik.domain.calculator

import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.Opening
import com.metrik.domain.calculator.common.Problem
import com.metrik.domain.calculator.finishing.PaintCalculator
import com.metrik.domain.calculator.finishing.PaintInput
import com.metrik.domain.calculator.finishing.PlasterCalculator
import com.metrik.domain.calculator.finishing.PlasterInput
import com.metrik.domain.calculator.finishing.Surface
import com.metrik.domain.calculator.finishing.TileLayout
import com.metrik.domain.calculator.finishing.TilingCalculator
import com.metrik.domain.calculator.finishing.TilingInput
import com.metrik.domain.calculator.roofing.RoofType
import com.metrik.domain.calculator.roofing.RoofingCalculator
import com.metrik.domain.calculator.roofing.RoofingInput
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.cos

class FinishingRoofingTest {

    // ---- Plaster (enduit) ----

    @Test
    fun `plaster one face`() {
        // wet 15 × 0.012 = 0.18; dry × 1.27 = 0.2286; cement 0.2286/5 × 1440 = 65.84 kg → 2 bags
        val r = PlasterCalculator.calculate(PlasterInput(Surface(5.0, 3.0), thicknessMm = 12.0, wastePercent = 0.0)).ok().value
        assertNear(15.0, r.netAreaM2)
        assertNear(0.18, r.wetVolumeM3)
        assertNear(0.2286, r.dryVolumeM3)
        assertNear(65.8368, r.cementKg)
        assertEquals(2, r.cementBags)
        assertNear(0.18288, r.sandM3)
    }

    @Test
    fun `plaster both faces with a door`() {
        val r = PlasterCalculator.calculate(
            PlasterInput(Surface(5.0, 3.0, listOf(Opening(0.9, 2.1)), faces = 2), thicknessMm = 12.0, wastePercent = 0.0),
        ).ok().value
        assertNear(2 * (15 - 1.89), r.netAreaM2)
    }

    @Test
    fun `plaster openings exceeding the wall`() {
        val r = PlasterCalculator.calculate(PlasterInput(Surface(1.0, 1.0, listOf(Opening(2.0, 2.0))))).ok()
        assertEquals(0.0, r.value.cementKg)
        assertTrue(CalcWarning.OPENINGS_EXCEED_AREA in r.warnings)
    }

    @Test
    fun `plaster thickness limits`() {
        PlasterCalculator.calculate(PlasterInput(Surface(5.0, 3.0), thicknessMm = 0.0))
            .assertError(Field.THICKNESS, Problem.OUT_OF_RANGE)
        PlasterCalculator.calculate(PlasterInput(Surface(5.0, 3.0, faces = 0)))
            .assertError(Field.FACES, Problem.MUST_BE_POSITIVE)
    }

    // ---- Tiling (carrelage) ----

    @Test
    fun `tiling a 20 m2 room in 60x60`() {
        // order 22 m²; tile+joint 0.603² → 60.5 → 61 tiles; 22/1.44 → 16 boxes
        val r = TilingCalculator.calculate(TilingInput(4.0, 5.0, 60.0, 60.0)).ok().value
        assertNear(20.0, r.areaM2)
        assertNear(22.0, r.orderAreaM2)
        assertEquals(61, r.tiles)
        assertEquals(16, r.boxes)
        assertNear(110.0, r.adhesiveKg)
        assertEquals(5, r.adhesiveBags)
        // grout: (600+600)/(600·600) × 8 × 3 × 1.6 = 0.128 kg/m² × 22
        assertNear(2.816, r.groutKg)
        assertEquals("60x60", r.tileSpec)
    }

    @Test
    fun `diagonal layout defaults to 15 percent waste`() {
        val r = TilingCalculator.calculate(TilingInput(4.0, 5.0, 60.0, 60.0, layout = TileLayout.DIAGONAL)).ok().value
        assertEquals(15.0, r.wastePercent)
        assertNear(23.0, r.orderAreaM2)
    }

    @Test
    fun `explicit waste overrides layout default`() {
        val r = TilingCalculator.calculate(TilingInput(2.0, 2.0, 30.0, 30.0, groutGapMm = 0.0, wastePercent = 0.0)).ok().value
        assertEquals(45, r.tiles) // 4 / 0.09 = 44.44 → 45
    }

    @Test
    fun `tile size validation`() {
        TilingCalculator.calculate(TilingInput(4.0, 5.0, 0.0, 60.0)).assertError(Field.TILE_LENGTH, Problem.OUT_OF_RANGE)
        TilingCalculator.calculate(TilingInput(4.0, 5.0, 60.0, 60.0, m2PerBox = 0.0)).assertError(Field.BOX_COVERAGE, Problem.MUST_BE_POSITIVE)
    }

    // ---- Painting (peinture) ----

    @Test
    fun `two coats plus primer on both faces`() {
        // net = 2 × (15 − 1.89) = 26.22 m²; paint 26.22 × 2 / 10; primer 26.22 / 12
        val r = PaintCalculator.calculate(
            PaintInput(Surface(5.0, 3.0, listOf(Opening(0.9, 2.1)), faces = 2), wastePercent = 0.0),
        ).ok().value
        assertNear(26.22, r.netAreaM2)
        assertNear(5.244, r.paintLiters)
        assertNear(2.185, r.primerLiters)
        assertEquals(1, r.paintBuckets)
        assertEquals(1, r.primerBuckets)
    }

    @Test
    fun `buckets round up and primer can be off`() {
        val r = PaintCalculator.calculate(
            PaintInput(Surface(20.0, 10.0), coats = 2, coverageM2PerL = 10.0, primer = false, bucketL = 20.0, wastePercent = 0.0),
        ).ok().value
        assertNear(40.0, r.paintLiters)
        assertEquals(2, r.paintBuckets) // exactly 2, not 3
        assertEquals(0.0, r.primerLiters)
        assertEquals(0, r.primerBuckets)
    }

    @Test
    fun `paint validation`() {
        PaintCalculator.calculate(PaintInput(Surface(5.0, 3.0), coats = 0)).assertError(Field.COATS, Problem.MUST_BE_POSITIVE)
        PaintCalculator.calculate(PaintInput(Surface(5.0, 3.0), coverageM2PerL = -1.0)).assertError(Field.COVERAGE, Problem.MUST_BE_POSITIVE)
    }

    // ---- Roofing (toiture) ----

    @Test
    fun `gable roof at 30 degrees`() {
        val m = 1 / cos(Math.toRadians(30.0)) // 1.1547
        val r = RoofingCalculator.calculate(
            RoofingInput(RoofType.GABLE, 10.0, 8.0, 30.0, sheetLengthM = 3.0, sheetWidthM = 0.9,
                sideOverlapM = 0.1, endOverlapM = 0.15, ridgeCapLengthM = 1.8, ridgeCapOverlapM = 0.15, wastePercent = 0.0),
        ).ok().value
        assertNear(m, r.slopeMultiplier)
        assertNear(80.0 * m, r.roofAreaM2)
        assertNear(4.0 * m, r.rafterLengthM)
        assertEquals(13, r.sheetsAcross) // ⌈(10 − 0.1)/0.8⌉
        assertEquals(2, r.sheetsDown)    // ⌈(4.619 − 0.15)/2.85⌉
        assertEquals(52, r.sheets)
        assertNear(10.0, r.ridgeLengthM)
        assertEquals(6, r.ridgeCaps)     // ⌈(10 − 0.15)/1.65⌉
    }

    @Test
    fun `mono pitch roof has no ridge`() {
        val r = RoofingCalculator.calculate(
            RoofingInput(RoofType.MONO_PITCH, 10.0, 8.0, 30.0, sideOverlapM = 0.1, endOverlapM = 0.15, wastePercent = 0.0),
        ).ok().value
        assertEquals(4, r.sheetsDown)
        assertEquals(52, r.sheets)
        assertEquals(0, r.ridgeCaps)
    }

    @Test
    fun `flat roof, overhang and waste`() {
        val r = RoofingCalculator.calculate(
            RoofingInput(RoofType.MONO_PITCH, 4.0, 2.0, 0.0, overhangM = 0.5, sheetLengthM = 3.0, wastePercent = 10.0),
        ).ok().value
        assertNear(1.0, r.slopeMultiplier)
        assertNear(15.0, r.planAreaM2)     // 5 × 3
        assertEquals(1, r.sheetsDown)      // 3 m run fits one 3 m sheet
        val raw = r.sheetsAcross * r.sheetsDown
        assertEquals(kotlin.math.ceil(raw * 1.1 - 1e-9).toInt(), r.sheets)
    }

    @Test
    fun `roofing validation`() {
        RoofingCalculator.calculate(RoofingInput(RoofType.GABLE, 10.0, 8.0, 80.0)).assertError(Field.PITCH, Problem.OUT_OF_RANGE)
        RoofingCalculator.calculate(RoofingInput(RoofType.GABLE, 10.0, 8.0, 20.0, sheetWidthM = 0.5, sideOverlapM = 0.5))
            .assertError(Field.SIDE_OVERLAP, Problem.TOO_LARGE_FOR_MEMBER)
    }
}
