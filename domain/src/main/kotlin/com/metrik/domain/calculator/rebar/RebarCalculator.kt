package com.metrik.domain.calculator.rebar

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.Defaults
import com.metrik.domain.calculator.common.EPS
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.Validator
import com.metrik.domain.calculator.common.calculate
import com.metrik.domain.calculator.common.ceilUnits
import com.metrik.domain.calculator.common.floorUnits
import com.metrik.domain.calculator.common.withWaste
import kotlin.math.max

object Rebar {
    /** Commercial diameters, mm. */
    val STANDARD_DIAMETERS = listOf(6, 8, 10, 12, 14, 16, 20, 25, 32)

    /** Unit weight in kg/m: d² / 162.2 (d in mm). Ø12 → 0.888 kg/m. */
    fun unitWeight(diameterMm: Double): Double = diameterMm * diameterMm / Defaults.STEEL_DIVISOR

    /** Default 135° hook length for links: max(10·d, 75 mm). */
    fun defaultHookM(diameterMm: Double): Double = max(10 * diameterMm / 1000.0, 0.075)

    /** Default tension lap: 50·d. */
    fun defaultLapM(diameterMm: Double): Double = 50 * diameterMm / 1000.0
}

/** A group of identical cut bars. */
data class BarGroup(val diameterMm: Double, val pieceLengthM: Double, val pieces: Int, val lapM: Double)

/** What to reinforce. Dimensions in metres, diameters in millimetres. */
sealed interface RebarElement {
    fun validate(v: Validator)
    fun bars(): List<BarGroup>

    /** [count] straight bars of [lengthM]. [lapLengthM] is used only where a bar exceeds the stock length. */
    data class StraightBars(
        val diameterMm: Double, val lengthM: Double, val count: Int, val lapLengthM: Double? = null,
    ) : RebarElement {
        override fun validate(v: Validator) {
            v.positive(Field.BAR_DIAMETER, diameterMm); v.positive(Field.BAR_LENGTH, lengthM)
            v.positiveInt(Field.COUNT, count); lapLengthM?.let { v.nonNegative(Field.LAP, it) }
        }
        override fun bars() = listOf(BarGroup(diameterMm, lengthM, count, lapLengthM ?: Rebar.defaultLapM(diameterMm)))
    }

    /**
     * Closed links (cadres / étriers) along a member of length L, spaced s.
     * Cut length = 2(b − 2c) + 2(h − 2c) + 2 hooks; count = ⌊(L − 2c)/s⌋ + 1.
     */
    data class Stirrups(
        val diameterMm: Double, val memberWidthM: Double, val memberDepthM: Double, val coverM: Double,
        val memberLengthM: Double, val spacingM: Double, val hookLengthM: Double? = null,
    ) : RebarElement {
        val hookM get() = hookLengthM ?: Rebar.defaultHookM(diameterMm)
        val cutLengthM get() = 2 * (memberWidthM - 2 * coverM) + 2 * (memberDepthM - 2 * coverM) + 2 * hookM
        val count get() = floorUnits((memberLengthM - 2 * coverM) / spacingM) + 1

        override fun validate(v: Validator) {
            v.positive(Field.BAR_DIAMETER, diameterMm); v.positive(Field.WIDTH, memberWidthM)
            v.positive(Field.DEPTH, memberDepthM); v.nonNegative(Field.COVER, coverM)
            v.positive(Field.LENGTH, memberLengthM); v.positive(Field.SPACING, spacingM)
            hookLengthM?.let { v.nonNegative(Field.HOOK, it) }
            if (v.isValid) {
                v.fits(Field.COVER, memberWidthM > 2 * coverM && memberDepthM > 2 * coverM && memberLengthM > 2 * coverM)
            }
        }
        override fun bars() = listOf(BarGroup(diameterMm, cutLengthM, count, 0.0))
    }

    /**
     * One layer of slab mesh: main bars span X at [mainSpacingM], distribution
     * bars span Y at [distSpacingM], both stopping [coverM] from the edges.
     */
    data class SlabMesh(
        val lengthXM: Double, val lengthYM: Double, val coverM: Double,
        val mainDiameterMm: Double, val mainSpacingM: Double,
        val distDiameterMm: Double, val distSpacingM: Double,
        val lapLengthM: Double? = null,
    ) : RebarElement {
        override fun validate(v: Validator) {
            v.positive(Field.LENGTH, lengthXM); v.positive(Field.WIDTH, lengthYM); v.nonNegative(Field.COVER, coverM)
            v.positive(Field.BAR_DIAMETER, mainDiameterMm); v.positive(Field.SPACING, mainSpacingM)
            v.positive(Field.DIST_DIAMETER, distDiameterMm); v.positive(Field.DIST_SPACING, distSpacingM)
            lapLengthM?.let { v.nonNegative(Field.LAP, it) }
            if (v.isValid) v.fits(Field.COVER, lengthXM > 2 * coverM && lengthYM > 2 * coverM)
        }
        override fun bars(): List<BarGroup> {
            val lx = lengthXM - 2 * coverM
            val ly = lengthYM - 2 * coverM
            return listOf(
                BarGroup(mainDiameterMm, lx, floorUnits(ly / mainSpacingM) + 1, lapLengthM ?: Rebar.defaultLapM(mainDiameterMm)),
                BarGroup(distDiameterMm, ly, floorUnits(lx / distSpacingM) + 1, lapLengthM ?: Rebar.defaultLapM(distDiameterMm)),
            )
        }
    }

