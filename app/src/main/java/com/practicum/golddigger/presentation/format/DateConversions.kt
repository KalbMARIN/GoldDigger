package com.practicum.golddigger.presentation.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun LocalDate.toApiString(): String = format(DateTimeFormatter.ISO_LOCAL_DATE)

fun isSelectablePurchaseDate(utcMillis: Long, today: LocalDate): Boolean =
    !utcMillisToLocalDate(utcMillis).isAfter(today)

private const val MILLIS_PER_DAY = 86_400_000L

fun purchaseMillisToLocalDate(millis: Long): LocalDate =
    if (millis % MILLIS_PER_DAY == 0L) {
        utcMillisToLocalDate(millis)
    } else {
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
