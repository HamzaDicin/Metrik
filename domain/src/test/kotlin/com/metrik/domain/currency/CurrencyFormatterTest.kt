package com.metrik.domain.currency

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal

class CurrencyFormatterTest {

    private fun cur(code: String) = CurrencyCatalog.find(code)!!
    private fun fmt(amount: Double, code: String, useCode: Boolean = false) =
        CurrencyFormatter.format(amount, cur(code), useCode).replace(' ', ' ')

    @Test
    fun `DJF has no decimals and space grouping`() {
        assertEquals("150 000 Fdj", fmt(150_000.0, "DJF"))
        assertEquals("150 000 DJF", fmt(150_000.0, "DJF", useCode = true))
    }

    @Test
    fun `zero-decimal currencies round half up`() {
        assertEquals("1 251 Fdj", fmt(1250.5, "DJF"))
        assertEquals("1 250 FCFA", fmt(1250.49, "XOF"))
        assertEquals("3 000 000 FCFA", fmt(2_999_999.6, "XAF"))
    }

    @Test
    fun `USD uses comma grouping and two decimals`() {
        assertEquals("$1,250.50", fmt(1250.5, "USD"))
        assertEquals("$0.00", fmt(0.0, "USD"))
        assertEquals("$1,000,000.00", fmt(1_000_000.0, "USD"))
    }

    @Test
    fun `EUR is suffixed with French separators`() {
        assertEquals("1 250,50 €", fmt(1250.5, "EUR"))
    }

    @Test
    fun `letter symbols get a space when prefixed`() {
        assertEquals("KSh 12,500.00", fmt(12_500.0, "KES"))
        assertEquals("CHF 1'250.50", fmt(1250.5, "CHF"))
        assertEquals("Br 999.99", fmt(999.99, "ETB"))
    }

    @Test
    fun `three-decimal dinars`() {
        assertEquals("1 250,500 DT", fmt(1250.5, "TND"))
        assertEquals("KWD 12.346", fmt(12.3456, "KWD"))
    }

    @Test
    fun `Indian lakh grouping`() {
        assertEquals("₹12,34,567.00", fmt(1_234_567.0, "INR"))
        assertEquals("₹999.00", fmt(999.0, "INR"))
        assertEquals("₹1,000.00", fmt(1000.0, "INR"))
    }

    @Test
    fun `dot grouping for BRL and TRY`() {
        assertEquals("R$1.250,50", fmt(1250.5, "BRL"))
        assertEquals("₺1.250,50", fmt(1250.5, "TRY"))
    }

    @Test
    fun `negative amounts keep the sign in front`() {
        assertEquals("-$1,250.50", fmt(-1250.5, "USD"))
        assertEquals("-150 000 Fdj", fmt(-150_000.0, "DJF"))
    }

    @Test
    fun `non-finite amounts are rejected`() {
        assertThrows<IllegalArgumentException> { CurrencyFormatter.format(Double.NaN, cur("USD")) }
        assertThrows<IllegalArgumentException> { CurrencyFormatter.format(Double.POSITIVE_INFINITY, cur("USD")) }
    }

    @Test
    fun `BigDecimal input avoids binary rounding errors`() {
        // 2.675 as a double is 2.67499999…; BigDecimal keeps it exact.
        assertEquals("$2.68", CurrencyFormatter.format(BigDecimal("2.675"), cur("USD")))
    }

    @ParameterizedTest
    @CsvSource("0,0", "1,1", "12,12", "123,123", "1234,1 234", "12345,12 345", "1234567,1 234 567")
    fun `grouping boundaries`(input: Long, expected: String) {
        val out = CurrencyFormatter.formatNumber(BigDecimal(input), 0, NumberStyle.SPACE_COMMA)
        assertEquals(expected, out.replace(' ', ' '))
    }

    @Test
    fun `custom currency formats with its own settings`() {
        val c = Currency.custom("zwg", "ZiG", "Zimbabwe Gold", decimals = 2, symbolPosition = SymbolPosition.PREFIX)
        assertEquals("ZWG", c.code)
        assertEquals("ZiG 1,250.50", CurrencyFormatter.format(1250.5, c).replace(' ', ' '))
    }
}
