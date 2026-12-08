package com.metrik.domain.calculator

import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.Opening
import com.metrik.domain.calculator.common.Problem
import com.metrik.domain.calculator.earthworks.EarthworksCalculator
import com.metrik.domain.calculator.earthworks.EarthworksInput
import com.metrik.domain.calculator.earthworks.ExcavationType
import com.metrik.domain.calculator.masonry.BlockPreset
import com.metrik.domain.calculator.masonry.MasonryCalculator
import com.metrik.domain.calculator.masonry.MasonryInput
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.ceil

class MasonryEarthworksTest {

    private val door = Opening(0.9, 2.1)
    private val windows = Opening(1.2, 1.2, count = 2)

    @Test
    fun `blockwork with openings`() {
        val input = MasonryInput(10.0, 3.0, BlockPreset.HOLLOW_15.size, listOf(door, windows), jointM = 0.01, wastePercent = 0.0)
        val r = MasonryCalculator.calculate(input).ok().value
        val net = 30.0 - 1.89 - 2.88 // 25.23 m²
        val module = 0.41 * 0.21
        assertNear(4.77, r.openingsAreaM2)
        assertNear(net, r.netAreaM2)
        assertNear(1 / module, r.blocksPerM2)                // 11.61 / m²
        assertEquals(ceil(net / module).toInt(), r.blocks)   // 294
        val wet = net * 0.15 * (1 - 0.08 / module)
        assertNear(wet, r.mortarWetM3)
        assertNear(wet * 1.33 / 5 * 1440, r.cementKg)        // 1:4 mortar
        assertNear(wet * 1.33 * 4 / 5, r.sandM3)
        assertEquals(ceil(r.cementKg / 50).toInt(), r.cementBags)
        assertEquals("40x20x15", r.blockSpec)
    }

    @Test
    fun `waste rounds blocks up`() {
        val r = MasonryCalculator.calculate(MasonryInput(10.0, 3.0, BlockPreset.HOLLOW_20.size, jointM = 0.01, wastePercent = 5.0)).ok().value
        assertEquals(ceil(30 / (0.41 * 0.21) * 1.05).toInt(), r.blocks)
    }

    @Test
    fun `clay bricks give about 59 per m2 with 10 mm joints`() {
        val r = MasonryCalculator.calculate(MasonryInput(1.0, 1.0, BlockPreset.CLAY_BRICK.size, jointM = 0.01, wastePercent = 0.0)).ok().value
        assertNear(1 / (0.225 * 0.075), r.blocksPerM2) // 59.26
        assertEquals("21.5x6.5x10.3", r.blockSpec)
    }

    @Test
    fun `openings larger than the wall clamp to zero with a warning`() {
        val r = MasonryCalculator.calculate(
            MasonryInput(2.0, 2.0, BlockPreset.HOLLOW_15.size, listOf(Opening(3.0, 3.0))),
        ).ok()
        assertEquals(0.0, r.value.netAreaM2)
        assertEquals(0, r.value.blocks)
        assertEquals(0, r.value.cementBags)
        assertTrue(CalcWarning.OPENINGS_EXCEED_AREA in r.warnings)
        assertTrue(CalcWarning.ZERO_QUANTITY in r.warnings)
    }

    @Test
    fun `invalid opening is reported by index`() {
        MasonryCalculator.calculate(MasonryInput(5.0, 3.0, BlockPreset.HOLLOW_15.size, listOf(door, Opening(0.0, 1.0))))
            .assertError("${Field.OPENING_WIDTH}[1]", Problem.MUST_BE_POSITIVE)
    }

    @Test
    fun `joint over 5 cm is rejected`() {
        MasonryCalculator.calculate(MasonryInput(5.0, 3.0, BlockPreset.HOLLOW_15.size, jointM = 0.08))
            .assertError(Field.JOINT, Problem.OUT_OF_RANGE)
    }

    @Test
    fun `trench excavation, bulking and trucks`() {
        // bank 10 × 0.6 × 1 = 6; loose 7.5; backfill 2 × 1.3 = 2.6; surplus 4.9
        val r = EarthworksCalculator.calculate(
            EarthworksInput(ExcavationType.TRENCH, 10.0, 0.6, 1.0, swellPercent = 25.0, backfillCompactedM3 = 2.0),
        ).ok().value
        assertNear(6.0, r.bankVolumeM3)
        assertNear(7.5, r.looseVolumeM3)
        assertNear(2.6, r.backfillLooseM3)
        assertNear(4.9, r.surplusLooseM3)
        assertEquals(0.0, r.importLooseM3)
        assertEquals(1, r.truckLoadsAll)
        assertEquals(1, r.truckLoadsSurplus)
    }

    @Test
    fun `pits multiply by count and exact truck loads do not round up`() {
        // 4 pits × 2 × 2 × 1 = 16 bank; loose 20 → exactly 2 loads of 10 m³
        val r = EarthworksCalculator.calculate(EarthworksInput(ExcavationType.PIT, 2.0, 2.0, 1.0, count = 4)).ok().value
        assertNear(16.0, r.bankVolumeM3)
        assertEquals(2, r.truckLoadsAll)
    }

    @Test
    fun `backfill larger than excavation needs imported fill`() {
        val r = EarthworksCalculator.calculate(
            EarthworksInput(ExcavationType.TRENCH, 10.0, 0.6, 1.0, backfillCompactedM3 = 10.0),
        ).ok()
        assertNear(5.5, r.value.importLooseM3) // 13 − 7.5
        assertEquals(0, r.value.truckLoadsSurplus)
        assertTrue(CalcWarning.BACKFILL_EXCEEDS_EXCAVATION in r.warnings)
    }

    @Test
    fun `site strip with zero swell`() {
        val r = EarthworksCalculator.calculate(EarthworksInput(ExcavationType.SITE_STRIP, 20.0, 15.0, 0.2, swellPercent = 0.0)).ok().value
        assertNear(60.0, r.bankVolumeM3)
        assertNear(60.0, r.looseVolumeM3)
    }

    @Test
    fun `earthworks validation`() {
        EarthworksCalculator.calculate(EarthworksInput(ExcavationType.PIT, 2.0, 2.0, 1.0, compactionFactor = 0.5))
            .assertError(Field.COMPACTION, Problem.OUT_OF_RANGE)
        EarthworksCalculator.calculate(EarthworksInput(ExcavationType.PIT, 2.0, 2.0, 1.0, truckCapacityM3 = 0.0))
            .assertError(Field.TRUCK_CAPACITY, Problem.MUST_BE_POSITIVE)
        EarthworksCalculator.calculate(EarthworksInput(ExcavationType.PIT, 2.0, 2.0, 0.0))
            .assertError(Field.DEPTH, Problem.MUST_BE_POSITIVE)
    }
}
