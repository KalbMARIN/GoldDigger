package com.practicum.golddigger.domain.currency

import com.practicum.golddigger.domain.model.PricePoint
import java.math.BigDecimal
import java.math.MathContext

object CurrencyMath {

    private val mathContext = MathContext.DECIMAL64
    private val hundred = BigDecimal(100)

    /** Value of [balance] in BYN at [rate] BYN per unit. */
    fun worth(balance: BigDecimal, rate: BigDecimal): BigDecimal = balance * rate

    /** Arithmetic mean of the rates of [history]; null when there are none. */
    fun average(history: List<PricePoint>): BigDecimal? {
        if (history.isEmpty()) return null
        val sum = history.fold(BigDecimal.ZERO) { acc, point -> acc + point.pricePerGram }
        return sum.divide(BigDecimal(history.size), mathContext)
    }

    /**
     * How far [current] is from the arithmetic mean of [history], in percent of the mean:
     * positive above it, negative below. Null when there is nothing to compare with.
     */
    fun deviationFromAverage(current: BigDecimal, history: List<PricePoint>): BigDecimal? {
        val mean = average(history) ?: return null
        if (mean.signum() <= 0) return null
        return (current - mean).multiply(hundred).divide(mean, mathContext)
    }
}
