package com.practicum.golddigger.domain.history

import com.practicum.golddigger.domain.model.PricePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PriceChangeTest {

    @Test
    fun `change runs from the first point of the period to the last one`() {
        val change = PriceChange.percent(points("4.00", "4.50", "4.12"))

        assertEquals(0, BigDecimal("3").compareTo(change))
    }

    @Test
    fun `a fall is negative`() {
        val change = PriceChange.percent(points("380", "361"))

        assertEquals(0, BigDecimal("-5").compareTo(change))
    }

    @Test
    fun `no change is zero`() {
        assertEquals(0, BigDecimal.ZERO.compareTo(PriceChange.percent(points("3.0421", "3.1", "3.0421"))))
    }

    @Test
    fun `fewer than two points tell nothing`() {
        assertNull(PriceChange.percent(emptyList()))
        assertNull(PriceChange.percent(points("3.0")))
    }

    @Test
    fun `a period that starts at zero has no percent`() {
        assertNull(PriceChange.percent(points("0", "3.0")))
    }

    private fun points(vararg prices: String) = prices.mapIndexed { day, price ->
        PricePoint(LocalDate.of(2026, 1, 1).plusDays(day.toLong()), BigDecimal(price))
    }
}
