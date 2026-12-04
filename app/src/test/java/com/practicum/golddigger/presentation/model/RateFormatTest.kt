package com.practicum.golddigger.presentation.model

import org.junit.Assert.assertEquals
import org.junit.Test

class RateFormatTest {

    @Test
    fun `input text of large rate has no exponent`() {
        assertEquals("10000000", rateInputText(1.0E7))
    }

    @Test
    fun `input text of fractional rate drops trailing zeros`() {
        assertEquals("12.5", rateInputText(12.50))
    }

    @Test
    fun `input text of missing rate is empty`() {
        assertEquals("", rateInputText(0.0))
    }
}
