package com.metrik.domain.calculator

import com.metrik.domain.calculator.convert.AreaUnit
import com.metrik.domain.calculator.convert.Converter
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.calculator.convert.StrengthUnit
import com.metrik.domain.calculator.convert.VolumeUnit
import com.metrik.domain.calculator.convert.WeightUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ConverterTest {
    @Test
    fun length() {
        assertNear(0.3048, Converter.convert(1.0, LengthUnit.FT, LengthUnit.M))
        assertNear(12.0, Converter.convert(1.0, LengthUnit.FT, LengthUnit.IN))
        assertNear(250.0, Converter.convert(25.0, LengthUnit.CM, LengthUnit.MM))
        assertNear(3.28084, Converter.convert(1.0, LengthUnit.M, LengthUnit.FT), 1e-5)
    }

    @Test
    fun area() {
        assertNear(10.7639, Converter.convert(1.0, AreaUnit.M2, AreaUnit.FT2), 1e-4)
        assertNear(2.47105, Converter.convert(1.0, AreaUnit.HA, AreaUnit.ACRE), 1e-5)
    }

    @Test
    fun volume() {
        assertNear(1000.0, Converter.convert(1.0, VolumeUnit.M3, VolumeUnit.L))
        assertNear(1.30795, Converter.convert(1.0, VolumeUnit.M3, VolumeUnit.YD3), 1e-5)
        assertNear(35.3147, Converter.convert(1.0, VolumeUnit.M3, VolumeUnit.FT3), 1e-4)
    }

    @Test
    fun weight() {
        assertNear(2204.62, Converter.convert(1.0, WeightUnit.T, WeightUnit.LB), 1e-2)
        assertNear(1000.0, Converter.convert(1.0, WeightUnit.T, WeightUnit.KG))
    }

    @Test
    fun `concrete strength MPa to PSI`() {
        assertNear(145.038, Converter.convert(1.0, StrengthUnit.MPA, StrengthUnit.PSI), 1e-3)
        assertNear(3625.94, Converter.convert(25.0, StrengthUnit.MPA, StrengthUnit.PSI), 1e-2)
        assertNear(20.684, Converter.convert(3000.0, StrengthUnit.PSI, StrengthUnit.MPA), 1e-3)
        assertNear(254.93, Converter.convert(25.0, StrengthUnit.MPA, StrengthUnit.KG_CM2), 1e-2)
    }

    @Test
    fun `round trip is lossless`() {
        LengthUnit.entries.forEach { u -> assertNear(7.5, Converter.convert(Converter.convert(7.5, LengthUnit.M, u), u, LengthUnit.M)) }
    }

    @Test
    fun `steel table`() {
        val t = Converter.steelTable()
        assertEquals(listOf(6, 8, 10, 12, 14, 16, 20, 25, 32), t.map { it.diameterMm })
        val d12 = t.first { it.diameterMm == 12 }
        assertNear(0.88779, d12.kgPerM, 1e-5)
        assertNear(10.6535, d12.kgPer12mBar, 1e-4)
        assertNear(93.865, d12.barsPerTon, 1e-3)
    }
}
