package com.practicum.golddigger.data.mapper

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private const val MILLIS_PER_DAY = 86_400_000L

internal fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun purchaseMillisToLocalDate(millis: Long): LocalDate {
    val zone = if (millis % MILLIS_PER_DAY == 0L) ZoneOffset.UTC else ZoneId.systemDefault()
    return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
