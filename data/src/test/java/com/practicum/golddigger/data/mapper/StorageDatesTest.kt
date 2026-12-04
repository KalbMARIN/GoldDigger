package com.practicum.golddigger.data.mapper

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class StorageDatesTest {

    private val march1UtcMillis = 1_709_251_200_000L

    private lateinit var defaultZone: TimeZone

    @Before
    fun rememberDefaults() {
        defaultZone = TimeZone.getDefault()
    }

    @After
    fun restoreDefaults() {
        TimeZone.setDefault(defaultZone)
    }

    @Test
    fun `purchase stored at utc midnight keeps its day in any zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

        assertEquals(LocalDate.of(2024, 3, 1), purchaseMillisToLocalDate(march1UtcMillis))
    }

    @Test
    fun `legacy local millis map to device date`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Minsk"))
        val march1At0130Minsk = march1UtcMillis - 90 * 60 * 1000L

        assertEquals(LocalDate.of(2024, 3, 1), purchaseMillisToLocalDate(march1At0130Minsk))
    }

    @Test
    fun `date converts to utc midnight millis in any zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

        assertEquals(march1UtcMillis, LocalDate.of(2024, 3, 1).toUtcMillis())
    }
}
