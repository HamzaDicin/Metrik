package com.metrik.domain.currency

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Formats money amounts without relying on the device locale, so results are
 * identical in unit tests, on every Android version and in exported reports.
 */
object CurrencyFormatter {

    /**
     * @param useCode show the ISO code (`150 000 DJF`) instead of the symbol (`150 000 Fdj`).
     */
    fun format(amount: Double, currency: Currency, useCode: Boolean = false): String {
        require(!amount.isNaN() && !amount.isInfinite()) { "Amount must be a finite number" }
        return format(BigDecimal.valueOf(amount), currency, useCode)
    }

    fun format(amount: BigDecimal, currency: Currency, useCode: Boolean = false): String {
        val rounded = amount.setScale(currency.decimals, RoundingMode.HALF_UP)
        val negative = rounded.signum() < 0
        val number = formatNumber(rounded.abs(), currency.decimals, currency.numberStyle)
        val label = if (useCode) currency.code else currency.symbol
        val body = when (currency.symbolPosition) {
            SymbolPosition.SUFFIX -> "$number$NBSP$label"
            SymbolPosition.PREFIX ->
                // Letter symbols ("KSh", "CHF") need a gap; sign symbols ("$", "₹") do not.
                if (label.last().isLetter()) "$label$NBSP$number" else "$label$number"
        }
        return if (negative) "-$body" else body
    }

    /** Formats a plain number (no symbol) in the currency's convention. */
    fun formatNumber(value: BigDecimal, decimals: Int, style: NumberStyle): String {
        val plain = value.setScale(decimals, RoundingMode.HALF_UP).abs().toPlainString()
        val intPart = plain.substringBefore('.')
        val fracPart = if (decimals > 0) plain.substringAfter('.', "") else ""
        val grouped = if (style.indianGrouping) groupIndian(intPart) else groupThousands(intPart)
        val withSep = grouped.replace(',', style.groupSeparator)
        val sign = if (value.signum() < 0) "-" else ""
        return if (fracPart.isEmpty()) "$sign$withSep" else "$sign$withSep${style.decimalSeparator}$fracPart"
    }

    private fun groupThousands(digits: String): String =
        digits.reversed().chunked(3).joinToString(",").reversed()

    /** Indian system: last three digits, then groups of two (12,34,567). */
    private fun groupIndian(digits: String): String {
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val restGrouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$restGrouped,$last3"
    }

    const val NBSP = ' '
}
