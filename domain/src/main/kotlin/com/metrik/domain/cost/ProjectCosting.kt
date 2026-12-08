package com.metrik.domain.cost

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.MaterialAggregator
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.pricebook.PriceItem
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.ProjectCostSettings

/** A master-list material with its price, if one is set. */
data class PricedMaterial(
    val material: MaterialLine,
    val priceItem: PriceItem?,
    /** Packs to buy (whole for bags/buckets, fractional for m³, t…), or null when unpriced. */
    val packs: Double?,
) {
    /** True when there is no price book entry or its price is still 0. */
    val needsPrice: Boolean get() = priceItem?.isPriced != true

    /** Listed for information only: ready-mix concrete without its own price (see [ProjectCosting]). */
    val infoOnly: Boolean get() = material.type in ProjectCosting.INFO_ONLY_UNLESS_PRICED && needsPrice
}

data class ProjectCostReport(
    val materials: List<PricedMaterial>,
    val customItems: List<BoqItem>,
    val breakdown: CalcResult<CostBreakdown>,
) {
    /** Materials left out of the total for lack of a price (information-only lines excluded). */
    val unpricedCount: Int get() = materials.count { it.needsPrice && !it.infoOnly }
}

object ProjectCosting {

    /**
     * Ready-mix concrete is listed for information only: its cement, sand and
     * gravel are already priced individually, so pricing both would double count.
     * A user who buys ready-mix can price CONCRETE in the price book and set the
     * constituents to 0.
     */
    internal val INFO_ONLY_UNLESS_PRICED = setOf(MaterialType.CONCRETE)

    /** Finds the most specific price: exact spec first, then the generic ("") entry. */
    fun findPrice(material: MaterialLine, book: List<PriceItem>): PriceItem? =
        book.firstOrNull { it.materialType == material.type && it.spec == material.spec && material.spec.isNotEmpty() }
            ?: book.firstOrNull { it.materialType == material.type && it.spec.isEmpty() }

    fun packsFor(quantity: Double, item: PriceItem): Double {
        val packs = quantity / item.packSize
        return if (item.wholePacks) ceilUnits(packs).toDouble() else packs
    }

    fun compute(
        items: List<BoqItem>,
        book: List<PriceItem>,
        settings: ProjectCostSettings,
        decimals: Int,
    ): ProjectCostReport {
        val master = MaterialAggregator.aggregate(items.flatMap { it.materials })
        val priced = master.map { m ->
            val price = findPrice(m, book)
            PricedMaterial(m, price, price?.let { packsFor(m.quantity, it) })
        }
        val custom = items.filter { it.custom != null }
        val lines = priced
            .filter { it.priceItem != null && !it.infoOnly }
            .map { CostLine(it.packs ?: 0.0, it.priceItem!!.price) } +
            custom.map { c -> c.custom!!.let { CostLine(it.quantity, it.unitPrice, it.wastePercent) } }
        return ProjectCostReport(priced, custom, CostEngine.compute(lines, settings.toCostSettings(), decimals))
    }
}
