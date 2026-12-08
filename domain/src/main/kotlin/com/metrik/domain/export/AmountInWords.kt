package com.metrik.domain.export

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Spells an amount out, as printed at the foot of an estimate
 * ("Arrêté le présent devis à la somme de …").
 * French follows the traditional spelling (vingt et un, quatre-vingts, deux cent mille).
 */
object AmountInWords {

    private const val MAX = 999_999_999_999_999L

    /** "one hundred twenty thousand" / "cent vingt mille", plus "and 50/100" for cents. Null when out of range. */
    fun of(amount: BigDecimal, decimals: Int, language: String): String? {
        if (amount.signum() < 0) return null
        val rounded = amount.setScale(decimals, RoundingMode.HALF_UP)
        val whole = rounded.toBigInteger()
        if (whole > BigDecimal.valueOf(MAX).toBigInteger()) return null
        val fr = language.startsWith("fr", ignoreCase = true)
        val words = if (fr) french(whole.toLong()) else english(whole.toLong())
        val fraction = rounded.subtract(BigDecimal(whole)).movePointRight(decimals).toInt()
        return if (decimals == 0 || fraction == 0) words
        else "$words ${if (fr) "et" else "and"} ${fraction.toString().padStart(decimals, '0')}/1${"0".repeat(decimals)}"
    }

    // ---------------------------------------------------------------- English

    private val EN_SMALL = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    )
    private val EN_TENS = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val EN_SCALES = listOf("", "thousand", "million", "billion", "trillion")

    fun english(n: Long): String {
        require(n in 0..MAX)
        if (n == 0L) return EN_SMALL[0]
        val parts = mutableListOf<String>()
        groups(n).forEachIndexed { i, g ->
            if (g > 0) parts.add(0, listOf(enBelow1000(g), EN_SCALES[i]).filter { it.isNotEmpty() }.joinToString(" "))
        }
        return parts.joinToString(" ")
    }

    private fun enBelow1000(n: Int): String {
        val h = n / 100
        val rest = n % 100
        val restWords = when {
            rest == 0 -> ""
            rest < 20 -> EN_SMALL[rest]
            rest % 10 == 0 -> EN_TENS[rest / 10]
            else -> "${EN_TENS[rest / 10]}-${EN_SMALL[rest % 10]}"
        }
        return listOf(if (h > 0) "${EN_SMALL[h]} hundred" else "", restWords).filter { it.isNotEmpty() }.joinToString(" ")
    }

    // ----------------------------------------------------------------- French

    private val FR_SMALL = listOf(
        "zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix",
        "onze", "douze", "treize", "quatorze", "quinze", "seize", "dix-sept", "dix-huit", "dix-neuf",
    )
    private val FR_TENS = listOf("", "", "vingt", "trente", "quarante", "cinquante", "soixante")

    fun french(n: Long): String {
        require(n in 0..MAX)
        if (n == 0L) return FR_SMALL[0]
        val g = groups(n)
        val parts = mutableListOf<String>()
        for (i in g.indices.reversed()) {
            val v = g[i]
            if (v == 0) continue
            parts += when (i) {
                0 -> frBelow1000(v, final = true)
                // "mille" is invariable and never preceded by "un"; vingt/cent lose their s before it.
                1 -> if (v == 1) "mille" else "${frBelow1000(v, final = false)} mille"
                // million, milliard and billion are nouns: they take an s, and vingt/cent keep theirs.
                else -> {
                    val noun = listOf("", "", "million", "milliard", "billion")[i]
                    "${frBelow1000(v, final = true)} $noun${if (v > 1) "s" else ""}"
                }
            }
        }
        return parts.joinToString(" ")
    }

    /** [final] = nothing but a noun follows, so "quatre-vingts" and "deux cents" keep their s. */
    private fun frBelow1000(n: Int, final: Boolean): String {
        val h = n / 100
        val rest = n % 100
        val hundreds = when (h) {
            0 -> ""
            1 -> "cent"
            else -> "${FR_SMALL[h]} cent" + if (rest == 0 && final) "s" else ""
        }
        val restWords = if (rest == 0) "" else frBelow100(rest, final)
        return listOf(hundreds, restWords).filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun frBelow100(n: Int, final: Boolean): String = when {
        n < 20 -> FR_SMALL[n]
        n < 70 -> {
            val t = FR_TENS[n / 10]
            when (n % 10) {
                0 -> t
                1 -> "$t et un"
                else -> "$t-${FR_SMALL[n % 10]}"
            }
        }
        n < 80 -> if (n == 71) "soixante et onze" else "soixante-${FR_SMALL[n - 60]}"
        n == 80 -> if (final) "quatre-vingts" else "quatre-vingt"
        else -> "quatre-vingt-${FR_SMALL[n - 80]}"
    }

    /** Groups of three digits, least significant first. */
    private fun groups(n: Long): List<Int> {
        val out = mutableListOf<Int>()
        var x = n
        while (x > 0) { out += (x % 1000).toInt(); x /= 1000 }
        return out
    }
}
