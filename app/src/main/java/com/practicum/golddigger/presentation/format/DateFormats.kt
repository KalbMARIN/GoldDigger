package com.practicum.golddigger.presentation.format

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class DateFormats(locale: Locale) {

    private val longFormat = DateFormat.getDateInstance(DateFormat.LONG, locale).inUtc()
    private val mediumFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).inUtc()
    private val dayMonthFormat = SimpleDateFormat("d MMM", locale).inUtc()
    private val monthFormat = SimpleDateFormat("LLL", locale).inUtc()
    private val yearFormat = SimpleDateFormat("yyyy", locale).inUtc()

    fun long(date: LocalDate): String = longFormat.format(date.toDate())

    fun medium(date: LocalDate): String = mediumFormat.format(date.toDate())

    fun dayMonth(date: LocalDate): String = dayMonthFormat.format(date.toDate())

    fun month(date: LocalDate): String = monthFormat.format(date.toDate())

    fun year(date: LocalDate): String = yearFormat.format(date.toDate())

    private fun LocalDate.toDate() = Date(toUtcMillis())

    private fun DateFormat.inUtc() = apply { timeZone = TimeZone.getTimeZone("UTC") }
}
