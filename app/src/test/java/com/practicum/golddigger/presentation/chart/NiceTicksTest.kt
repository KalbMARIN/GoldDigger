package com.practicum.golddigger.presentation.chart

import org.junit.Assert.assertEquals
import org.junit.Test

class NiceTicksTest {

    @Test
    fun `step rounds to one two or five times power of ten`() {
        assertEquals(0.1, niceStep(0.0888), 0.0)
        assertEquals(0.2, niceStep(0.17), 0.0)
        assertEquals(0.5, niceStep(0.31), 0.0)
        assertEquals(5.0, niceStep(6.48), 0.0)
        assertEquals(10.0, niceStep(7.2), 0.0)
        assertEquals(1.0, niceStep(1.0), 0.0)
        assertEquals(200.0, niceStep(180.0), 0.0)
    }

    @Test
    fun `fraction digits follow the step`() {
        assertEquals(2, fractionDigitsFor(0.05))
        assertEquals(1, fractionDigitsFor(0.2))
        assertEquals(0, fractionDigitsFor(1.0))
        assertEquals(0, fractionDigitsFor(10.0))
        assertEquals(3, fractionDigitsFor(0.001))
    }

    @Test
    fun `ticks are step multiples inside the range`() {
        assertEquals(listOf(1.2, 1.3, 1.4, 1.5, 1.6), tickValues(1.173, 1.617, 0.1))
        assertEquals(listOf(340.0, 345.0, 350.0, 355.0, 360.0, 365.0), tickValues(337.3, 369.7, 5.0))
    }

    @Test
    fun `tick values have no floating noise`() {
        val ticks = tickValues(0.25, 0.75, 0.1)

        assertEquals(listOf(0.3, 0.4, 0.5, 0.6, 0.7), ticks)
    }
}
