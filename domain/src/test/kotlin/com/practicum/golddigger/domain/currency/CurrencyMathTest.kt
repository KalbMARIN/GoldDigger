package com.practicum.golddigger.domain.currency

import com.practicum.golddigger.domain.model.PricePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class CurrencyMathTest {

    private fun history(vararg rates: String) = rates.mapIndexed { i, rate ->
        PricePoint(LocalDate.of(2026, 12, 1).plusDays(i.toLong()), BigDecimal(rate))
    }

    private fun assertSameValue(expected: String, actual: BigDecimal?) {
        assertEquals("$actual", 0, BigDecimal(expected).compareTo(actual))
    }

    @Test
    fun `worth is balance times rate without rounding`() {
        assertEquals(BigDecimal("1519.2500"), CurrencyMath.worth(BigDecimal("500"), BigDecimal("3.0385")))
    }

    @Test
    fun `worth keeps every digit of a fractional balance`() {
        assertEquals(BigDecimal("0.37504176"), CurrencyMath.worth(BigDecimal("0.123"), BigDecimal("3.04912")))
    }

    @Test
    fun `rate above the period average is a positive percent`() {
        assertSameValue("10", CurrencyMath.deviationFromAverage(BigDecimal("3.41"), history("3.0", "3.2")))
    }

    @Test
    fun `rate below the period average is a negative percent`() {
        assertSameValue("-10", CurrencyMath.deviationFromAverage(BigDecimal("2.79"), history("3.0", "3.2")))
    }

    @Test
    fun `rate equal to the average is zero`() {
        assertSameValue("0", CurrencyMath.deviationFromAverage(BigDecimal("3.1"), history("3.0", "3.2")))
    }

    @Test
    fun `the average is arithmetic over all points`() {
        val deviation = CurrencyMath.deviationFromAverage(BigDecimal("3.0385"), history("3.0", "3.0", "3.0"))

        assertSameValue("1.283333333333333", deviation)
    }

    @Test
    fun `no history means no deviation`() {
        assertNull(CurrencyMath.deviationFromAverage(BigDecimal("3.0385"), emptyList()))
    }

    @Test
    fun `a zero average means no deviation`() {
        assertNull(CurrencyMath.deviationFromAverage(BigDecimal("3.0385"), history("0")))
    }

    @Test
    fun `average is the arithmetic mean of the period`() {
        assertSameValue("3.1", CurrencyMath.average(history("3.0", "3.2", "3.1")))
    }

    @Test
    fun `average of no history is unknown`() {
        assertNull(CurrencyMath.average(emptyList()))
    }
}
