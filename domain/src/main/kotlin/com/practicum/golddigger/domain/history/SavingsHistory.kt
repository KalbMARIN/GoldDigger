package com.practicum.golddigger.domain.history

import com.practicum.golddigger.domain.model.PricePoint
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate

/** How much of one asset is held, with the prices of one unit over a period. */
data class HeldHistory(
    val amount: BigDecimal,
    val prices: List<PricePoint>,
)

/** Value of the savings on one day. */
data class SavingsPoint(
    val date: LocalDate,
    val value: BigDecimal,
)

/** How the value moved from the first day of a series to the last one. */
data class SavingsChange(
    val amount: BigDecimal,
    val percent: BigDecimal,
)

/**
 * Value over a period of what is held today: each day, every amount at that day's price. It tells
 * how the prices moved the savings, not what was bought or sold meanwhile.
 */
object SavingsHistory {

    private val mathContext = MathContext.DECIMAL64
    private val hundred = BigDecimal(100)

    /**
     * Every day any holding has a price, from the first day all of them have one. A holding
     * without a price that day counts at its last known price, as on a weekend. Empty when some
     * holding has no prices at all.
     */
    fun series(holdings: List<HeldHistory>): List<SavingsPoint> {
        if (holdings.isEmpty() || holdings.any { it.prices.isEmpty() }) return emptyList()
        val byDate = holdings.map { held -> held.prices.associateBy({ it.date }, { it.pricePerGram }).toSortedMap() }
        val start = byDate.maxOf { it.firstKey() }
        val days = byDate.flatMap { it.keys }.filter { it >= start }.toSortedSet()
        return days.map { day ->
            val value = holdings.indices.fold(BigDecimal.ZERO) { sum, index ->
                // The last price on or before this day; there is one, since the series starts
                // when every holding has a price.
                val price = byDate[index].headMap(day.plusDays(1)).let { it[it.lastKey()]!! }
                sum + holdings[index].amount * price
            }
            SavingsPoint(day, value)
        }
    }

    /** From the first day of [series] to the last; null with fewer than two days or a zero start. */
    fun change(series: List<SavingsPoint>): SavingsChange? {
        if (series.size < 2) return null
        val first = series.first().value
        if (first.signum() <= 0) return null
        val amount = series.last().value - first
        return SavingsChange(amount, amount.multiply(hundred).divide(first, mathContext))
    }
}
