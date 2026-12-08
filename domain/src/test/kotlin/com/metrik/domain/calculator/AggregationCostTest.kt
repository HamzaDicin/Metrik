package com.metrik.domain.calculator

import com.metrik.domain.calculator.common.MaterialAggregator
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.concrete.ConcreteCalculator
import com.metrik.domain.calculator.concrete.ConcreteInput
import com.metrik.domain.calculator.concrete.ConcreteShape
import com.metrik.domain.calculator.concrete.MixDesign
import com.metrik.domain.calculator.masonry.BlockPreset
import com.metrik.domain.calculator.masonry.MasonryCalculator
import com.metrik.domain.calculator.masonry.MasonryInput
import com.metrik.domain.cost.CostEngine
import com.metrik.domain.cost.CostLine
import com.metrik.domain.cost.CostSettings
import com.metrik.domain.cost.LaborCost
import com.metrik.domain.calculator.common.Problem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class AggregationCostTest {

    @Test
    fun `cement from several calculations is summed and rounded once`() {
        // 3 × 310 kg: rounding each calculation gives 7 + 7 + 7 = 21 bags,
        // but the project only needs ⌈930 / 50⌉ = 19 bags.
        val one = ConcreteCalculator.calculate(
            ConcreteInput(ConcreteShape.Slab(1.0, 1.0, 1.0), mix = MixDesign.Dosage(310.0), wastePercent = 0.0),
        ).ok().value
        val lines = List(3) { one.materials() }.flatten()
        val cement = MaterialAggregator.aggregate(lines).first { it.type == MaterialType.CEMENT }
        assertNear(930.0, cement.quantity)
        assertEquals(19, MaterialAggregator.cementBags(cement.quantity))
        assertEquals(21, 3 * one.cementBags)
    }

    @Test
    fun `concrete and mortar cement combine, blocks and rebar keep their specs`() {
        val c = ConcreteCalculator.calculate(ConcreteInput(ConcreteShape.Slab(1.0, 1.0, 1.0), wastePercent = 0.0)).ok().value
        val m = MasonryCalculator.calculate(MasonryInput(10.0, 3.0, BlockPreset.HOLLOW_15.size)).ok().value
        val m20 = MasonryCalculator.calculate(MasonryInput(10.0, 3.0, BlockPreset.HOLLOW_20.size)).ok().value
        val rebar = listOf(
            MaterialLine(MaterialType.REBAR, 100.0, "12"),
            MaterialLine(MaterialType.REBAR, 50.0, "8"),
            MaterialLine(MaterialType.REBAR, 25.0, "12"),
        )
        val agg = MaterialAggregator.aggregate(c.materials() + m.materials() + m20.materials() + rebar)
        assertNear(c.cementKg + m.cementKg + m20.cementKg, agg.first { it.type == MaterialType.CEMENT }.quantity)
        assertEquals(2, agg.count { it.type == MaterialType.BLOCK })
        val steel = agg.filter { it.type == MaterialType.REBAR }
        assertEquals(listOf("8", "12"), steel.map { it.spec }) // numeric order, not "12" < "8"
        assertNear(125.0, steel.last().quantity)
    }

    @Test
    fun `zero lines are dropped`() {
        assertEquals(emptyList<MaterialLine>(), MaterialAggregator.aggregate(listOf(MaterialLine(MaterialType.SAND, 0.0))))
    }

    // ---- Cost engine ----

    @Test
    fun `full DQE breakdown in DJF (0 decimals)`() {
        // cement 10 × 2 500 = 25 000; sand 2 m³ +10 % × 8 000 = 17 600 → materials 42 600
        // labour 20 % = 8 520 → 51 120; contingency 5 % = 2 556 → 53 676; TVA 10 % = 5 367.6 → 5 368
        val r = CostEngine.compute(
            listOf(CostLine(10.0, 2500.0), CostLine(2.0, 8000.0, wastePercent = 10.0)),
            CostSettings(LaborCost.PercentOfMaterials(20.0), contingencyPercent = 5.0, taxPercent = 10.0),
            decimals = 0,
        ).ok().value
        assertEquals(BigDecimal("42600"), r.materials)
        assertEquals(BigDecimal("8520"), r.labor)
        assertEquals(BigDecimal("51120"), r.subtotal)
        assertEquals(BigDecimal("2556"), r.contingency)
        assertEquals(BigDecimal("53676"), r.totalBeforeTax)
        assertEquals(BigDecimal("5368"), r.tax)
        assertEquals(BigDecimal("59044"), r.grandTotal)
    }

    @Test
    fun `lines round half up to cents and add up exactly`() {
        val r = CostEngine.compute(
            listOf(CostLine(3.0, 1.335), CostLine(1.0, 0.005)),
            CostSettings(LaborCost.Flat(100.0)),
            decimals = 2,
        ).ok().value
        assertEquals(listOf(BigDecimal("4.01"), BigDecimal("0.01")), r.lineAmounts)
        assertEquals(BigDecimal("4.02"), r.materials)
        assertEquals(BigDecimal("104.02"), r.grandTotal)
    }

    @Test
    fun `small waste percentages are not lost to rounding`() {
        // 5 % of 100 must be 5, not 0 (guards against BigDecimal scale truncation).
        val r = CostEngine.compute(listOf(CostLine(1.0, 100.0, 5.0)), CostSettings(taxPercent = 5.0), 2).ok().value
        assertEquals(BigDecimal("105.00"), r.materials)
        assertEquals(BigDecimal("5.25"), r.tax)
    }

    @Test
    fun `empty project costs zero`() {
        val r = CostEngine.compute(emptyList(), CostSettings(), 0).ok().value
        assertEquals(0, r.grandTotal.signum())
    }

    @Test
    fun `negative price is reported for its line`() {
        CostEngine.compute(listOf(CostLine(1.0, 10.0), CostLine(1.0, -5.0)), CostSettings(), 2)
            .assertError("${CostEngine.FIELD_UNIT_PRICE}[1]", Problem.MUST_NOT_BE_NEGATIVE)
        CostEngine.compute(emptyList(), CostSettings(taxPercent = 120.0), 2)
            .assertError(CostEngine.FIELD_TAX, Problem.OUT_OF_RANGE)
    }
}
