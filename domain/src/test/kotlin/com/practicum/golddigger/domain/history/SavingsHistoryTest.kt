package com.practicum.golddigger.domain.history

import com.practicum.golddigger.domain.model.PricePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class SavingsHistoryTest {

    private val start = LocalDate.of(2026, 12, 1)

    @Test
    fun `value of every day is the sum of each holding at that day's price`() {
        val series = SavingsHistory.series(
            listOf(
                HeldHistory(BigDecimal("2"), prices(0 to "100", 1 to "110", 2 to "120")),
                HeldHistory(BigDecimal("10"), prices(0 to "3", 1 to "3.5", 2 to "3")),
            ),
        )

        assertEquals(listOf(start, start.plusDays(1), start.plusDays(2)), series.map { it.date })
        assertValues(listOf("230", "255", "270"), series.map { it.value })
    }

    @Test
    fun `a day without a price keeps the last known one`() {
        val series = SavingsHistory.series(
            listOf(
                HeldHistory(BigDecimal("1"), prices(0 to "100", 1 to "110", 2 to "120")),
                // No price on the second day, as on a weekend.
                HeldHistory(BigDecimal("1"), prices(0 to "5", 2 to "7")),
            ),
        )

        assertValues(listOf("105", "115", "127"), series.map { it.value })
    }

    @Test
    fun `series starts on the first day every holding has a price`() {
        val series = SavingsHistory.series(
            listOf(
                HeldHistory(BigDecimal("1"), prices(0 to "100", 1 to "110", 2 to "120")),
                HeldHistory(BigDecimal("1"), prices(1 to "5", 2 to "6")),
            ),
        )

        assertEquals(start.plusDays(1), series.first().date)
        assertValues(listOf("115", "126"), series.map { it.value })
    }

    @Test
    fun `a holding without prices leaves nothing to tell`() {
        assertTrue(SavingsHistory.series(listOf(HeldHistory(BigDecimal("1"), emptyList()))).isEmpty())
        assertTrue(SavingsHistory.series(emptyList()).isEmpty())
    }

    @Test
    fun `change runs from the first day of the series to the last`() {
        val change = SavingsHistory.change(
            SavingsHistory.series(listOf(HeldHistory(BigDecimal("2"), prices(0 to "100", 1 to "90", 2 to "110")))),
        )!!

        assertEquals(0, BigDecimal("20").compareTo(change.amount))
        assertEquals(0, BigDecimal("10").compareTo(change.percent))
    }

    @Test
    fun `fewer than two days or a zero start have no change`() {
        assertNull(SavingsHistory.change(SavingsHistory.series(listOf(HeldHistory(BigDecimal("2"), prices(0 to "100"))))))
        assertNull(SavingsHistory.change(SavingsHistory.series(listOf(HeldHistory(BigDecimal("0"), prices(0 to "1", 1 to "2"))))))
    }

    private fun prices(vararg days: Pair<Int, String>) =
        days.map { (day, price) -> PricePoint(start.plusDays(day.toLong()), BigDecimal(price)) }

    private fun assertValues(expected: List<String>, actual: List<BigDecimal>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) -> assertEquals("$a", 0, BigDecimal(e).compareTo(a)) }
    }
}
