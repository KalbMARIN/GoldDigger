package com.practicum.golddigger.data.mapper

import com.practicum.golddigger.data.remote.NbRbPriceResponse
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

val MetalType.nbrbId: Int
    get() = when (this) {
        MetalType.GOLD -> 0
        MetalType.SILVER -> 1
        MetalType.PLATINUM -> 2
    }

internal fun LocalDate.toApiString(): String = format(DateTimeFormatter.ISO_LOCAL_DATE)

fun List<NbRbPriceResponse>.toPricePoints(metal: MetalType): List<PricePoint> =
    mapNotNull { item ->
        if (item.metalId != metal.nbrbId) return@mapNotNull null
        val date = item.date?.let(::parseDate) ?: return@mapNotNull null
        val value = item.value ?: return@mapNotNull null
        PricePoint(date, BigDecimal.valueOf(value))
    }.sortedBy { it.date }

private fun parseDate(raw: String): LocalDate? =
    try {
        LocalDate.parse(raw.take(10))
    } catch (_: DateTimeParseException) {
        null
    }
