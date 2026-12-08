package com.metrik.domain.calculator

import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.Problem
import com.metrik.domain.calculator.concrete.ConcreteCalculator
import com.metrik.domain.calculator.concrete.ConcreteInput
import com.metrik.domain.calculator.concrete.ConcreteShape.Beam
import com.metrik.domain.calculator.concrete.ConcreteShape.CircularColumn
import com.metrik.domain.calculator.concrete.ConcreteShape.RectangularColumn
import com.metrik.domain.calculator.concrete.ConcreteShape.RectangularFooting
import com.metrik.domain.calculator.concrete.ConcreteShape.RetainingWall
import com.metrik.domain.calculator.concrete.ConcreteShape.Slab
import com.metrik.domain.calculator.concrete.ConcreteShape.Staircase
import com.metrik.domain.calculator.concrete.ConcreteShape.TrapezoidalFooting
import com.metrik.domain.calculator.concrete.MixDesign
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.sqrt

class ConcreteCalculatorTest {

    @Nested
    inner class Mix {
        @Test
        fun `1 m3 of 1-2-4 gives the textbook quantities`() {
            // dry = 1.54; cement = 1.54/7 × 1440 = 316.8 kg → 7 bags; sand 0.44; gravel 0.88
            val r = ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 1.0), wastePercent = 0.0)).ok().value
            assertNear(1.0, r.wetVolume)
            assertNear(1.54, r.dryVolume)
            assertNear(316.8, r.cementKg)
            assertEquals(7, r.cementBags)
            assertNear(0.44, r.sandM3)
            assertNear(0.88, r.gravelM3)
            assertNear(0.704, r.sandTons)   // 0.44 × 1.6 t/m³
            assertNear(1.32, r.gravelTons)  // 0.88 × 1.5 t/m³
            assertNear(158.4, r.waterLiters) // w/c 0.5
            assertNear(5.0, r.formworkM2)   // soffit 1 + edges 4 × 1
        }

        @Test
        fun `waste increases ordered volume but not the net volume`() {
            val r = ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 1.0), wastePercent = 5.0)).ok().value
            assertNear(1.0, r.netWetVolume)
            assertNear(1.05, r.wetVolume)
            assertNear(316.8 * 1.05, r.cementKg)
        }

        @Test
        fun `1-1_5-3 and 1-3-6 ratios`() {
            val rich = ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 1.0), mix = MixDesign.M20, wastePercent = 0.0)).ok().value
            assertNear(1.54 / 5.5 * 1440, rich.cementKg) // 403.2 kg
            val lean = ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 1.0), mix = MixDesign.M7_5, wastePercent = 0.0)).ok().value
            assertNear(1.54 / 10 * 1440, lean.cementKg) // 221.76 kg
            assertNear(1.54 * 6 / 10, lean.gravelM3)
        }

        @Test
        fun `dosage 350 kg per m3`() {
            // Slab 4 × 5 × 0.10 = 2 m³ → 700 kg = exactly 14 bags (no extra bag)
            val r = ConcreteCalculator.calculate(
                ConcreteInput(Slab(4.0, 5.0, 0.10), mix = MixDesign.DOSAGE_350, wastePercent = 0.0),
            ).ok().value
            assertNear(2.0, r.wetVolume)
            assertNear(700.0, r.cementKg)
            assertEquals(14, r.cementBags)
            assertNear(0.8, r.sandM3)
            assertNear(1.6, r.gravelM3)
            assertNear(350.0, r.waterLiters)
        }

        @Test
        fun `bags round up only when needed`() {
            val r = ConcreteCalculator.calculate(
                ConcreteInput(Slab(1.0, 1.0, 1.0), mix = MixDesign.Dosage(350.0), wastePercent = 0.0),
            ).ok().value
            assertEquals(7, r.cementBags) // 350 / 50 = 7.0 exactly
            val r2 = ConcreteCalculator.calculate(
                ConcreteInput(Slab(1.0, 1.0, 1.0), mix = MixDesign.Dosage(351.0), wastePercent = 0.0),
            ).ok().value
            assertEquals(8, r2.cementBags)
        }

        @Test
        fun `custom bag size of 25 kg`() {
            val r = ConcreteCalculator.calculate(
                ConcreteInput(Slab(1.0, 1.0, 1.0), mix = MixDesign.Dosage(350.0), wastePercent = 0.0, bagSizeKg = 25.0),
            ).ok().value
            assertEquals(14, r.cementBags)
        }

        @Test
        fun `materials feed the master list`() {
            val r = ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 1.0), wastePercent = 0.0)).ok().value
            val cement = r.materials().first { it.type == MaterialType.CEMENT }
            assertNear(316.8, cement.quantity)
        }
    }

    @Nested
    inner class Shapes {
        private fun volume(s: com.metrik.domain.calculator.concrete.ConcreteShape, count: Int = 1) =
            ConcreteCalculator.calculate(ConcreteInput(s, count = count, wastePercent = 0.0)).ok().value

        @Test
        fun `rectangular footing`() {
            val r = volume(RectangularFooting(1.5, 1.5, 0.4), count = 6)
            assertNear(1.5 * 1.5 * 0.4 * 6, r.wetVolume) // 5.4
            assertNear(2 * 3.0 * 0.4 * 6, r.formworkM2)  // 14.4
        }

        @Test
        fun `trapezoidal footing uses the prismoidal formula`() {
            // base 2×2×0.3 = 1.2; frustum 0.4/6 × (4 + 0.25 + 4 × 1.25²) = 0.7 → 1.9
            val r = volume(TrapezoidalFooting(2.0, 2.0, 0.3, 0.5, 0.5, 0.4))
            assertNear(1.9, r.wetVolume)
            assertNear(2.4, r.formworkM2)
        }

        @Test
        fun `trapezoidal footing with equal top is a box`() {
            assertNear(1.0, volume(TrapezoidalFooting(1.0, 1.0, 0.0, 1.0, 1.0, 1.0)).wetVolume)
        }

        @Test
        fun `rectangular column with count`() {
            val r = volume(RectangularColumn(0.3, 0.3, 3.0), count = 4)
            assertNear(1.08, r.wetVolume)
            assertNear(14.4, r.formworkM2)
        }

        @Test
        fun `circular column`() {
            val r = volume(CircularColumn(0.4, 3.0))
            assertNear(PI * 0.04 * 3.0, r.wetVolume) // 0.37699
            assertNear(PI * 0.4 * 3.0, r.formworkM2)
        }

        @Test
        fun beam() {
            val r = volume(Beam(0.2, 0.4, 5.0))
            assertNear(0.4, r.wetVolume)
            assertNear(5.0, r.formworkM2) // (0.2 + 2 × 0.4) × 5
        }

        @Test
        fun `retaining wall with battered front`() {
            val r = volume(RetainingWall(10.0, 3.0, 0.4, 0.2))
            assertNear(9.0, r.wetVolume) // (0.4 + 0.2)/2 × 3 × 10
            assertNear(10 * (3.0 + sqrt(9.0 + 0.04)) + 2 * 0.9, r.formworkM2)
        }

        @Test
        fun `straight flight staircase`() {
            // slope = 10 × √(0.17² + 0.28²); waist = slope × 0.15; steps = 10 × 0.17 × 0.28 / 2
            val slope = 10 * sqrt(0.17 * 0.17 + 0.28 * 0.28)
            val expected = (slope * 0.15 + 10 * 0.17 * 0.28 / 2) * 1.0
            val r = volume(Staircase(1.0, 10, 0.17, 0.28, 0.15))
            assertNear(expected, r.wetVolume)
            assertNear(0.72936, r.wetVolume, 1e-5)
        }
    }

    @Nested
    inner class Validation {
        @Test
        fun `zero dimension is reported, not crashed`() {
            ConcreteCalculator.calculate(ConcreteInput(Slab(0.0, 2.0, 0.15)))
                .assertError(Field.LENGTH, Problem.MUST_BE_POSITIVE)
        }

        @Test
        fun `negative and NaN inputs`() {
            ConcreteCalculator.calculate(ConcreteInput(Slab(-1.0, Double.NaN, 0.15))).errors().let { e ->
                assertTrue(e.any { it.field == Field.LENGTH && it.problem == Problem.MUST_BE_POSITIVE })
                assertTrue(e.any { it.field == Field.WIDTH && it.problem == Problem.NOT_A_NUMBER })
            }
        }

        @Test
        fun `all errors are reported together`() {
            val e = ConcreteCalculator.calculate(
                ConcreteInput(Slab(0.0, 0.0, 0.0), count = 0, wastePercent = 150.0, dryVolumeFactor = 5.0),
            ).errors()
            assertEquals(
                setOf(Field.LENGTH, Field.WIDTH, Field.THICKNESS, Field.COUNT, Field.WASTE, Field.DRY_FACTOR),
                e.map { it.field }.toSet(),
            )
        }

        @Test
        fun `trapezoid top larger than base`() {
            ConcreteCalculator.calculate(ConcreteInput(TrapezoidalFooting(1.0, 1.0, 0.3, 1.5, 0.5, 0.3)))
                .assertError(Field.TOP_LENGTH, Problem.TOO_LARGE_FOR_MEMBER)
        }

        @Test
        fun `retaining wall thicker at top than base`() {
            ConcreteCalculator.calculate(ConcreteInput(RetainingWall(5.0, 2.0, 0.2, 0.4)))
                .assertError(Field.TOP_THICKNESS, Problem.TOO_LARGE_FOR_MEMBER)
        }

        @Test
        fun `zero ratio cement and out-of-range dosage`() {
            ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 1.0), mix = MixDesign.Ratio(0.0, 2.0, 4.0)))
                .assertError(Field.MIX_CEMENT, Problem.MUST_BE_POSITIVE)
            ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 1.0), mix = MixDesign.Dosage(50.0)))
                .assertError(Field.DOSAGE, Problem.OUT_OF_RANGE)
        }

        @Test
        fun `stair with zero steps`() {
            ConcreteCalculator.calculate(ConcreteInput(Staircase(1.0, 0, 0.17, 0.28, 0.15)))
                .assertError(Field.STEPS, Problem.MUST_BE_POSITIVE)
        }

        @Test
        fun `trapezoid with zero heights is flagged`() {
            ConcreteCalculator.calculate(ConcreteInput(TrapezoidalFooting(1.0, 1.0, 0.0, 0.5, 0.5, 0.0)))
                .assertError(Field.SLOPE_HEIGHT, Problem.TOO_LARGE_FOR_MEMBER)
        }

        @Test
        fun `mix labels`() {
            assertEquals("1:2:4", MixDesign.M15.label)
            assertEquals("1:1.5:3", MixDesign.M20.label)
        }
    }

    @Test
    fun `no zero-quantity warning for normal input`() {
        val w = ConcreteCalculator.calculate(ConcreteInput(Slab(1.0, 1.0, 0.1))).ok().warnings
        assertTrue(CalcWarning.ZERO_QUANTITY !in w)
    }
}
