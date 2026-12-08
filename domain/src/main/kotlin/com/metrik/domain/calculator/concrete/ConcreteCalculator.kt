package com.metrik.domain.calculator.concrete

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Defaults
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.calculator.common.withWaste

/** How the concrete is proportioned. */
sealed interface MixDesign {
    /** Volume batching cement : sand : gravel, used with the dry volume factor. */
    data class Ratio(val cement: Double, val sand: Double, val gravel: Double) : MixDesign {
        val label: String get() = listOf(cement, sand, gravel).joinToString(":") { fmt(it) }
    }

    /**
     * Francophone "dosage": cement in kg per m³ of finished concrete, with sand
     * and gravel in m³ per m³ of concrete (default 400 L sand + 800 L gravel).
     */
    data class Dosage(
        val cementKgPerM3: Double,
        val sandM3PerM3: Double = 0.4,
        val gravelM3PerM3: Double = 0.8,
    ) : MixDesign

    companion object {
        val M7_5 = Ratio(1.0, 3.0, 6.0)
        val M15 = Ratio(1.0, 2.0, 4.0)
        val M20 = Ratio(1.0, 1.5, 3.0)
        val DOSAGE_300 = Dosage(300.0)
        val DOSAGE_350 = Dosage(350.0)
        val DOSAGE_400 = Dosage(400.0)

        private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
    }
}

data class ConcreteInput(
    val shape: ConcreteShape,
    val count: Int = 1,
    val mix: MixDesign = MixDesign.M15,
    val dryVolumeFactor: Double = Defaults.CONCRETE_DRY_FACTOR,
    val wastePercent: Double = Defaults.CONCRETE_WASTE,
    val waterCementRatio: Double = Defaults.WATER_CEMENT_RATIO,
    val bagSizeKg: Double = Defaults.CEMENT_BAG_KG,
    val cementDensity: Double = Defaults.CEMENT_DENSITY,
    val sandDensity: Double = Defaults.SAND_DENSITY,
    val gravelDensity: Double = Defaults.GRAVEL_DENSITY,
)

data class ConcreteResult(
    /** Geometric volume of all elements, m³. */
    val netWetVolume: Double,
    /** Volume to order, including waste, m³. */
    val wetVolume: Double,
    /** Loose dry materials volume (wet × dry factor), m³. */
    val dryVolume: Double,
    val cementKg: Double,
    val cementBags: Int,
    val sandM3: Double,
    val sandTons: Double,
    val gravelM3: Double,
    val gravelTons: Double,
    val waterLiters: Double,
    val formworkM2: Double,
) {
    fun materials(): List<MaterialLine> = listOf(
        MaterialLine(MaterialType.CONCRETE, wetVolume),
        MaterialLine(MaterialType.CEMENT, cementKg),
        MaterialLine(MaterialType.SAND, sandM3),
        MaterialLine(MaterialType.GRAVEL, gravelM3),
        MaterialLine(MaterialType.WATER, waterLiters),
        MaterialLine(MaterialType.FORMWORK, formworkM2),
    )
}

object ConcreteCalculator {

    fun calculate(input: ConcreteInput): CalcResult<ConcreteResult> = calculate(
        checks = {
            input.shape.validate(this)
            positiveInt(Field.COUNT, input.count)
            range(Field.DRY_FACTOR, input.dryVolumeFactor, 1.0, 2.0)
            percent(Field.WASTE, input.wastePercent)
            range(Field.WATER_CEMENT, input.waterCementRatio, 0.2, 1.0)
            positive(Field.BAG_SIZE, input.bagSizeKg)
            positive(Field.DENSITY, input.cementDensity)
            positive(Field.DENSITY, input.sandDensity)
            positive(Field.DENSITY, input.gravelDensity)
            when (val m = input.mix) {
                is MixDesign.Ratio -> {
                    positive(Field.MIX_CEMENT, m.cement)
                    nonNegative(Field.MIX_SAND, m.sand)
                    nonNegative(Field.MIX_GRAVEL, m.gravel)
                }
                is MixDesign.Dosage -> {
                    range(Field.DOSAGE, m.cementKgPerM3, 100.0, 800.0)
                    nonNegative(Field.MIX_SAND, m.sandM3PerM3)
                    nonNegative(Field.MIX_GRAVEL, m.gravelM3PerM3)
                }
            }
        },
    ) {
        val net = input.shape.volume * input.count
        val wet = withWaste(net, input.wastePercent)
        val dry = wet * input.dryVolumeFactor

        val cementKg: Double
        val sand: Double
        val gravel: Double
        when (val m = input.mix) {
            is MixDesign.Ratio -> {
                val parts = m.cement + m.sand + m.gravel
                cementKg = dry * m.cement / parts * input.cementDensity
                sand = dry * m.sand / parts
                gravel = dry * m.gravel / parts
            }
            is MixDesign.Dosage -> {
                cementKg = wet * m.cementKgPerM3
                sand = wet * m.sandM3PerM3
                gravel = wet * m.gravelM3PerM3
            }
        }

        val result = ConcreteResult(
            netWetVolume = net,
            wetVolume = wet,
            dryVolume = dry,
            cementKg = cementKg,
            cementBags = ceilUnits(cementKg / input.bagSizeKg),
            sandM3 = sand,
            sandTons = sand * input.sandDensity / 1000.0,
            gravelM3 = gravel,
            gravelTons = gravel * input.gravelDensity / 1000.0,
            waterLiters = cementKg * input.waterCementRatio,
            formworkM2 = input.shape.formworkArea * input.count,
        )
        CalcResult.Success(result, if (net <= 0.0) listOf(CalcWarning.ZERO_QUANTITY) else emptyList())
    }
}
