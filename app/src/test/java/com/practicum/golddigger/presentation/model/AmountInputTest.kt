package com.practicum.golddigger.presentation.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class AmountInputTest {

    @Test
    fun `comma and dot are decimal separators`() {
        assertValid("12.5", parseAmountInput("12,5"))
        assertValid("12.5", parseAmountInput("12.5"))
    }

    @Test
    fun `surrounding spaces are ignored`() {
        assertValid("3", parseAmountInput(" 3 "))
    }

    @Test
    fun `leading or trailing separator is accepted`() {
        assertValid("0.5", parseAmountInput(",5"))
        assertValid("12", parseAmountInput("12."))
    }

    @Test
    fun `blank text is empty`() {
        assertEquals(AmountInput.Empty, parseAmountInput(""))
        assertEquals(AmountInput.Empty, parseAmountInput("  "))
    }

    @Test
    fun `non finite and non positive values are invalid`() {
        listOf("1e5", "Infinity", "NaN", "-3", "0", "0,00", "12f", "1,2,3", "abc", ".", "+5")
            .forEach { text ->
                assertEquals("\"$text\"", AmountInput.Invalid, parseAmountInput(text))
            }
    }

    @Test
    fun `values outside double range are invalid`() {
        assertEquals(AmountInput.Invalid, parseAmountInput("1" + "0".repeat(400)))
        assertEquals(AmountInput.Invalid, parseAmountInput("0." + "0".repeat(400) + "1"))
    }

    @Test
    fun `only invalid input is an error`() {
        assertTrue(AmountInput.Invalid.isError)
        assertFalse(AmountInput.Empty.isError)
        assertFalse(parseAmountInput("1").isError)
    }

    private fun assertValid(expected: String, actual: AmountInput) {
        val value = (actual as? AmountInput.Valid)?.value
        assertEquals(0, BigDecimal(expected).compareTo(value ?: error("expected valid, was $actual")))
    }
}
