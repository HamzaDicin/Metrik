package com.metrik.domain.calculator.convert

import com.metrik.domain.calculator.rebar.Rebar

/** A unit with a linear factor to the SI base unit of its dimension. */
interface LinearUnit {
    val toBase: Double
    val symbol: String
}

enum class LengthUnit(override val toBase: Double, override val symbol: String) : LinearUnit {
    MM(0.001, "mm"), CM(0.01, "cm"), M(1.0, "m"), KM(1000.0, "km"),
    IN(0.0254, "in"), FT(0.3048, "ft"), YD(0.9144, "yd"),
}

enum class AreaUnit(override val toBase: Double, override val symbol: String) : LinearUnit {
    MM2(1e-6, "mm²"), CM2(1e-4, "cm²"), M2(1.0, "m²"), HA(10_000.0, "ha"),
    IN2(0.00064516, "in²"), FT2(0.09290304, "ft²"), YD2(0.83612736, "yd²"), ACRE(4046.8564224, "acre"),
}

enum class VolumeUnit(override val toBase: Double, override val symbol: String) : LinearUnit {
    L(0.001, "L"), CM3(1e-6, "cm³"), M3(1.0, "m³"),
    IN3(1.6387064e-5, "in³"), FT3(0.028316846592, "ft³"), YD3(0.764554857984, "yd³"),
    GAL_US(0.003785411784, "gal (US)"), GAL_UK(0.00454609, "gal (UK)"),
}

enum class WeightUnit(override val toBase: Double, override val symbol: String) : LinearUnit {
    G(0.001, "g"), KG(1.0, "kg"), T(1000.0, "t"),
    LB(0.45359237, "lb"), SHORT_TON(907.18474, "ton (US)"), LONG_TON(1016.0469088, "ton (UK)"),
}

/** Concrete strength: base unit MPa (= N/mm²). */
enum class StrengthUnit(override val toBase: Double, override val symbol: String) : LinearUnit {
    MPA(1.0, "MPa"),
    N_MM2(1.0, "N/mm²"),
    PSI(0.006894757293168361, "psi"),
    KSI(6.894757293168361, "ksi"),
    KG_CM2(0.0980665, "kgf/cm²"),
    BAR(0.1, "bar"),
}

object Converter {
    fun <U : LinearUnit> convert(value: Double, from: U, to: U): Double = value * from.toBase / to.toBase

    /** Steel quick table: kg/m and kg per 12 m bar for each standard diameter. */
    data class SteelRow(val diameterMm: Int, val kgPerM: Double, val kgPer12mBar: Double, val barsPerTon: Double)

    fun steelTable(stockLengthM: Double = 12.0): List<SteelRow> = Rebar.STANDARD_DIAMETERS.map { d ->
        val w = Rebar.unitWeight(d.toDouble())
        SteelRow(d, w, w * stockLengthM, 1000.0 / (w * stockLengthM))
    }
}
