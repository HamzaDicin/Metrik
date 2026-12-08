package com.metrik.domain.calculator.finishing

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.calculator.common.withWaste

data class PaintInput(
    val surface: Surface,
    val coats: Int = 2,
    /** Spreading rate of the finish paint per coat, m²/L. */
    val coverageM2PerL: Double = 10.0,
    val primer: Boolean = true,
    val primerCoverageM2PerL: Double = 12.0,
    val primerCoats: Int = 1,
    val bucketL: Double = 20.0,
    val wastePercent: Double = 5.0,
)

data class PaintResult(
    val netAreaM2: Double,
    val paintLiters: Double,
    val paintBuckets: Int,
    val primerLiters: Double,
    val primerBuckets: Int,
) {
    fun materials() = listOf(MaterialLine(MaterialType.PAINT, paintLiters), MaterialLine(MaterialType.PRIMER, primerLiters))
}

object PaintCalculator {
    /** Litres = area × coats / coverage × (1 + waste); buckets rounded up. */
    fun calculate(input: PaintInput): CalcResult<PaintResult> = calculate(
        checks = {
            input.surface.validate(this)
            positiveInt(Field.COATS, input.coats)
            positive(Field.COVERAGE, input.coverageM2PerL)
            if (input.primer) {
                positive(Field.PRIMER_COVERAGE, input.primerCoverageM2PerL)
                positiveInt(Field.COATS, input.primerCoats)
            }
            positive(Field.BUCKET_SIZE, input.bucketL)
            percent(Field.WASTE, input.wastePercent)
        },
    ) {
        val area = input.surface.net()
        val paint = withWaste(area.net * input.coats / input.coverageM2PerL, input.wastePercent)
        val primer = if (input.primer) {
            withWaste(area.net * input.primerCoats / input.primerCoverageM2PerL, input.wastePercent)
        } else {
            0.0
        }
        CalcResult.Success(
            PaintResult(
                netAreaM2 = area.net,
                paintLiters = paint,
                paintBuckets = ceilUnits(paint / input.bucketL),
                primerLiters = primer,
                primerBuckets = ceilUnits(primer / input.bucketL),
            ),
            area.warnings(),
        )
    }
}
