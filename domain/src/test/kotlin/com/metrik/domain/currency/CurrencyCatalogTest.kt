package com.metrik.domain.currency

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CurrencyCatalogTest {

    private val required = listOf(
        "DJF", "USD", "EUR", "GBP", "CAD", "CHF", "ETB", "KES", "SOS", "UGX", "TZS", "RWF",
        "XOF", "XAF", "MAD", "DZD", "TND", "EGP", "NGN", "ZAR", "GHS",
        "AED", "SAR", "QAR", "TRY", "INR", "CNY", "AUD", "BRL",
    )

    @Test
    fun `all required currencies are present`() {
        required.forEach { assertNotNull(CurrencyCatalog.find(it), "missing $it") }
    }

    @Test
    fun `default currency is DJF with zero decimals`() {
        val d = CurrencyCatalog.default
        assertEquals("DJF", d.code)
        assertEquals(0, d.decimals)
        assertEquals("Fdj", d.symbol)
    }

    @Test
    fun `CFA francs have zero decimals and FCFA symbol`() {
        listOf("XOF", "XAF").forEach {
            val c = CurrencyCatalog.find(it)!!
            assertEquals(0, c.decimals)
            assertEquals("FCFA", c.symbol)
        }
    }

    @Test
    fun `find is case and whitespace insensitive`() {
        assertEquals("USD", CurrencyCatalog.find(" usd ")?.code)
    }

    @Test
    fun `search matches code, English and accent-free French names`() {
        assertEquals("DJF", CurrencyCatalog.search("djf").first().code)
        assertTrue(CurrencyCatalog.search("Djibout").any { it.code == "DJF" })
        assertTrue(CurrencyCatalog.search("ethiopien").any { it.code == "ETB" })
        assertTrue(CurrencyCatalog.search("shilling").map { it.code }.containsAll(listOf("KES", "SOS", "UGX", "TZS")))
        assertEquals(CurrencyCatalog.all.size, CurrencyCatalog.search("  ").size)
    }

    @Test
    fun `resolve falls back to custom and then default`() {
        val custom = Currency.custom("ABC", "Ab", "Test")
        assertEquals("ABC", CurrencyCatalog.resolve("abc", listOf(custom)).code)
        assertEquals("DJF", CurrencyCatalog.resolve("ZZZ").code)
    }

    @Test
    fun `invalid custom currency codes are rejected`() {
        assertThrows<IllegalArgumentException> { Currency.custom("", "x", "x") }
        assertThrows<IllegalArgumentException> { Currency.custom("A", "x", "x") }
        assertThrows<IllegalArgumentException> { Currency.custom("AB-C", "x", "x") }
        assertThrows<IllegalArgumentException> { Currency.custom("ABC", "x", "x", decimals = 7) }
    }
}
