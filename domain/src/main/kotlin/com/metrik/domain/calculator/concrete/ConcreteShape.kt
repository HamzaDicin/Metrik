package com.metrik.domain.calculator.concrete

import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.common.Validator
import kotlin.math.PI
import kotlin.math.sqrt

/**
 * Concrete elements. All dimensions in metres. [volume] is for one element;
 * [formworkArea] is the contact surface (coffrage) that must be shuttered.
 */
sealed interface ConcreteShape {
    val volume: Double
    val formworkArea: Double
    fun validate(v: Validator)

    /** Isolated pad footing: L × W × H. Formwork on the four sides. */
    data class RectangularFooting(val lengthM: Double, val widthM: Double, val heightM: Double) : ConcreteShape {
        override val volume get() = lengthM * widthM * heightM
        override val formworkArea get() = 2 * (lengthM + widthM) * heightM
        override fun validate(v: Validator) {
            v.positive(Field.LENGTH, lengthM); v.positive(Field.WIDTH, widthM); v.positive(Field.HEIGHT, heightM)
        }
    }

    /**
     * Sloped footing: a vertical base block L × W × h1, topped by a frustum that
     * rises h2 to a top of a × b. The frustum uses the prismoidal formula
     * V = h/6 · (A1 + A2 + 4·Am), exact for any rectangular frustum (the
     * √(A1·A2) form is only exact when the two rectangles are similar).
     * Formwork covers the vertical base sides only; gentle slopes are hand-finished.
     */
    data class TrapezoidalFooting(
        val lengthM: Double, val widthM: Double, val baseHeightM: Double,
        val topLengthM: Double, val topWidthM: Double, val slopeHeightM: Double,
    ) : ConcreteShape {
        override val volume: Double
            get() {
                val a1 = lengthM * widthM
                val a2 = topLengthM * topWidthM
                val am = (lengthM + topLengthM) / 2 * ((widthM + topWidthM) / 2)
                return a1 * baseHeightM + slopeHeightM / 6 * (a1 + a2 + 4 * am)
            }
        override val formworkArea get() = 2 * (lengthM + widthM) * baseHeightM
        override fun validate(v: Validator) {
            v.positive(Field.LENGTH, lengthM); v.positive(Field.WIDTH, widthM)
            v.nonNegative(Field.BASE_HEIGHT, baseHeightM); v.nonNegative(Field.SLOPE_HEIGHT, slopeHeightM)
            v.positive(Field.TOP_LENGTH, topLengthM); v.positive(Field.TOP_WIDTH, topWidthM)
            if (v.isValid) {
                v.fits(Field.TOP_LENGTH, topLengthM <= lengthM)
                v.fits(Field.TOP_WIDTH, topWidthM <= widthM)
                v.fits(Field.SLOPE_HEIGHT, baseHeightM + slopeHeightM > 0)
            }
        }
    }

    /** Column b × d × H. Formwork on four faces. */
    data class RectangularColumn(val widthM: Double, val depthM: Double, val heightM: Double) : ConcreteShape {
        override val volume get() = widthM * depthM * heightM
        override val formworkArea get() = 2 * (widthM + depthM) * heightM
        override fun validate(v: Validator) {
            v.positive(Field.WIDTH, widthM); v.positive(Field.DEPTH, depthM); v.positive(Field.HEIGHT, heightM)
        }
    }

    /** Circular column Ø D × H. Formwork = π·D·H. */
    data class CircularColumn(val diameterM: Double, val heightM: Double) : ConcreteShape {
        override val volume get() = PI * diameterM * diameterM / 4 * heightM
        override val formworkArea get() = PI * diameterM * heightM
        override fun validate(v: Validator) {
            v.positive(Field.DIAMETER, diameterM); v.positive(Field.HEIGHT, heightM)
        }
    }

    /** Beam b (width) × d (depth) × L. Formwork = soffit + two sides = (b + 2d)·L. */
    data class Beam(val widthM: Double, val depthM: Double, val lengthM: Double) : ConcreteShape {
        override val volume get() = widthM * depthM * lengthM
        override val formworkArea get() = (widthM + 2 * depthM) * lengthM
        override fun validate(v: Validator) {
            v.positive(Field.WIDTH, widthM); v.positive(Field.DEPTH, depthM); v.positive(Field.LENGTH, lengthM)
        }
    }

    /** Slab L × W × T. Formwork = soffit + edges. */
    data class Slab(val lengthM: Double, val widthM: Double, val thicknessM: Double) : ConcreteShape {
        override val volume get() = lengthM * widthM * thicknessM
        override val formworkArea get() = lengthM * widthM + 2 * (lengthM + widthM) * thicknessM
        override fun validate(v: Validator) {
            v.positive(Field.LENGTH, lengthM); v.positive(Field.WIDTH, widthM); v.positive(Field.THICKNESS, thicknessM)
        }
    }

    /**
     * Retaining wall (stem) with a vertical back face and a battered front face,
     * tapering from [baseThicknessM] at the bottom to [topThicknessM] at the top.
     * Formwork = back face + sloped front face + two end faces.
     */
    data class RetainingWall(
        val lengthM: Double, val heightM: Double, val baseThicknessM: Double, val topThicknessM: Double,
    ) : ConcreteShape {
        private val section get() = (baseThicknessM + topThicknessM) / 2 * heightM
        override val volume get() = section * lengthM
        override val formworkArea: Double
            get() {
                val batter = baseThicknessM - topThicknessM
                val front = sqrt(heightM * heightM + batter * batter)
                return lengthM * (heightM + front) + 2 * section
            }
        override fun validate(v: Validator) {
            v.positive(Field.LENGTH, lengthM); v.positive(Field.HEIGHT, heightM)
            v.positive(Field.BASE_THICKNESS, baseThicknessM); v.positive(Field.TOP_THICKNESS, topThicknessM)
            if (v.isValid) v.fits(Field.TOP_THICKNESS, topThicknessM <= baseThicknessM)
        }
    }

    /**
     * Straight-flight stair: n steps of riser R and tread (going) T on an inclined
     * waist slab of thickness t, width w.
     * Steps = n · (R·T/2) · w; waist = n·√(R²+T²) · t · w.
     * Formwork = soffit + riser boards + both side stringers.
     */
    data class Staircase(
        val widthM: Double, val steps: Int, val riserM: Double, val treadM: Double, val waistM: Double,
    ) : ConcreteShape {
        val slopeLength get() = steps * sqrt(riserM * riserM + treadM * treadM)
        private val stepsSideArea get() = steps * riserM * treadM / 2
        private val waistSideArea get() = slopeLength * waistM
        override val volume get() = (stepsSideArea + waistSideArea) * widthM
        override val formworkArea get() = slopeLength * widthM + steps * riserM * widthM + 2 * (stepsSideArea + waistSideArea)
        override fun validate(v: Validator) {
            v.positive(Field.WIDTH, widthM); v.positiveInt(Field.STEPS, steps)
            v.positive(Field.RISER, riserM); v.positive(Field.TREAD, treadM); v.positive(Field.WAIST, waistM)
        }
    }
}
