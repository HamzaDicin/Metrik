package com.metrik.domain.currency

import com.metrik.domain.currency.NumberStyle.APOSTROPHE_DOT
import com.metrik.domain.currency.NumberStyle.COMMA_DOT
import com.metrik.domain.currency.NumberStyle.DOT_COMMA
import com.metrik.domain.currency.NumberStyle.INDIAN
import com.metrik.domain.currency.NumberStyle.SPACE_COMMA
import com.metrik.domain.currency.SymbolPosition.PREFIX
import com.metrik.domain.currency.SymbolPosition.SUFFIX
import java.text.Normalizer

/**
 * Built-in currencies. Decimal places follow ISO 4217 minor units.
 * Users can add more through [Currency.custom].
 */
object CurrencyCatalog {

    const val DEFAULT_CODE = "DJF"

    private fun c(
        code: String, symbol: String, en: String, fr: String, decimals: Int,
        position: SymbolPosition, style: NumberStyle,
    ) = Currency(code, symbol, en, fr, decimals, position, style)

    val all: List<Currency> = listOf(
        // Horn & East Africa
        c("DJF", "Fdj", "Djiboutian Franc", "Franc djiboutien", 0, SUFFIX, SPACE_COMMA),
        c("ETB", "Br", "Ethiopian Birr", "Birr éthiopien", 2, PREFIX, COMMA_DOT),
        c("ERN", "Nfk", "Eritrean Nakfa", "Nakfa érythréen", 2, PREFIX, COMMA_DOT),
        c("SOS", "Sh.So.", "Somali Shilling", "Shilling somalien", 2, PREFIX, COMMA_DOT),
        c("KES", "KSh", "Kenyan Shilling", "Shilling kényan", 2, PREFIX, COMMA_DOT),
        c("UGX", "USh", "Ugandan Shilling", "Shilling ougandais", 0, PREFIX, COMMA_DOT),
        c("TZS", "TSh", "Tanzanian Shilling", "Shilling tanzanien", 2, PREFIX, COMMA_DOT),
        c("RWF", "FRw", "Rwandan Franc", "Franc rwandais", 0, PREFIX, COMMA_DOT),
        c("BIF", "FBu", "Burundian Franc", "Franc burundais", 0, SUFFIX, SPACE_COMMA),
        c("SDG", "SDG", "Sudanese Pound", "Livre soudanaise", 2, PREFIX, COMMA_DOT),
        c("SSP", "SSP", "South Sudanese Pound", "Livre sud-soudanaise", 2, PREFIX, COMMA_DOT),
        c("KMF", "CF", "Comorian Franc", "Franc comorien", 0, SUFFIX, SPACE_COMMA),
        c("MGA", "Ar", "Malagasy Ariary", "Ariary malgache", 2, SUFFIX, SPACE_COMMA),
        c("MUR", "Rs", "Mauritian Rupee", "Roupie mauricienne", 2, PREFIX, COMMA_DOT),
        c("SCR", "SR", "Seychellois Rupee", "Roupie seychelloise", 2, PREFIX, COMMA_DOT),
        // West & Central Africa
        c("XOF", "FCFA", "West African CFA Franc", "Franc CFA (BCEAO)", 0, SUFFIX, SPACE_COMMA),
        c("XAF", "FCFA", "Central African CFA Franc", "Franc CFA (BEAC)", 0, SUFFIX, SPACE_COMMA),
        c("NGN", "₦", "Nigerian Naira", "Naira nigérian", 2, PREFIX, COMMA_DOT),
        c("GHS", "GH₵", "Ghanaian Cedi", "Cedi ghanéen", 2, PREFIX, COMMA_DOT),
        c("GNF", "FG", "Guinean Franc", "Franc guinéen", 0, SUFFIX, SPACE_COMMA),
        c("CDF", "FC", "Congolese Franc", "Franc congolais", 2, SUFFIX, SPACE_COMMA),
        c("SLE", "Le", "Sierra Leonean Leone", "Leone sierra-léonais", 2, PREFIX, COMMA_DOT),
        c("LRD", "L$", "Liberian Dollar", "Dollar libérien", 2, PREFIX, COMMA_DOT),
        c("GMD", "D", "Gambian Dalasi", "Dalasi gambien", 2, PREFIX, COMMA_DOT),
        c("CVE", "Esc", "Cape Verdean Escudo", "Escudo cap-verdien", 2, SUFFIX, SPACE_COMMA),
        c("MRU", "UM", "Mauritanian Ouguiya", "Ouguiya mauritanien", 2, SUFFIX, SPACE_COMMA),
        // North Africa
        c("MAD", "DH", "Moroccan Dirham", "Dirham marocain", 2, SUFFIX, SPACE_COMMA),
        c("DZD", "DA", "Algerian Dinar", "Dinar algérien", 2, SUFFIX, SPACE_COMMA),
        c("TND", "DT", "Tunisian Dinar", "Dinar tunisien", 3, SUFFIX, SPACE_COMMA),
        c("LYD", "LD", "Libyan Dinar", "Dinar libyen", 3, PREFIX, COMMA_DOT),
        c("EGP", "E£", "Egyptian Pound", "Livre égyptienne", 2, PREFIX, COMMA_DOT),
        // Southern Africa
        c("ZAR", "R", "South African Rand", "Rand sud-africain", 2, PREFIX, SPACE_COMMA),
        c("AOA", "Kz", "Angolan Kwanza", "Kwanza angolais", 2, SUFFIX, SPACE_COMMA),
        c("MZN", "MT", "Mozambican Metical", "Metical mozambicain", 2, SUFFIX, SPACE_COMMA),
        c("ZMW", "K", "Zambian Kwacha", "Kwacha zambien", 2, PREFIX, COMMA_DOT),
        c("BWP", "P", "Botswana Pula", "Pula botswanais", 2, PREFIX, COMMA_DOT),
        c("NAD", "N$", "Namibian Dollar", "Dollar namibien", 2, PREFIX, COMMA_DOT),
        c("MWK", "MK", "Malawian Kwacha", "Kwacha malawite", 2, PREFIX, COMMA_DOT),
        // Middle East
        c("AED", "AED", "UAE Dirham", "Dirham des Émirats", 2, PREFIX, COMMA_DOT),
        c("SAR", "SAR", "Saudi Riyal", "Riyal saoudien", 2, PREFIX, COMMA_DOT),
        c("QAR", "QAR", "Qatari Riyal", "Riyal qatari", 2, PREFIX, COMMA_DOT),
        c("KWD", "KWD", "Kuwaiti Dinar", "Dinar koweïtien", 3, PREFIX, COMMA_DOT),
        c("BHD", "BHD", "Bahraini Dinar", "Dinar bahreïni", 3, PREFIX, COMMA_DOT),
        c("OMR", "OMR", "Omani Rial", "Rial omanais", 3, PREFIX, COMMA_DOT),
        c("JOD", "JOD", "Jordanian Dinar", "Dinar jordanien", 3, PREFIX, COMMA_DOT),
        c("YER", "YER", "Yemeni Rial", "Rial yéménite", 2, PREFIX, COMMA_DOT),
        c("TRY", "₺", "Turkish Lira", "Livre turque", 2, PREFIX, DOT_COMMA),
        // Europe
        c("EUR", "€", "Euro", "Euro", 2, SUFFIX, SPACE_COMMA),
        c("GBP", "£", "British Pound", "Livre sterling", 2, PREFIX, COMMA_DOT),
        c("CHF", "CHF", "Swiss Franc", "Franc suisse", 2, PREFIX, APOSTROPHE_DOT),
        // Americas
        c("USD", "$", "US Dollar", "Dollar américain", 2, PREFIX, COMMA_DOT),
        c("CAD", "CA$", "Canadian Dollar", "Dollar canadien", 2, PREFIX, COMMA_DOT),
        c("BRL", "R$", "Brazilian Real", "Réal brésilien", 2, PREFIX, DOT_COMMA),
        c("MXN", "MX$", "Mexican Peso", "Peso mexicain", 2, PREFIX, COMMA_DOT),
        c("HTG", "G", "Haitian Gourde", "Gourde haïtienne", 2, SUFFIX, SPACE_COMMA),
        // Asia-Pacific
        c("INR", "₹", "Indian Rupee", "Roupie indienne", 2, PREFIX, INDIAN),
        c("PKR", "Rs", "Pakistani Rupee", "Roupie pakistanaise", 2, PREFIX, COMMA_DOT),
        c("CNY", "¥", "Chinese Yuan", "Yuan chinois", 2, PREFIX, COMMA_DOT),
        c("JPY", "JP¥", "Japanese Yen", "Yen japonais", 0, PREFIX, COMMA_DOT),
        c("AUD", "A$", "Australian Dollar", "Dollar australien", 2, PREFIX, COMMA_DOT),
        c("NZD", "NZ$", "New Zealand Dollar", "Dollar néo-zélandais", 2, PREFIX, COMMA_DOT),
        c("MYR", "RM", "Malaysian Ringgit", "Ringgit malaisien", 2, PREFIX, COMMA_DOT),
        c("IDR", "Rp", "Indonesian Rupiah", "Roupie indonésienne", 2, PREFIX, DOT_COMMA),
        c("PHP", "₱", "Philippine Peso", "Peso philippin", 2, PREFIX, COMMA_DOT),
    )