    /**
     * Column or beam cage: [longCount] longitudinal bars of member length plus
     * [anchorageM] (total extra for both ends), with links as in [Stirrups].
     */
    data class Cage(
        val memberLengthM: Double, val widthM: Double, val depthM: Double, val coverM: Double,
        val longDiameterMm: Double, val longCount: Int, val anchorageM: Double,
        val linkDiameterMm: Double, val linkSpacingM: Double, val lapLengthM: Double? = null,
    ) : RebarElement {
        private val links get() = Stirrups(linkDiameterMm, widthM, depthM, coverM, memberLengthM, linkSpacingM)
        override fun validate(v: Validator) {
            v.positiveInt(Field.COUNT, longCount); v.nonNegative(Field.ANCHORAGE, anchorageM)
            v.positive(Field.DIST_DIAMETER, linkDiameterMm)
            lapLengthM?.let { v.nonNegative(Field.LAP, it) }
            v.positive(Field.BAR_DIAMETER, longDiameterMm)
            if (!v.hasError(Field.DIST_DIAMETER)) links.validate(v)
        }
        override fun bars() = listOf(
            BarGroup(longDiameterMm, memberLengthM + anchorageM, longCount, lapLengthM ?: Rebar.defaultLapM(longDiameterMm)),
        ) + links.bars()
    }
}

data class RebarInput(
    val element: RebarElement,
    /** Number of identical elements (e.g. 8 columns). */
    val quantity: Int = 1,
    val wastePercent: Double = 5.0,
    val stockLengthM: Double = Defaults.STOCK_BAR_LENGTH,
)

/** Totals for one diameter. */
data class RebarLine(
    val diameterMm: Double,
    val totalLengthM: Double,
    val stockBars: Int,
    val weightKg: Double,
)

/** Cut list entry, after splices. */
data class CutItem(val diameterMm: Double, val cutLengthM: Double, val pieces: Int, val splicesPerPiece: Int)

data class RebarResult(
    val cutList: List<CutItem>,
    val byDiameter: List<RebarLine>,
) {
    val totalLengthM get() = byDiameter.sumOf { it.totalLengthM }
    val totalWeightKg get() = byDiameter.sumOf { it.weightKg }
    val totalTons get() = totalWeightKg / 1000.0
    val totalStockBars get() = byDiameter.sumOf { it.stockBars }

    fun materials(): List<MaterialLine> = byDiameter.map {
        MaterialLine(MaterialType.REBAR, it.weightKg, spec = diameterSpec(it.diameterMm))
    }

    companion object {
        fun diameterSpec(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
    }
}

object RebarCalculator {

    fun calculate(input: RebarInput): CalcResult<RebarResult> = calculate(
        checks = {
            input.element.validate(this)
            positiveInt(Field.COUNT, input.quantity)
            percent(Field.WASTE, input.wastePercent)
            positive(Field.STOCK_LENGTH, input.stockLengthM)
        },
    ) {
        var spliced = false
        val cutList = mutableListOf<CutItem>()
        // Stock bars and length per diameter, before waste.
        val stock = linkedMapOf<Double, Pair<Int, Double>>()

        for (g in input.element.bars()) {
            val pieces = g.pieces * input.quantity
            if (pieces == 0 || g.pieceLengthM <= EPS) continue
            val s = input.stockLengthM
            val splices: Int
            val length: Double
            val bars: Int
            if (g.pieceLengthM <= s + EPS) {
                // Several pieces can be cut from one stock bar; off-cuts are not reused.
                splices = 0
                length = pieces * g.pieceLengthM
                bars = ceilUnits(pieces.toDouble() / floorUnits(s / g.pieceLengthM))
            } else {
                // Long run: join stock bars end to end, each joint adding one lap.
                // A lap as long as the bar itself is impossible, so it is then ignored.
                spliced = true
                val lap = if (s - g.lapM > EPS) g.lapM else 0.0
                splices = ceilUnits((g.pieceLengthM - s) / (s - lap))
                length = pieces * (g.pieceLengthM + splices * lap)
                bars = ceilUnits(length / s)
            }
            cutList += CutItem(g.diameterMm, g.pieceLengthM, pieces, splices)
            val prev = stock[g.diameterMm] ?: (0 to 0.0)
            stock[g.diameterMm] = (prev.first + bars) to (prev.second + length)
        }

        val lines = stock.entries.sortedBy { it.key }.map { (d, v) ->
            val (cuttingBars, netLength) = v
            val length = withWaste(netLength, input.wastePercent)
            RebarLine(
                diameterMm = d,
                totalLengthM = length,
                // Waste only adds bars when it exceeds the off-cuts already counted.
                stockBars = max(cuttingBars, ceilUnits(length / input.stockLengthM)),
                weightKg = length * Rebar.unitWeight(d),
            )
        }
        CalcResult.Success(
            RebarResult(cutList, lines),
            if (spliced) listOf(CalcWarning.BARS_SPLICED) else emptyList(),
        )
    }
}
