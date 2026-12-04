package com.practicum.golddigger.presentation.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class RateFormatTest {

    @Test
    fun `input text of large rate has no exponent`() {
        assertEquals("10000000", rateInputText(BigDecimal("1.0E7")))
    }

    @Test
    fun `input text of fractional rate drops trailing zeros`() {
        assertEquals("12.5", rateInputText(BigDecimal("12.50")))
    }

    @Test
    fun `input text of missing rate is empty`() {
        assertEquals("", rateInputText(null))
    }
}
