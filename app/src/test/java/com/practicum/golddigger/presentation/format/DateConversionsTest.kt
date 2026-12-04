package com.practicum.golddigger.presentation.format

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone

class DateConversionsTest {

    private val march1UtcMillis = 1_709_251_200_000L

    private lateinit var defaultZone: TimeZone
    private lateinit var defaultLocale: Locale

    @Before
    fun rememberDefaults() {
        defaultZone = TimeZone.getDefault()
        defaultLocale = Locale.getDefault()
    }

    @After
    fun restoreDefaults() {
        TimeZone.setDefault(defaultZone)
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun `utc midnight millis convert to local date`() {
        assertEquals(LocalDate.of(2024, 3, 1), utcMillisToLocalDate(march1UtcMillis))
    }

    @Test
    fun `local date converts to utc midnight millis`() {
        assertEquals(march1UtcMillis, LocalDate.of(2024, 3, 1).toUtcMillis())
    }

    @Test
    fun `conversion ignores device time zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

        assertEquals(LocalDate.of(2024, 3, 1), utcMillisToLocalDate(march1UtcMillis))
        assertEquals(march1UtcMillis, LocalDate.of(2024, 3, 1).toUtcMillis())
    }

    @Test
    fun `api date is iso regardless of locale`() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))

        assertEquals("2024-03-01", LocalDate.of(2024, 3, 1).toApiString())
    }

    @Test
    fun `today and past days are selectable`() {
        val today = LocalDate.of(2024, 3, 1)

        assertTrue(isSelectablePurchaseDate(march1UtcMillis, today))
        assertTrue(isSelectablePurchaseDate(LocalDate.of(2020, 1, 1).toUtcMillis(), today))
    }

    @Test
    fun `future days are not selectable`() {
        val today = LocalDate.of(2024, 3, 1)

        assertFalse(isSelectablePurchaseDate(LocalDate.of(2024, 3, 2).toUtcMillis(), today))
    }

    @Test
    fun `purchase stored at utc midnight keeps its day in any zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

        assertEquals(LocalDate.of(2024, 3, 1), purchaseMillisToLocalDate(march1UtcMillis))
    }

    @Test
    fun `legacy purchase with wall clock time uses device zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Minsk"))
        val march1At0130Minsk = march1UtcMillis - 90 * 60 * 1000L

        assertEquals(LocalDate.of(2024, 3, 1), purchaseMillisToLocalDate(march1At0130Minsk))
    }
}
