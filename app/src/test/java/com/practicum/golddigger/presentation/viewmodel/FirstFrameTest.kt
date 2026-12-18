package com.practicum.golddigger.presentation.viewmodel

import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The state before any coroutine has run is what the first frame draws. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirstFrameTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    @Test
    fun `metals screen starts on the metal from its route`() {
        val viewModel = FakeUseCases().createViewModel(metalsHandle(MetalType.PLATINUM))

        assertEquals(MetalType.PLATINUM, viewModel.state.value.selectedMetal)
    }

    @Test
    fun `currency screen starts on the currency from its route`() {
        val viewModel = FakeCurrencyUseCases().createViewModel(currencyHandle(CurrencyCode.CNY))

        assertEquals(CurrencyCode.CNY, viewModel.state.value.selected)
    }
}
