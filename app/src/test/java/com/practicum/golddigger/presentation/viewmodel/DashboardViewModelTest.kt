package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.portfolio.RateSource
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalCardUi
import com.practicum.golddigger.presentation.model.MetalCardsUi
import com.practicum.golddigger.presentation.model.MetalPriceUi
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.TotalUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class DashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val fakes = FakeDashboardUseCases()

    @Test
    fun `starts on one month and keeps the period in the saved state`() {
        val handle = SavedStateHandle()
        val viewModel = fakes.createViewModel(handle)
        assertEquals(HistoryPeriod.MONTH, viewModel.state.value.period)

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.YEAR))
        val restored = FakeDashboardUseCases().also { it.createViewModel(handle) }

        assertEquals(HistoryPeriod.YEAR, viewModel.state.value.period)
        assertEquals(HistoryPeriod.YEAR, restored.currency.getHistory.calls.first().period)
    }

    @Test
    fun `metal cards show the same numbers as the metals screen`() {
        fakes.addPurchase(MetalType.GOLD, "60", "450")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("363.79"))
        val viewModel = fakes.createViewModel()

        val card = viewModel.state.value.metalCard(MetalType.GOLD)
        assertEquals(0, BigDecimal("60").compareTo(card.summary.totalWeight))
        assertEquals(0, BigDecimal("21827.40").compareTo(card.summary.currentWorth))
        assertEquals(0, BigDecimal("-5172.60").compareTo(card.summary.profit))
        assertEquals(BigDecimal("-19.16"), card.summary.profitPercent?.setScale(2, RoundingMode.HALF_UP))
        assertEquals(0, BigDecimal("450").compareTo(card.summary.averagePrice))
        assertEquals(RateSource.BANK_BUYBACK, (card.price as MetalPriceUi.Ready).rate.source)
    }

    @Test
    fun `no purchases shows the add-first-purchase card and no metal request`() {
        val viewModel = fakes.createViewModel()

        assertEquals(MetalCardsUi.NoPurchases, viewModel.state.value.metals)
        assertTrue(fakes.refreshMarketRate.calls.isEmpty())
        assertTrue(fakes.getPriceHistory.calls.isEmpty())
    }

    @Test
    fun `metal without purchases has no card and no request`() {
        fakes.addPurchase(MetalType.SILVER, "100", "3")
        val viewModel = fakes.createViewModel()

        val cards = (viewModel.state.value.metals as MetalCardsUi.Cards).cards
        assertEquals(listOf(MetalType.SILVER), cards.map { it.metal })
        assertEquals(listOf(MetalType.SILVER), fakes.refreshMarketRate.calls.map { it.metal })
        assertEquals(listOf(MetalType.SILVER), fakes.getPriceHistory.calls.map { it.metal })
    }

    @Test
    fun `history for all assets is requested in parallel`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.addPurchase(MetalType.PLATINUM, "1", "200")
        fakes.createViewModel()

        assertEquals(listOf(MetalType.GOLD, MetalType.PLATINUM), fakes.getPriceHistory.calls.map { it.metal })
        assertEquals(CurrencyCode.entries, fakes.currency.getHistory.calls.map { it.currency })
        assertEquals(CurrencyCode.entries, fakes.currency.getRate.calls.map { it.currency })
        assertTrue(fakes.getPriceHistory.calls.none { it.cancelled })
    }

    @Test
    fun `all for a metal starts at its first purchase`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400", TODAY.minusYears(3))
        fakes.addPurchase(MetalType.GOLD, "1", "400", TODAY.minusYears(2))
        val viewModel = fakes.createViewModel()
        assertNull(fakes.getPriceHistory.calls.single().firstPurchaseDate)

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.ALL))

        assertEquals(TODAY.minusYears(3), fakes.getPriceHistory.calls.last().firstPurchaseDate)
    }

    @Test
    fun `period change cancels history requests`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        val viewModel = fakes.createViewModel()

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.HALF_YEAR))
        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.YEAR))

        val metalCalls = fakes.getPriceHistory.calls
        val currencyCalls = fakes.currency.getHistory.calls
        assertEquals(listOf(true, true, false), metalCalls.map { it.cancelled })
        assertEquals(HistoryPeriod.YEAR, metalCalls.last().period)
        assertEquals(4, currencyCalls.count { it.cancelled })
        assertEquals(listOf(HistoryPeriod.YEAR, HistoryPeriod.YEAR), currencyCalls.filterNot { it.cancelled }.map { it.period })
        assertEquals(CurrencyCode.entries.size, fakes.currency.getRate.calls.size)

        metalCalls.first().respond("1", "2")
        assertEquals(ChartUiState.Loading, viewModel.state.value.metalCard(MetalType.GOLD).chart)
        metalCalls.last().respond("3", "4")
        assertTrue(viewModel.state.value.metalCard(MetalType.GOLD).chart is ChartUiState.Ready)
    }

    @Test
    fun `a failed currency rate does not block the other cards`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        val viewModel = fakes.createViewModel()

        fakes.currency.getRate.calls.first { it.currency == CurrencyCode.USD }.fail(DomainError.Network)
        fakes.currency.getRate.calls.first { it.currency == CurrencyCode.EUR }.respond("3.5")
        fakes.getPriceHistory.calls.single().respond("400", "410")

        val state = viewModel.state.value
        assertEquals(RateUiState.Error(DomainError.Network), state.currencyCard(CurrencyCode.USD).rate)
        assertTrue(state.currencyCard(CurrencyCode.USD).hasError)
        assertTrue(state.currencyCard(CurrencyCode.EUR).rate is RateUiState.Ready)
        assertTrue(state.metalCard(MetalType.GOLD).chart is ChartUiState.Ready)
    }

    @Test
    fun `bank rate values a metal when the NBRB rate fails`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("350"))
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.forEach { it.respond("3") }

        fakes.refreshMarketRate.calls.single().fail(DomainError.Network)

        val state = viewModel.state.value
        assertEquals(RateSource.BANK_BUYBACK, (state.metalCard(MetalType.GOLD).price as MetalPriceUi.Ready).rate.source)
        val total = (state.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("700").compareTo(total.amount))
        assertFalse(total.isPartial)
    }

    @Test
    fun `a metal without any rate shows the refresh error`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalCard(MetalType.GOLD).price)

        fakes.refreshMarketRate.calls.single().fail(DomainError.Server)

        val card = viewModel.state.value.metalCard(MetalType.GOLD)
        assertEquals(MetalPriceUi.Error(DomainError.Server), card.price)
        assertTrue(card.hasError)
    }

    @Test
    fun `a refreshed metal without a usable price shows an error and is left out of the total`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.forEach { it.respond("3") }

        fakes.refreshMarketRate.calls.single().respond("0")

        val state = viewModel.state.value
        assertEquals(MetalPriceUi.Error(DomainError.NoData), state.metalCard(MetalType.GOLD).price)
        assertEquals(listOf(MetalType.GOLD), (state.total as TotalUi.Ready).total.missingMetals)

        viewModel.onAction(DashboardAction.RetryMetal(MetalType.GOLD))
        assertEquals(2, fakes.refreshMarketRate.calls.size)
    }

    @Test
    fun `a refreshed metal waits for its rate to reach the holdings`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().response.complete(Outcome.Success(Unit))
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalCard(MetalType.GOLD).price)

        fakes.source.setNbrbRate(MetalType.GOLD, BigDecimal("380"))
        assertTrue(viewModel.state.value.metalCard(MetalType.GOLD).price is MetalPriceUi.Ready)
    }

    @Test
    fun `deviation and chart of the old period are not shown under a new one`() {
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.first { it.currency == CurrencyCode.USD }.respond("3.1")
        fakes.currency.getHistory.calls.first { it.currency == CurrencyCode.USD }.respond("3.0", "3.0")
        assertTrue(viewModel.state.value.currencyCard(CurrencyCode.USD).deviation != null)

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.YEAR))

        val card = viewModel.state.value.currencyCard(CurrencyCode.USD)
        assertNull(card.deviation)
        assertEquals(ChartUiState.Loading, card.chart)
    }

    @Test
    fun `total waits for rates still loading`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.currency.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("100"))
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("380")
        assertEquals(TotalUi.Loading, viewModel.state.value.total)

        fakes.currency.getRate.calls.first { it.currency == CurrencyCode.USD }.respond("3")

        val total = (viewModel.state.value.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("1060").compareTo(total.amount))
    }

    @Test
    fun `total waits for unread balances`() {
        fakes.currency.observeBalance.unread.value = setOf(CurrencyCode.EUR)
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.forEach { it.respond("3") }

        assertEquals(TotalUi.Loading, viewModel.state.value.total)

        fakes.currency.observeBalance.unread.value = emptySet()
        assertEquals(0, BigDecimal.ZERO.compareTo((viewModel.state.value.total as TotalUi.Ready).total.amount))
    }

    @Test
    fun `total names the assets without a rate`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.currency.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("100"))
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("380")
        fakes.currency.getRate.calls.first { it.currency == CurrencyCode.USD }.fail(DomainError.Network)

        val total = (viewModel.state.value.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("760").compareTo(total.amount))
        assertEquals(listOf(CurrencyCode.USD), total.missingCurrencies)
        assertTrue(total.isPartial)
    }

    @Test
    fun `retry reloads only what failed`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().fail(DomainError.Network)
        fakes.getPriceHistory.calls.single().respond("400")
        fakes.currency.getRate.calls.first { it.currency == CurrencyCode.USD }.respond("3")
        fakes.currency.getHistory.calls.first { it.currency == CurrencyCode.USD }.fail(DomainError.Network)

        viewModel.onAction(DashboardAction.RetryMetal(MetalType.GOLD))
        viewModel.onAction(DashboardAction.RetryCurrency(CurrencyCode.USD))

        assertEquals(2, fakes.refreshMarketRate.calls.size)
        assertEquals(1, fakes.getPriceHistory.calls.size)
        assertEquals(1, fakes.currency.getRate.calls.count { it.currency == CurrencyCode.USD })
        assertEquals(2, fakes.currency.getHistory.calls.count { it.currency == CurrencyCode.USD })
        assertEquals(1, fakes.currency.getHistory.calls.count { it.currency == CurrencyCode.EUR })
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalCard(MetalType.GOLD).price)
        assertEquals(ChartUiState.Loading, viewModel.state.value.currencyCard(CurrencyCode.USD).chart)
    }

    @Test
    fun `currency card shows worth and deviation`() {
        fakes.currency.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("500"))
        val viewModel = fakes.createViewModel()

        fakes.currency.getRate.calls.first { it.currency == CurrencyCode.USD }.respond("3.0385")
        fakes.currency.getHistory.calls.first { it.currency == CurrencyCode.USD }.respond("3.0", "3.0")

        val card = viewModel.state.value.currencyCard(CurrencyCode.USD)
        assertEquals(BigDecimal("500"), card.balance)
        assertEquals(0, BigDecimal("1519.25").compareTo(card.worth))
        assertEquals(BigDecimal("1.2833"), card.deviation?.setScale(4, RoundingMode.HALF_UP))
        val chart = (card.chart as ChartUiState.Ready).model
        assertTrue(chart.markers.isEmpty())
        assertNull(chart.averageValue)
        assertNull(viewModel.state.value.currencyCard(CurrencyCode.EUR).balance)
    }

    @Test
    fun `metal chart has no purchase markers and no average line`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400", TODAY.minusDays(1))
        val viewModel = fakes.createViewModel()

        fakes.getPriceHistory.calls.single().respond("400", "410")

        val model = (viewModel.state.value.metalCard(MetalType.GOLD).chart as ChartUiState.Ready).model
        assertTrue(model.markers.isEmpty())
        assertNull(model.averageValue)
    }

    @Test
    fun `coming back soon after loading asks for nothing again`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        viewModel.onAction(DashboardAction.ScreenShown)

        fakes.passTime(10)
        viewModel.onAction(DashboardAction.ScreenShown)

        assertEquals(1, fakes.refreshMarketRate.calls.size)
        assertEquals(CurrencyCode.entries.size, fakes.currency.getRate.calls.size)
    }

    @Test
    fun `coming back later refreshes the rates and keeps the shown ones meanwhile`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().respond("380")
        fakes.currency.getRate.calls.forEach { it.respond("3.0") }
        val loaded = viewModel.state.value

        fakes.passTime(60)
        viewModel.onAction(DashboardAction.ScreenShown)

        assertEquals(2, fakes.refreshMarketRate.calls.size)
        assertEquals(2 * CurrencyCode.entries.size, fakes.currency.getRate.calls.size)
        assertEquals(loaded.total, viewModel.state.value.total)
        assertEquals(loaded.metalCard(MetalType.GOLD).price, viewModel.state.value.metalCard(MetalType.GOLD).price)
        assertEquals(loaded.currencyCard(CurrencyCode.USD).rate, viewModel.state.value.currencyCard(CurrencyCode.USD).rate)

        fakes.refreshMarketRate.calls.last().respond("390")
        fakes.currency.getRate.calls.last { it.currency == CurrencyCode.USD }.respond("3.1")

        val price = (viewModel.state.value.metalCard(MetalType.GOLD).price as MetalPriceUi.Ready).rate.pricePerGram
        assertEquals(0, BigDecimal("390").compareTo(price))
        val rate = (viewModel.state.value.currencyCard(CurrencyCode.USD).rate as RateUiState.Ready).rate.perUnit
        assertEquals(0, BigDecimal("3.1").compareTo(rate))
    }

    @Test
    fun `a failed refresh on return keeps the shown rates`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().respond("380")
        fakes.currency.getRate.calls.forEach { it.respond("3.0") }
        val loaded = viewModel.state.value

        fakes.passTime(60)
        viewModel.onAction(DashboardAction.ScreenShown)
        fakes.refreshMarketRate.calls.last().fail(DomainError.Network)
        fakes.currency.getRate.calls.drop(2).forEach { it.fail(DomainError.Network) }

        assertEquals(loaded, viewModel.state.value)
    }

    @Test
    fun `a rate that failed before is asked again on return and its error replaced`() {
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.forEach { it.fail(DomainError.Network) }

        fakes.passTime(60)
        viewModel.onAction(DashboardAction.ScreenShown)

        assertEquals(RateUiState.Loading, viewModel.state.value.currencyCard(CurrencyCode.USD).rate)
        fakes.currency.getRate.calls.last { it.currency == CurrencyCode.USD }.respond("3.0")
        assertTrue(viewModel.state.value.currencyCard(CurrencyCode.USD).rate is RateUiState.Ready)
    }

    @Test
    fun `charts reload on return only when the day has changed`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()

        fakes.passTime(60 * 60)
        viewModel.onAction(DashboardAction.ScreenShown)
        assertEquals(1, fakes.getPriceHistory.calls.size)
        assertEquals(CurrencyCode.entries.size, fakes.currency.getHistory.calls.size)

        fakes.passTime(24 * 60 * 60)
        viewModel.onAction(DashboardAction.ScreenShown)
        assertEquals(2, fakes.getPriceHistory.calls.size)
        assertEquals(2 * CurrencyCode.entries.size, fakes.currency.getHistory.calls.size)
    }

    private fun DashboardUiState.metalCard(metal: MetalType): MetalCardUi =
        (metals as MetalCardsUi.Cards).cards.single { it.metal == metal }

    private fun DashboardUiState.currencyCard(currency: CurrencyCode) = currencies.single { it.currency == currency }
}
