package com.practicum.golddigger.presentation.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.util.Locale

class NumberFormatsTest {

    private val en = NumberFormats(Locale.US)
    private val ruLocale = Locale.forLanguageTag("ru-RU")
    private val ru = NumberFormats(ruLocale)
    private val ruGrouping = DecimalFormatSymbols.getInstance(ruLocale).groupingSeparator

    @Test
    fun `money has two decimals and grouping in en`() {
        assertEquals("1,234.50", en.money(BigDecimal("1234.5")))
    }

    @Test
    fun `money uses comma and ru grouping in ru`() {
        assertEquals("1${ruGrouping}234,50", ru.money(BigDecimal("1234.5")))
    }

    @Test
    fun `money rounds half up`() {
        assertEquals("300.99", en.money(BigDecimal("300.990099")))
        assertEquals("0.13", en.money(BigDecimal("0.125")))
    }

    @Test
    fun `large money has no exponent`() {
        assertEquals("10,000,000.00", en.money(BigDecimal("1E+7")))
    }

    @Test
    fun `weight shows up to three decimals without trailing zeros`() {
        assertEquals("1.5", en.weight(BigDecimal("1.50")))
        assertEquals("1,5", ru.weight(BigDecimal("1.50")))
        assertEquals("101", en.weight(BigDecimal("101")))
        assertEquals("0.001", en.weight(BigDecimal("0.0005")))
    }

    @Test
    fun `signed money marks gains with plus`() {
        assertEquals("+500.00", en.signedMoney(BigDecimal("500")))
        assertEquals("+0.00", en.signedMoney(BigDecimal.ZERO))
    }

    @Test
    fun `signed money marks losses with locale minus`() {
        val minus = DecimalFormatSymbols.getInstance(ruLocale).minusSign
        assertEquals("${minus}500,00", ru.signedMoney(BigDecimal("-500")))
    }

    @Test
    fun `signed percent has one decimal`() {
        assertEquals("+25.0%", en.signedPercent(BigDecimal("25")))
        assertEquals("+25,0%", ru.signedPercent(BigDecimal("25")))
        assertEquals("-3.3%", en.signedPercent(BigDecimal("-3.333")))
    }

    @Test
    fun `currency rate has four decimals`() {
        assertEquals("3.0385", en.rate(BigDecimal("3.0385")))
        assertEquals("3,5000", ru.rate(BigDecimal("3.5")))
        assertEquals("3.0386", en.rate(BigDecimal("3.03855")))
    }

    @Test
    fun `percent has one decimal and no sign`() {
        assertEquals("1.2%", en.percent(BigDecimal("1.2345")))
        assertEquals("1,2%", ru.percent(BigDecimal("1.2345")))
        assertEquals("0.0%", en.percent(BigDecimal("0.04")))
    }
}
