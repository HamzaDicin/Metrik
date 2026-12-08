package com.metrik.domain.currency

/**
 * How digits are grouped and which character separates the decimals.
 *
 * Separators follow the conventions of the country that issues the currency,
 * so a DJF amount reads `150 000 Fdj` and a USD amount reads `$1,250.50`
 * whatever language the app is shown in.
 */
enum class NumberStyle(val groupSeparator: Char, val decimalSeparator: Char, val indianGrouping: Boolean = false) {
    /** 1,234,567.89 (US, UK, Gulf, East Africa…) */
    COMMA_DOT(',', '.'),

    /** 1 234 567,89 (France, Francophone Africa, Maghreb) — uses a no-break space. */
    SPACE_COMMA(' ', ','),

    /** 1.234.567,89 (Brazil, Turkey, Germany…) */
    DOT_COMMA('.', ','),

    /** 1'234'567.89 (Switzerland) */
    APOSTROPHE_DOT('\'', '.'),

    /** 12,34,567.89 (India: lakh / crore grouping) */
    INDIAN(',', '.', indianGrouping = true),
}

enum class SymbolPosition { PREFIX, SUFFIX }

/**
 * A currency the app can price in.
 *
 * @param code ISO 4217 code (or a user-chosen code for custom currencies).
 * @param symbol Short symbol shown next to amounts (e.g. `Fdj`, `$`, `FCFA`).
 * @param decimals Number of minor-unit digits (0 for DJF/XOF/XAF, 3 for TND/KWD).
 */
data class Currency(
    val code: String,
    val symbol: String,
    val nameEn: String,
    val nameFr: String,
    val decimals: Int,
    val symbolPosition: SymbolPosition,
    val numberStyle: NumberStyle,
    val isCustom: Boolean = false,
) {
    init {
        require(code.isNotBlank()) { "Currency code must not be blank" }
        require(decimals in 0..4) { "Currency decimals must be between 0 and 4" }
    }

    fun displayName(languageTag: String): String =
        if (languageTag.startsWith("fr", ignoreCase = true)) nameFr else nameEn

    companion object {
        /** Builds a user-defined currency, validating and normalising its fields. */
        fun custom(
            code: String,
            symbol: String,
            name: String,
            decimals: Int = 2,
            symbolPosition: SymbolPosition = SymbolPosition.SUFFIX,
            numberStyle: NumberStyle = NumberStyle.COMMA_DOT,
        ): Currency {
            val normalised = code.trim().uppercase()
            require(normalised.length in 2..6 && normalised.all { it.isLetterOrDigit() }) {
                "Custom currency code must be 2–6 letters or digits"
            }
            return Currency(
                code = normalised,
                symbol = symbol.trim().ifEmpty { normalised },
                nameEn = name.trim().ifEmpty { normalised },
                nameFr = name.trim().ifEmpty { normalised },
                decimals = decimals,
                symbolPosition = symbolPosition,
                numberStyle = numberStyle,
                isCustom = true,
            )
        }
    }
}
