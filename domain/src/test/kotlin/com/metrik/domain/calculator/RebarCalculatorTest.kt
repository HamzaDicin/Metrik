package com.metrik.domain.calculator

import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.Problem
import com.metrik.domain.calculator.rebar.Rebar
import com.metrik.domain.calculator.rebar.RebarCalculator
import com.metrik.domain.calculator.rebar.RebarElement.Cage
import com.metrik.domain.calculator.rebar.RebarElement.SlabMesh
import com.metrik.domain.calculator.rebar.RebarElement.StraightBars
import com.metrik.domain.calculator.rebar.RebarElement.Stirrups
import com.metrik.domain.calculator.rebar.RebarInput
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class RebarCalculatorTest {

    @ParameterizedTest
    @CsvSource("6,0.22195", "8,0.39457", "10,0.61652", "12,0.88779", "14,1.20838", "16,1.57830", "20,2.46609", "25,3.85327", "32,6.31319")
    fun `unit weight is d squared over 162_2`(d: Double, kgPerM: Double) {
        assertNear(kgPerM, Rebar.unitWeight(d), 1e-5)
    }

    @Test
    fun `defaults for hooks and laps`() {
        assertNear(0.075, Rebar.defaultHookM(6.0))  // 10d = 60 mm < 75 mm
        assertNear(0.10, Rebar.defaultHookM(10.0))
        assertNear(0.60, Rebar.defaultLapM(12.0))   // 50d
    }

    @Test
    fun `straight bars cut two per 12 m bar`() {
        val r = RebarCalculator.calculate(RebarInput(StraightBars(12.0, 6.0, 10), wastePercent = 0.0)).ok().value
        val line = r.byDiameter.single()
        assertEquals(5, line.stockBars)
        assertNear(60.0, line.totalLengthM)
        assertNear(60 * 144 / 162.2, line.weightKg)
        assertNear(line.weightKg / 1000, r.totalTons)
    }

    @Test
    fun `offcuts are counted - 7 m pieces need one bar each`() {
        val r = RebarCalculator.calculate(RebarInput(StraightBars(16.0, 7.0, 3), wastePercent = 0.0)).ok().value
        assertEquals(3, r.totalStockBars) // 21 m of steel but 3 bars, not ⌈21/12⌉ = 2
    }

    @Test
    fun `waste adds bars only when it exceeds offcuts`() {
        val noWaste = RebarCalculator.calculate(RebarInput(StraightBars(12.0, 12.0, 10), wastePercent = 0.0)).ok().value
        assertEquals(10, noWaste.totalStockBars)
        val waste = RebarCalculator.calculate(RebarInput(StraightBars(12.0, 12.0, 10), wastePercent = 5.0)).ok().value
        assertEquals(11, waste.totalStockBars) // 126 m → 10.5 → 11
        assertNear(126.0, waste.totalLengthM)
    }

    @Test
    fun `exactly 12 m bars do not round up`() {
        val r = RebarCalculator.calculate(RebarInput(StraightBars(10.0, 4.0, 3), wastePercent = 0.0)).ok().value
        assertEquals(1, r.totalStockBars)
    }

    @Test
    fun `long bars are spliced with laps`() {
        // 20 m with 0.6 m lap: 1 splice → 20.6 m of steel → 2 bars
        val r = RebarCalculator.calculate(RebarInput(StraightBars(12.0, 20.0, 1, lapLengthM = 0.6), wastePercent = 0.0)).ok()
        assertTrue(CalcWarning.BARS_SPLICED in r.warnings)
        assertEquals(1, r.value.cutList.single().splicesPerPiece)
        assertNear(20.6, r.value.totalLengthM)
        assertEquals(2, r.value.totalStockBars)
    }

    @Test
    fun `30 m run needs two splices`() {
        // effective 11.4 m per extra bar: ⌈(30 − 12)/11.4⌉ = 2 splices → 31.2 m → 3 bars
        val r = RebarCalculator.calculate(RebarInput(StraightBars(12.0, 30.0, 1, lapLengthM = 0.6), wastePercent = 0.0)).ok().value
        assertEquals(2, r.cutList.single().splicesPerPiece)
        assertNear(31.2, r.totalLengthM)
        assertEquals(3, r.totalStockBars)
    }

    @Test
    fun stirrups() {
        // cut = 2(0.30−0.05) + 2(0.50−0.05) + 2 × 0.08 = 1.56 m; count = ⌊4.95/0.15⌋ + 1 = 34
        val el = Stirrups(8.0, 0.30, 0.50, 0.025, 5.0, 0.15)
        assertNear(1.56, el.cutLengthM)
        assertEquals(34, el.count)
        val r = RebarCalculator.calculate(RebarInput(el, wastePercent = 0.0)).ok().value
        assertNear(34 * 1.56, r.totalLengthM)
        assertEquals(5, r.totalStockBars) // 7 links per 12 m bar → ⌈34/7⌉
    }

    @Test
    fun `slab mesh gives two diameters`() {
        // lx = 3.95, ly = 2.95; main: ⌊2.95/0.15⌋+1 = 20 × 3.95; dist: ⌊3.95/0.20⌋+1 = 20 × 2.95
        val r = RebarCalculator.calculate(
            RebarInput(SlabMesh(4.0, 3.0, 0.025, 10.0, 0.15, 8.0, 0.20), wastePercent = 0.0),
        ).ok().value
        val d8 = r.byDiameter.first { it.diameterMm == 8.0 }
        val d10 = r.byDiameter.first { it.diameterMm == 10.0 }
        assertNear(59.0, d8.totalLengthM)
        assertNear(79.0, d10.totalLengthM)
        assertEquals(5, d8.stockBars)  // 4 per bar
        assertEquals(7, d10.stockBars) // 3 per bar
        assertEquals(listOf(8.0, 10.0), r.byDiameter.map { it.diameterMm }) // sorted
    }

    @Test
    fun `column cage times quantity`() {
        // long: 4 × (3 + 0.6) = 14.4 m Ø12; links: ⌊2.95/0.15⌋+1 = 20 × 1.16 m Ø8; ×2 columns
        val cage = Cage(3.0, 0.30, 0.30, 0.025, 12.0, 4, 0.6, 8.0, 0.15)
        val r = RebarCalculator.calculate(RebarInput(cage, quantity = 2, wastePercent = 0.0)).ok().value
        assertNear(28.8, r.byDiameter.first { it.diameterMm == 12.0 }.totalLengthM)
        assertNear(2 * 20 * 1.16, r.byDiameter.first { it.diameterMm == 8.0 }.totalLengthM)
    }

    @Test
    fun `materials are keyed by diameter`() {
        val r = RebarCalculator.calculate(RebarInput(SlabMesh(4.0, 3.0, 0.025, 10.0, 0.15, 8.0, 0.20))).ok().value
        assertEquals(listOf("8", "10"), r.materials().map { it.spec })
        assertTrue(r.materials().all { it.type == MaterialType.REBAR })
    }

    @Test
    fun `cover too large for member`() {
        RebarCalculator.calculate(RebarInput(Stirrups(8.0, 0.10, 0.30, 0.05, 3.0, 0.15)))
            .assertError(Field.COVER, Problem.TOO_LARGE_FOR_MEMBER)
    }

    @Test
    fun `zero spacing and count are rejected`() {
        RebarCalculator.calculate(RebarInput(Stirrups(8.0, 0.3, 0.3, 0.025, 3.0, 0.0)))
            .assertError(Field.SPACING, Problem.MUST_BE_POSITIVE)
        RebarCalculator.calculate(RebarInput(StraightBars(12.0, 6.0, 0)))
            .assertError(Field.COUNT, Problem.MUST_BE_POSITIVE)
        RebarCalculator.calculate(RebarInput(StraightBars(12.0, 6.0, 1), stockLengthM = 0.0))
            .assertError(Field.STOCK_LENGTH, Problem.MUST_BE_POSITIVE)
    }
}
