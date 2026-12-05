package com.practicum.golddigger.di

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone

class SystemZoneClockTest {

    private val originalZone = TimeZone.getDefault()

    @After
    fun restoreZone() {
        TimeZone.setDefault(originalZone)
    }

    @Test
    fun `zone follows system default changes`() {
        val clock = SystemZoneClock()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Minsk"))
        assertEquals(ZoneId.of("Europe/Minsk"), clock.zone)

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
        assertEquals(ZoneId.of("Asia/Tokyo"), clock.zone)
    }

    @Test
    fun `instant is current time`() {
        val before = Instant.now()
        val now = SystemZoneClock().instant()
        assertTrue(!now.isBefore(before) && !now.isAfter(Instant.now()))
    }

    @Test
    fun `with zone returns system clock in that zone`() {
        val zone = ZoneId.of("Asia/Tokyo")
        assertEquals(zone, SystemZoneClock().withZone(zone).zone)
    }
}
