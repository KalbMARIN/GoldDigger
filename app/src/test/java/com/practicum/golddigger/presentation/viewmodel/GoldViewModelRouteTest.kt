package com.practicum.golddigger.presentation.viewmodel

import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.model.GoldAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GoldViewModelRouteTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `starts on the metal from the route`() {
        val fakes = FakeUseCases()

        val viewModel = fakes.createViewModel(metalsHandle(MetalType.SILVER))

        assertEquals(MetalType.SILVER, viewModel.state.value.selectedMetal)
        assertEquals(listOf(MetalType.SILVER), fakes.refreshMarketRate.calls.map { it.metal })
    }

    @Test
    fun `metal picked on the screen survives a recreated view model`() {
        val fakes = FakeUseCases()
        val handle = metalsHandle(MetalType.GOLD)
        fakes.createViewModel(handle).onAction(GoldAction.SelectMetal(MetalType.PLATINUM))

        val recreated = fakes.createViewModel(handle)

        assertEquals(MetalType.PLATINUM, recreated.state.value.selectedMetal)
    }
}
