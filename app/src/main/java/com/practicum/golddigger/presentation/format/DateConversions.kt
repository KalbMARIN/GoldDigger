package com.practicum.golddigger.presentation.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun isSelectablePurchaseDate(utcMillis: Long, today: LocalDate): Boolean =
    !utcMillisToLocalDate(utcMillis).isAfter(today)
