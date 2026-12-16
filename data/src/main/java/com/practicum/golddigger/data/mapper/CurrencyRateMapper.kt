package com.practicum.golddigger.data.mapper

import com.practicum.golddigger.data.remote.NbRbCurrencyRateResponse
import com.practicum.golddigger.data.remote.NbRbRateDynamicsResponse
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.PricePoint
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** A current rate together with the NBRB id and scale needed to ask for its history. */
internal data class NbRbCurrencyQuote(
    val id: Int,
    val scale: Int,
    val rate: CurrencyRate,
)

/** Null when the answer is about another currency or lacks what a rate needs. */
internal fun NbRbCurrencyRateResponse.toQuote(expected: CurrencyCode): NbRbCurrencyQuote? {
    if (abbreviation != expected.name) return null
    val id = id ?: return null
    val scale = scale?.takeIf { it > 0 } ?: return null
    val date = date?.let(::parseApiDate) ?: return null
    val perUnit = officialRate?.perUnit(scale) ?: return null
    return NbRbCurrencyQuote(id, scale, CurrencyRate(date, perUnit))
}

internal fun List<NbRbRateDynamicsResponse>.toPricePoints(id: Int, scale: Int): List<PricePoint> =
    mapNotNull { row ->
        if (row.id != id) return@mapNotNull null
        val date = row.date?.let(::parseApiDate) ?: return@mapNotNull null
        val perUnit = row.officialRate?.perUnit(scale) ?: return@mapNotNull null
        PricePoint(date, perUnit)
    }.sortedBy { it.date }

private fun Double.perUnit(scale: Int): BigDecimal? {
    if (isNaN() || isInfinite() || this <= 0.0) return null
    val official = BigDecimal.valueOf(this)
    return if (scale == 1) official else official.divide(BigDecimal(scale), MathContext.DECIMAL64)
}

private fun parseApiDate(raw: String): LocalDate? =
    try {
        LocalDate.parse(raw.take(10))
    } catch (_: DateTimeParseException) {
        null
    }
