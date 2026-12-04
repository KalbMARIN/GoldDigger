package com.practicum.golddigger.presentation.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddGoldStateTest {

    @Test
    fun `can save with positive weight and price`() {
        assertTrue(AddGoldState(weight = "1,5", price = "250").canSave)
    }

    @Test
    fun `cannot save with empty or non-positive values`() {
        assertFalse(AddGoldState(weight = "", price = "250").canSave)
        assertFalse(AddGoldState(weight = "10", price = "0").canSave)
        assertFalse(AddGoldState(weight = "-1", price = "250").canSave)
        assertFalse(AddGoldState(weight = "abc", price = "250").canSave)
        assertFalse(AddGoldState(weight = "NaN", price = "250").canSave)
        assertFalse(AddGoldState(weight = "1e5", price = "250").canSave)
        assertFalse(AddGoldState(weight = "10", price = "Infinity").canSave)
    }

    @Test
    fun `invalid field is reported as error`() {
        val state = AddGoldState(weight = "1e5", price = "")

        assertTrue(state.weightInput.isError)
        assertFalse(state.priceInput.isError)
    }

    @Test
    fun `cannot save while saving`() {
        assertFalse(AddGoldState(weight = "10", price = "250", isSaving = true).canSave)
    }
}
