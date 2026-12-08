package com.metrik.domain.calculator.common

/** Base unit each material is measured in before rounding to packs. */
enum class MaterialUnit { KG, M3, M2, M, L, PCS }

/**
 * Materials that roll up into the project's master shopping list.
 * Quantities are kept in base units (cement in kg, not bags) so totals across
 * calculations are rounded only once, at the end.
 */
enum class MaterialType(val unit: MaterialUnit) {
    CONCRETE(MaterialUnit.M3),
    CEMENT(MaterialUnit.KG),
    SAND(MaterialUnit.M3),
    GRAVEL(MaterialUnit.M3),
    WATER(MaterialUnit.L),
    FORMWORK(MaterialUnit.M2),
    REBAR(MaterialUnit.KG),
    BLOCK(MaterialUnit.PCS),
    /** Tiles are measured and priced by area; the piece count is shown by the calculator. */
    TILE(MaterialUnit.M2),
    TILE_ADHESIVE(MaterialUnit.KG),
    GROUT(MaterialUnit.KG),
    PAINT(MaterialUnit.L),
    PRIMER(MaterialUnit.L),
    ROOF_SHEET(MaterialUnit.PCS),
    RIDGE_CAP(MaterialUnit.PCS),
    EXCAVATION(MaterialUnit.M3),
    HAULAGE(MaterialUnit.M3),
    BACKFILL(MaterialUnit.M3),
}

/**
 * @param spec distinguishes variants that must not be summed together,
 * e.g. rebar diameter ("12") or block size ("0.40x0.20x0.15").
 */
data class MaterialLine(val type: MaterialType, val quantity: Double, val spec: String = "") {
    val unit: MaterialUnit get() = type.unit
}

object MaterialAggregator {
    /** Sums identical materials (same type and spec) across any number of calculations. */
    fun aggregate(lines: Iterable<MaterialLine>): List<MaterialLine> =
        lines.groupBy { it.type to it.spec }
            .map { (key, group) -> MaterialLine(key.first, group.sumOf { it.quantity }, key.second) }
            .filter { it.quantity > EPS }
            .sortedWith(compareBy({ it.type.ordinal }, { it.spec.toDoubleOrNull() ?: Double.MAX_VALUE }, { it.spec }))

    /** Cement bags for a total mass — rounded up once, on the grand total. */
    fun cementBags(cementKg: Double, bagKg: Double = Defaults.CEMENT_BAG_KG): Int = ceilUnits(cementKg / bagKg)
}

/** Default constants used across calculators; every one is editable from the UI. */
object Defaults {
    const val CEMENT_BAG_KG = 50.0
    /** Bulk density of cement, kg/m³. */
    const val CEMENT_DENSITY = 1440.0
    /** Loose bulk density of sand, kg/m³ (for tonnage). */
    const val SAND_DENSITY = 1600.0
    /** Loose bulk density of coarse aggregate, kg/m³. */
    const val GRAVEL_DENSITY = 1500.0
    const val CONCRETE_DRY_FACTOR = 1.54
    const val MORTAR_DRY_FACTOR = 1.33
    const val PLASTER_DRY_FACTOR = 1.27
    const val WATER_CEMENT_RATIO = 0.5
    const val CONCRETE_WASTE = 5.0
    const val STOCK_BAR_LENGTH = 12.0
    /** Steel unit-weight divisor: kg/m = d² / 162.2 (d in mm). */
    const val STEEL_DIVISOR = 162.2
}
