package com.practicum.golddigger.presentation.format

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone

class DateFormatsTest {

    private val date = LocalDate.of(2025, 11, 2)
    private val ru get() = DateFormats(Locale.forLanguageTag("ru-RU"))
    private val en get() = DateFormats(Locale.US)
    private lateinit var savedZone: TimeZone

    @Before
    fun setUp() {
        savedZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(savedZone)
    }

    @Test
    fun `long date puts the ru month in the genitive`() {
        assertTrue(ru.long(date).startsWith("2 ноября 2025"))
    }

    @Test
    fun `long date in en`() {
        assertEquals("November 2, 2025", en.long(date))
    }

    @Test
    fun `day and month keep the calendar day in any time zone`() {
        assertTrue(en.dayMonth(date).startsWith("2 "))
        assertTrue(en.medium(date).contains(" 2,"))
    }
}
