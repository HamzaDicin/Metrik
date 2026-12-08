package com.metrik.domain.calculator.common

import kotlin.math.ceil
import kotlin.math.floor

/** Floating-point tolerance: 12.000000000001 bars must still be 12, not 13. */
const val EPS = 1e-9

/** Rounds up to a whole number of units (bags, sheets, bars), tolerant of float noise. */
fun ceilUnits(x: Double): Int = if (x <= EPS) 0 else ceil(x - EPS).toInt()

fun floorUnits(x: Double): Int = floor(x + EPS).toInt()

fun withWaste(quantity: Double, wastePercent: Double): Double = quantity * (1.0 + wastePercent / 100.0)
