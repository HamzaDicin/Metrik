package com.metrik.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import java.text.NumberFormat
import java.util.Locale

/** Locale of the current app language (follows the in-app language switch). */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

fun formatNumber(value: Double, locale: Locale, maxDecimals: Int = 2, minDecimals: Int = 0): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    val nf = NumberFormat.getNumberInstance(locale)
    nf.maximumFractionDigits = maxDecimals
    nf.minimumFractionDigits = minDecimals
    // Avoid "-0".
    val v = if (kotlin.math.abs(value) < 0.5 * Math.pow(10.0, -maxDecimals.toDouble())) 0.0 else value
    return nf.format(v)
}

/** Parses user input; accepts "2,5", "2.5" and grouping spaces. Returns NaN when not a number. */
fun parseDecimal(text: String): Double {
    val cleaned = text.trim().replace(" ", "").replace(" ", "").replace(" ", "").replace(',', '.')
    if (cleaned.isEmpty() || cleaned.count { it == '.' } > 1) return Double.NaN
    return cleaned.toDoubleOrNull() ?: Double.NaN
}

/** Plain machine text for a number, used when converting units in fields. */
fun plainNumber(value: Double, maxDecimals: Int = 4): String {
    if (value.isNaN() || value.isInfinite()) return ""
    val s = java.math.BigDecimal(value).setScale(maxDecimals, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    return if (s == "-0") "0" else s
}