    private val byCode: Map<String, Currency> = all.associateBy { it.code }

    init {
        check(byCode.size == all.size) { "Duplicate currency code in catalog" }
    }

    val default: Currency get() = byCode.getValue(DEFAULT_CODE)

    fun find(code: String): Currency? = byCode[code.trim().uppercase()]

    /**
     * Looks a code up in the built-in list first, then in [custom].
     * Falls back to [default] so a deleted custom currency never crashes a report.
     */
    fun resolve(code: String, custom: List<Currency> = emptyList()): Currency =
        find(code) ?: custom.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: default

    /**
     * Accent- and case-insensitive search on code, symbol and both names.
     * Exact code matches come first, then code prefixes, then name matches.
     */
    fun search(query: String, extra: List<Currency> = emptyList()): List<Currency> {
        val pool = all + extra.filter { e -> byCode[e.code] == null }
        val q = fold(query)
        if (q.isEmpty()) return pool
        return pool
            .mapNotNull { cur ->
                val code = fold(cur.code)
                val rank = when {
                    code == q -> 0
                    code.startsWith(q) -> 1
                    fold(cur.nameEn).contains(q) || fold(cur.nameFr).contains(q) -> 2
                    fold(cur.symbol) == q -> 3
                    else -> null
                }
                rank?.let { it to cur }
            }
            .sortedWith(compareBy({ it.first }, { it.second.code }))
            .map { it.second }
    }

    private fun fold(s: String): String =
        Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
}
