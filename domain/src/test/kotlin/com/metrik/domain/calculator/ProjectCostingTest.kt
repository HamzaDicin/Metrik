package com.metrik.domain.calculator

import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.cost.ProjectCosting
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.DefaultPriceBook
import com.metrik.domain.pricebook.PackUnit
import com.metrik.domain.pricebook.PriceItem
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.CustomLine
import com.metrik.domain.project.LaborMode
import com.metrik.domain.project.ProjectCostSettings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class ProjectCostingTest {

    private fun calc(vararg m: MaterialLine) = BoqItem(
        uuid = "u", projectId = 1, phase = WorkPhase.SUPERSTRUCTURE, kind = BoqItemKind.CALCULATION,
        title = "t", calculatorType = CalculatorType.CONCRETE, materials = m.toList(), createdAt = 0, updatedAt = 0,
    )

    private val book = DefaultPriceBook.items("DJF").map {
        when (it.materialType) {
            MaterialType.CEMENT -> it.copy(price = 2500.0)   // per 50 kg bag
            MaterialType.SAND -> it.copy(price = 8000.0)     // per m³
            MaterialType.REBAR -> it.copy(price = 250_000.0) // per tonne
            else -> it
        }
    }

    @Test
    fun `cement is bought in whole bags across the whole project`() {
        val items = listOf(
            calc(MaterialLine(MaterialType.CEMENT, 310.0)),
            calc(MaterialLine(MaterialType.CEMENT, 310.0)),
            calc(MaterialLine(MaterialType.CEMENT, 310.0)),
        )
        val r = ProjectCosting.compute(items, book, ProjectCostSettings(), 0)
        val cement = r.materials.single()
        assertEquals(19.0, cement.packs) // ⌈930 / 50⌉
        assertEquals(BigDecimal("47500"), r.breakdown.ok().value.materials)
    }

    @Test
    fun `sand is priced on fractional cubic metres`() {
        val r = ProjectCosting.compute(listOf(calc(MaterialLine(MaterialType.SAND, 0.44))), book, ProjectCostSettings(), 0)
        assertEquals(0.44, r.materials.single().packs!!, 1e-9)
        assertEquals(BigDecimal("3520"), r.breakdown.ok().value.materials)
    }

    @Test
    fun `specific rebar price overrides the per-tonne price`() {
        val bar12 = PriceItem.rebarPerBar(12, 3000.0, "DJF") // 10.65 kg per 12 m bar
        val items = listOf(calc(MaterialLine(MaterialType.REBAR, 100.0, "12"), MaterialLine(MaterialType.REBAR, 100.0, "8")))
        val r = ProjectCosting.compute(items, book + bar12, ProjectCostSettings(), 0)
        val d12 = r.materials.first { it.material.spec == "12" }
        val d8 = r.materials.first { it.material.spec == "8" }
        assertEquals(PackUnit.BAR, d12.priceItem!!.packUnit)
        assertEquals(10.0, d12.packs) // ⌈100 / 10.65⌉
        assertEquals(PackUnit.TON, d8.priceItem!!.packUnit)
        assertEquals(0.1, d8.packs!!, 1e-9)
        // 10 × 3 000 + 0.1 × 250 000
        assertEquals(BigDecimal("55000"), r.breakdown.ok().value.materials)
    }

    @Test
    fun `unpriced materials are flagged and ready-mix is not double counted`() {
        val items = listOf(calc(MaterialLine(MaterialType.CONCRETE, 1.0), MaterialLine(MaterialType.GRAVEL, 0.88)))
        val r = ProjectCosting.compute(items, book, ProjectCostSettings(), 0)
        assertEquals(1, r.unpricedCount) // gravel price 0; concrete is information only
        assertTrue(r.materials.first { it.material.type == MaterialType.CONCRETE }.infoOnly)
        assertNull(r.materials.first { it.material.type == MaterialType.CONCRETE }.priceItem)
        assertEquals(0, r.breakdown.ok().value.grandTotal.signum())
    }

    @Test
    fun `custom lines, labour, contingency and tax`() {
        val custom = BoqItem(
            uuid = "c", projectId = 1, phase = WorkPhase.CUSTOM, kind = BoqItemKind.CUSTOM, title = "Installation de chantier",
            custom = CustomLine(1.0, "forfait", 100_000.0), createdAt = 0, updatedAt = 0,
        )
        val items = listOf(calc(MaterialLine(MaterialType.CEMENT, 500.0)), custom)
        val settings = ProjectCostSettings(LaborMode.FLAT, 50_000.0, contingencyPercent = 10.0, taxPercent = 10.0)
        val b = ProjectCosting.compute(items, book, settings, 0).breakdown.ok().value
        // materials 10 bags × 2 500 + 100 000 = 125 000; + labour 50 000 = 175 000
        // contingency 17 500 → 192 500; tax 19 250 → 211 750
        assertEquals(BigDecimal("125000"), b.materials)
        assertEquals(BigDecimal("211750"), b.grandTotal)
    }

    @Test
    fun `default book covers every material the calculators produce except ready-mix`() {
        val types = DefaultPriceBook.items("DJF").map { it.materialType }.toSet()
        val missing = MaterialType.entries.toSet() - types
        assertEquals(setOf(MaterialType.CONCRETE), missing)
        assertTrue(DefaultPriceBook.items("DJF").all { it.price == 0.0 && it.currencyCode == "DJF" })
    }

    @Test
    fun `model invariants`() {
        assertThrows<IllegalArgumentException> {
            BoqItem(uuid = "x", projectId = 1, phase = WorkPhase.CUSTOM, kind = BoqItemKind.CUSTOM, title = "x", createdAt = 0, updatedAt = 0)
        }
        assertThrows<IllegalArgumentException> {
            PriceItem(materialType = MaterialType.SAND, packUnit = PackUnit.M3, packSize = 0.0, wholePacks = false, price = 1.0, currencyCode = "DJF")
        }
    }
}
