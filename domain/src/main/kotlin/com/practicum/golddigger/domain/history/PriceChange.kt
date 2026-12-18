package com.practicum.golddigger.domain.history

import com.practicum.golddigger.domain.model.PricePoint
import java.math.BigDecimal
import java.math.MathContext

object PriceChange {

    private val mathContext = MathContext.DECIMAL64
    private val hundred = BigDecimal(100)

    /**
     * How much the price moved over [points], from the first one to the last, in percent of the
     * first: positive when it rose. Null with fewer than two points or a first price that is not
     * positive.
     */
    fun percent(points: List<PricePoint>): BigDecimal? {
        if (points.size < 2) return null
        val first = points.first().pricePerGram
        if (first.signum() <= 0) return null
        return (points.last().pricePerGram - first).multiply(hundred).divide(first, mathContext)
    }
}
