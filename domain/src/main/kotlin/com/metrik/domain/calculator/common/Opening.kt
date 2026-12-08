package com.metrik.domain.calculator.common

/** A door or window to deduct from a wall surface. */
data class Opening(val widthM: Double, val heightM: Double, val count: Int = 1) {
    val area: Double get() = widthM * heightM * count
}

data class NetArea(val gross: Double, val openings: Double, val net: Double, val openingsExceedArea: Boolean)

internal fun Validator.validateOpenings(openings: List<Opening>) {
    openings.forEachIndexed { i, o ->
        positive("${Field.OPENING_WIDTH}[$i]", o.widthM)
        positive("${Field.OPENING_HEIGHT}[$i]", o.heightM)
        positiveInt("${Field.OPENING_COUNT}[$i]", o.count)
    }
}

/** Gross minus openings, never below zero. */
fun netArea(gross: Double, openings: List<Opening>): NetArea {
    val deduct = openings.sumOf { it.area }
    val exceeds = deduct >= gross - EPS && deduct > 0.0
    return NetArea(gross, deduct, (gross - deduct).coerceAtLeast(0.0), exceeds)
}
