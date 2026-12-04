package com.practicum.golddigger.presentation.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun LocalDate.toApiString(): String = format(DateTimeFormatter.ISO_LOCAL_DATE)

fun isSelectablePurchaseDate(utcMillis: Long, today: LocalDate): Boolean =
    !utcMillisToLocalDate(utcMillis).isAfter(today)
