package com.metrik.domain.pricebook

import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.rebar.Rebar

/** How a material is sold. Labels are localized by the UI. */
enum class PackUnit { BAG, M3, M2, TON, KG, PIECE, LITRE, BUCKET, BAR, BOX }

/**
 * A unit price in the price book.
 *
 * @param spec "" applies to every variant of [materialType]; a value such as
 *   "12" (rebar Ø12) or "40x20x15" (block size) overrides it for that variant.
 * @param packSize how many base units one pack holds (a 50 kg bag = 50 kg of
 *   cement, a 20 L bucket = 20 L, a tonne of steel = 1000 kg).
 * @param wholePacks true when only whole packs can be bought (bags, buckets, bars).
 * @param name free label; null for built-in materials, which the UI names.
 */
data class PriceItem(
    val id: Long = 0,
    val materialType: MaterialType,
    val spec: String = "",
    val name: String? = null,
    val packUnit: PackUnit,
    val packSize: Double,
    val wholePacks: Boolean,
    val price: Double,
    val currencyCode: String,
    val updatedAt: Long = 0,
) {
    init {
        require(packSize > 0) { "Pack size must be positive" }
    }

    val isPriced: Boolean get() = price > 0.0

    companion object {
        /** Price per 12 m commercial bar of one diameter. */
        fun rebarPerBar(diameterMm: Int, price: Double, currencyCode: String, stockLengthM: Double = 12.0) = PriceItem(
            materialType = MaterialType.REBAR,
            spec = diameterMm.toString(),
            packUnit = PackUnit.BAR,
            packSize = Rebar.unitWeight(diameterMm.toDouble()) * stockLengthM,
            wholePacks = true,
            price = price,
            currencyCode = currencyCode,
        )
    }
}

/**
 * Default catalogue. Prices start at 0: local prices vary too much between
 * countries and months to ship sensible defaults, so the user enters theirs.
 */
object DefaultPriceBook {
    fun items(currencyCode: String): List<PriceItem> {
        fun p(type: MaterialType, unit: PackUnit, size: Double, whole: Boolean, spec: String = "") =
            PriceItem(materialType = type, spec = spec, packUnit = unit, packSize = size, wholePacks = whole, price = 0.0, currencyCode = currencyCode)
        return listOf(
            p(MaterialType.CEMENT, PackUnit.BAG, 50.0, true),
            p(MaterialType.SAND, PackUnit.M3, 1.0, false),
            p(MaterialType.GRAVEL, PackUnit.M3, 1.0, false),
            p(MaterialType.WATER, PackUnit.M3, 1000.0, false),
            p(MaterialType.REBAR, PackUnit.TON, 1000.0, false),
            p(MaterialType.FORMWORK, PackUnit.M2, 1.0, false),
            p(MaterialType.BLOCK, PackUnit.PIECE, 1.0, true, "40x20x10"),
            p(MaterialType.BLOCK, PackUnit.PIECE, 1.0, true, "40x20x15"),
            p(MaterialType.BLOCK, PackUnit.PIECE, 1.0, true, "40x20x20"),
            p(MaterialType.TILE, PackUnit.M2, 1.0, false),
            p(MaterialType.TILE_ADHESIVE, PackUnit.BAG, 25.0, true),
            p(MaterialType.GROUT, PackUnit.BAG, 5.0, true),
            p(MaterialType.PAINT, PackUnit.BUCKET, 20.0, true),
            p(MaterialType.PRIMER, PackUnit.BUCKET, 20.0, true),
            p(MaterialType.ROOF_SHEET, PackUnit.PIECE, 1.0, true),
            p(MaterialType.RIDGE_CAP, PackUnit.PIECE, 1.0, true),
            p(MaterialType.EXCAVATION, PackUnit.M3, 1.0, false),
            p(MaterialType.HAULAGE, PackUnit.M3, 1.0, false),
            p(MaterialType.BACKFILL, PackUnit.M3, 1.0, false),
        )
    }
}
