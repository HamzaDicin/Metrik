package com.metrik.domain.calculator.earthworks

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import kotlin.math.max

enum class ExcavationType { TRENCH, PIT, SITE_STRIP }

/**
 * @param swellPercent bulking (foisonnement): loose volume = bank × (1 + swell).
 *   Typical: sand 10–15 %, ordinary soil 20–30 %, clay 30–40 %, rock 50–70 %.
 * @param backfillCompactedM3 compacted volume to backfill (remblai), 0 if none.
 * @param compactionFactor loose m³ needed per compacted m³ of backfill (e.g. 1.3).
 */
data class EarthworksInput(
    val type: ExcavationType,
    val lengthM: Double,
    val widthM: Double,
    val depthM: Double,
    val count: Int = 1,
    val swellPercent: Double = 25.0,
    val backfillCompactedM3: Double = 0.0,
    val compactionFactor: Double = 1.3,
    val truckCapacityM3: Double = 10.0,
)

data class EarthworksResult(
    /** In-place (bank) volume excavated, m³. */
    val bankVolumeM3: Double,
    /** Volume once dug out and bulked, m³ — what trucks carry. */
    val looseVolumeM3: Double,
    /** Loose material needed for the compacted backfill, m³. */
    val backfillLooseM3: Double,
    /** Loose spoil left after backfill, to haul away, m³. */
    val surplusLooseM3: Double,
    /** Loose fill to bring in when backfill exceeds what was dug, m³. */
    val importLooseM3: Double,
    /** Truck loads to remove all excavated material. */
    val truckLoadsAll: Int,
    /** Truck loads to remove only the surplus (after reusing spoil as backfill). */
    val truckLoadsSurplus: Int,
) {
    fun materials() = listOf(
        MaterialLine(MaterialType.EXCAVATION, bankVolumeM3),
        MaterialLine(MaterialType.HAULAGE, surplusLooseM3),
        MaterialLine(MaterialType.BACKFILL, importLooseM3),
    )
}

object EarthworksCalculator {
    fun calculate(input: EarthworksInput): CalcResult<EarthworksResult> = calculate(
        checks = {
            positive(Field.LENGTH, input.lengthM); positive(Field.WIDTH, input.widthM); positive(Field.DEPTH, input.depthM)
            positiveInt(Field.COUNT, input.count)
            percent(Field.SWELL, input.swellPercent, max = 200.0)
            nonNegative(Field.BACKFILL, input.backfillCompactedM3)
            range(Field.COMPACTION, input.compactionFactor, 1.0, 2.0)
            positive(Field.TRUCK_CAPACITY, input.truckCapacityM3)
        },
    ) {
        val bank = input.lengthM * input.widthM * input.depthM * input.count
        val loose = bank * (1 + input.swellPercent / 100.0)
        val backfillLoose = input.backfillCompactedM3 * input.compactionFactor
        val surplus = max(0.0, loose - backfillLoose)
        val import = max(0.0, backfillLoose - loose)
        CalcResult.Success(
            EarthworksResult(
                bankVolumeM3 = bank,
                looseVolumeM3 = loose,
                backfillLooseM3 = backfillLoose,
                surplusLooseM3 = surplus,
                importLooseM3 = import,
                truckLoadsAll = ceilUnits(loose / input.truckCapacityM3),
                truckLoadsSurplus = ceilUnits(surplus / input.truckCapacityM3),
            ),
            if (import > 0) listOf(CalcWarning.BACKFILL_EXCEEDS_EXCAVATION) else emptyList(),
        )
    }
}
