package com.practicum.golddigger.presentation.viewmodel

import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.GoldAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
class GoldViewModelChartTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `chart is not requested in list view`() = runTest {
        val fakes = FakeUseCases()

        fakes.createViewModel()

        assertTrue(fakes.getPriceHistory.calls.isEmpty())
    }

    @Test
    fun `going back to the chart keeps the loaded history`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")

        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = false))
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        assertEquals(1, fakes.getPriceHistory.calls.size)
        assertTrue(viewModel.state.value.chart is ChartUiState.Ready)
    }

    @Test
    fun `metal switched away and back in list view shows its chart again`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = false))

        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
        viewModel.onAction(GoldAction.SelectMetal(MetalType.GOLD))
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        assertTrue(viewModel.state.value.chart is ChartUiState.Ready)
    }

    @Test
    fun `metal switched in list view loads its history when the chart opens`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = false))

        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        assertEquals(listOf(MetalType.GOLD, MetalType.SILVER), fakes.getPriceHistory.calls.map { it.metal })
        assertEquals(ChartUiState.Loading, viewModel.state.value.chart)
    }

    @Test
    fun `default period is all`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        assertEquals(HistoryPeriod.ALL, viewModel.state.value.chartPeriod)
        assertEquals(listOf(HistoryPeriod.ALL), fakes.getPriceHistory.calls.map { it.period })
    }

    @Test
    fun `chart shows loading while history is requested`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        assertEquals(ChartUiState.Loading, viewModel.state.value.chart)
    }

    @Test
    fun `loaded history becomes a chart`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")

        val chart = viewModel.state.value.chart as ChartUiState.Ready
        assertEquals(2, chart.model.xs.size)
    }

    @Test
    fun `history without points is empty`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        fakes.getPriceHistory.calls.single().respond()

        assertEquals(ChartUiState.Empty, viewModel.state.value.chart)
    }

    @Test
    fun `failed history shows error and retry loads again`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        fakes.getPriceHistory.calls.single().fail(DomainError.Network)
        assertEquals(ChartUiState.Error(DomainError.Network), viewModel.state.value.chart)

        viewModel.onAction(GoldAction.RetryHistory)
        assertEquals(ChartUiState.Loading, viewModel.state.value.chart)
        fakes.getPriceHistory.calls.last().respond("200.0", "210.0")

        assertEquals(2, fakes.getPriceHistory.calls.size)
        assertTrue(viewModel.state.value.chart is ChartUiState.Ready)
    }

    @Test
    fun `retry while loading replaces the running request`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        viewModel.onAction(GoldAction.RetryHistory)

        val (first, second) = fakes.getPriceHistory.calls
        assertTrue(first.cancelled)
        assertTrue(!second.cancelled)
    }

    @Test
    fun `selected period is requested and kept across metals`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        viewModel.onAction(GoldAction.SelectPeriod(HistoryPeriod.YEAR))
        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

        val last = fakes.getPriceHistory.calls.last()
        assertEquals(MetalType.SILVER, last.metal)
        assertEquals(HistoryPeriod.YEAR, last.period)
        assertEquals(HistoryPeriod.YEAR, viewModel.state.value.chartPeriod)
    }

    @Test
    fun `switching period cancels the stale request`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        viewModel.onAction(GoldAction.SelectPeriod(HistoryPeriod.MONTH))
        val (stale, current) = fakes.getPriceHistory.calls
        stale.respond("1.0", "1.1", "1.2")
        current.respond("200.0", "210.0")

        assertTrue(stale.cancelled)
        val chart = viewModel.state.value.chart as ChartUiState.Ready
        assertEquals(2, chart.model.xs.size)
    }

    @Test
    fun `new purchase in a fixed period updates markers without reloading`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.SelectPeriod(HistoryPeriod.MONTH))
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")

        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(
            Purchase(id = 1, metal = MetalType.GOLD, weightGrams = BigDecimal.ONE, pricePerGram = BigDecimal("205"), date = TODAY),
        )

        assertEquals(1, fakes.getPriceHistory.calls.size)
        val chart = viewModel.state.value.chart as ChartUiState.Ready
        assertEquals(1, chart.model.markers.size)
    }

    @Test
    fun `chart shows average purchase price`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(
            Purchase(id = 1, metal = MetalType.GOLD, weightGrams = BigDecimal.ONE, pricePerGram = BigDecimal("190"), date = TODAY),
            Purchase(id = 2, metal = MetalType.GOLD, weightGrams = BigDecimal.ONE, pricePerGram = BigDecimal("230"), date = TODAY),
        )
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        fakes.getPriceHistory.calls.single().respond("200.0", "220.0")

        val chart = viewModel.state.value.chart as ChartUiState.Ready
        assertEquals(0.5f, chart.model.averageY!!, 1e-5f)
    }

    @Test
    fun `chart model is built on the injected dispatcher`() = runTest {
        val chartDispatcher = StandardTestDispatcher(testScheduler)
        val fakes = FakeUseCases(holdRequests = true, chartDispatcher = chartDispatcher)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")
        assertEquals(ChartUiState.Loading, viewModel.state.value.chart)

        advanceUntilIdle()
        assertTrue(viewModel.state.value.chart is ChartUiState.Ready)
    }

    @Test
    fun `chart and rate are asked again when the screen is shown on a new day`() = runTest {
        val clock = MutableClock(fixedClock.instant())
        val fakes = FakeUseCases(holdRequests = true, clock = clock)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")
        val ratesBefore = fakes.refreshMarketRate.calls.size

        clock.instant = clock.instant.plus(Duration.ofDays(1))
        viewModel.onAction(GoldAction.ScreenShown)

        assertEquals(2, fakes.getPriceHistory.calls.size)
        assertEquals(ratesBefore + 1, fakes.refreshMarketRate.calls.size)
    }

    @Test
    fun `screen shown again on the same day asks for nothing`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
        fakes.getPriceHistory.calls.single().respond("200.0", "210.0")
        val ratesBefore = fakes.refreshMarketRate.calls.size

        viewModel.onAction(GoldAction.ScreenShown)

        assertEquals(1, fakes.getPriceHistory.calls.size)
        assertEquals(ratesBefore, fakes.refreshMarketRate.calls.size)
    }

    @Test
    fun `saving a purchase on a new day reloads the chart up to that day`() = runTest {
        val clock = MutableClock(fixedClock.instant())
        val fakes = FakeUseCases(clock = clock)
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(
            Purchase(1, MetalType.GOLD, BigDecimal.ONE, BigDecimal("250"), TODAY.minusMonths(2)),
        )
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
        val loadsBefore = fakes.getPriceHistory.calls.size

        clock.instant = clock.instant.plus(Duration.ofDays(1))
        viewModel.onAction(GoldAction.OpenAddSheet)
        viewModel.onAction(GoldAction.OnWeightChanged("1"))
        viewModel.onAction(GoldAction.OnPriceChanged("300"))
        viewModel.onAction(GoldAction.SavePurchase)

        assertTrue(fakes.getPriceHistory.calls.size > loadsBefore)
    }
}
