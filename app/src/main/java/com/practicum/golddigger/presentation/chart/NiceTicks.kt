package com.practicum.golddigger.presentation.chart

import java.math.BigDecimal
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

internal fun niceStep(rawStep: Double): Double {
    val exponent = floor(log10(rawStep)).toInt()
    val mantissa = rawStep / 10.0.pow(exponent)
    val nice = when {
        mantissa < 1.5 -> 1L
        mantissa < 3.0 -> 2L
        mantissa < 7.0 -> 5L
        else -> 10L
    }
    return BigDecimal.valueOf(nice).scaleByPowerOfTen(exponent).toDouble()
}

internal fun fractionDigitsFor(step: Double): Int =
    BigDecimal.valueOf(step).stripTrailingZeros().scale().coerceAtLeast(0)

internal fun tickValues(min: Double, max: Double, step: Double): List<Double> {
    val first = ceil(min / step).toLong()
    val last = floor(max / step).toLong()
    val exactStep = BigDecimal.valueOf(step)
    return (first..last).map { exactStep.multiply(BigDecimal.valueOf(it)).toDouble() }
}
