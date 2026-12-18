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
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.CurrencyCardUi
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalCardUi
import com.practicum.golddigger.presentation.model.MetalPriceUi
import com.practicum.golddigger.presentation.model.MetalsUi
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

    // Periods

    @Test
    fun `each card starts on one month and keeps its own period in the saved state`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val handle = SavedStateHandle()
        val viewModel = fakes.createViewModel(handle)
        assertEquals(HistoryPeriod.MONTH, viewModel.state.value.metals().period)
        assertEquals(HistoryPeriod.MONTH, viewModel.state.value.currencies().period)

        viewModel.onAction(DashboardAction.SelectMetalPeriod(HistoryPeriod.YEAR))
        viewModel.onAction(DashboardAction.SelectCurrencyPeriod(HistoryPeriod.HALF_YEAR))
        val restored = FakeDashboardUseCases().apply {
            addPurchase(MetalType.GOLD, "1", "400")
            setBalances(CurrencyCode.USD to "100")
        }
        val restoredState = restored.createViewModel(handle).state.value

        assertEquals(HistoryPeriod.YEAR, viewModel.state.value.metals().period)
        assertEquals(HistoryPeriod.HALF_YEAR, viewModel.state.value.currencies().period)
        assertEquals(HistoryPeriod.YEAR, restoredState.metals().period)
        assertEquals(HistoryPeriod.HALF_YEAR, restoredState.currencies().period)
        assertEquals(HistoryPeriod.YEAR, restored.getPriceHistory.calls.single().period)
        assertEquals(HistoryPeriod.HALF_YEAR, restored.currency.getHistory.calls.single().period)
    }

    @Test
    fun `metal period change cancels only the metal chart request`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        viewModel.onAction(DashboardAction.SelectMetalPeriod(HistoryPeriod.HALF_YEAR))
        viewModel.onAction(DashboardAction.SelectMetalPeriod(HistoryPeriod.YEAR))

        val metalCalls = fakes.getPriceHistory.calls
        assertEquals(listOf(true, true, false), metalCalls.map { it.cancelled })
        assertEquals(HistoryPeriod.YEAR, metalCalls.last().period)
        val currencyCall = fakes.currency.getHistory.calls.single()
        assertFalse(currencyCall.cancelled)
        assertEquals(HistoryPeriod.MONTH, currencyCall.period)
        assertEquals(1, fakes.refreshMarketRate.calls.size)

        metalCalls.first().respond("1", "2")
        assertEquals(ChartUiState.Loading, viewModel.state.value.metalCard().chart)
        metalCalls.last().respond("3", "4")
        assertTrue(viewModel.state.value.metalCard().chart is ChartUiState.Ready)
    }

    @Test
    fun `currency period change cancels only the currency chart request`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        viewModel.onAction(DashboardAction.SelectCurrencyPeriod(HistoryPeriod.YEAR))

        assertEquals(listOf(true, false), fakes.currency.getHistory.calls.map { it.cancelled })
        assertEquals(HistoryPeriod.YEAR, fakes.currency.getHistory.calls.last().period)
        assertFalse(fakes.getPriceHistory.calls.single().cancelled)
        assertEquals(1, fakes.currency.getRate.calls.size)
    }

    @Test
    fun `all for a metal starts at its first purchase`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400", TODAY.minusYears(3))
        fakes.addPurchase(MetalType.GOLD, "1", "400", TODAY.minusYears(2))
        val viewModel = fakes.createViewModel()
        assertNull(fakes.getPriceHistory.calls.single().firstPurchaseDate)

        viewModel.onAction(DashboardAction.SelectMetalPeriod(HistoryPeriod.ALL))

        assertEquals(TODAY.minusYears(3), fakes.getPriceHistory.calls.last().firstPurchaseDate)
    }

    @Test
    fun `deviation and chart of the old period are not shown under a new one`() {
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.single().respond("3.1")
        fakes.currency.getHistory.calls.single().respond("3.0", "3.0")
        assertTrue(viewModel.state.value.currencyCard().deviation != null)

        viewModel.onAction(DashboardAction.SelectCurrencyPeriod(HistoryPeriod.YEAR))

        val card = viewModel.state.value.currencyCard()
        assertNull(card.deviation)
        assertEquals(ChartUiState.Loading, card.chart)
    }

    // Metals card

    @Test
    fun `no purchases shows the add-first-purchase card and no metal request`() {
        val viewModel = fakes.createViewModel()

        assertEquals(MetalsUi.NoPurchases, viewModel.state.value.metals)
        assertTrue(fakes.refreshMarketRate.calls.isEmpty())
        assertTrue(fakes.getPriceHistory.calls.isEmpty())
    }

    @Test
    fun `cards come only for metals with purchases and load in parallel`() {
        fakes.addPurchase(MetalType.PLATINUM, "1", "200")
        fakes.addPurchase(MetalType.SILVER, "100", "3")
        val viewModel = fakes.createViewModel()

        val metals = viewModel.state.value.metals()
        assertEquals(listOf(MetalType.SILVER, MetalType.PLATINUM), metals.cards.map { it.metal })
        assertEquals(MetalType.SILVER, metals.selected)
        assertEquals(listOf(MetalType.SILVER, MetalType.PLATINUM), fakes.refreshMarketRate.calls.map { it.metal })
        assertEquals(listOf(MetalType.SILVER, MetalType.PLATINUM), fakes.getPriceHistory.calls.map { it.metal })
        assertTrue(fakes.getPriceHistory.calls.none { it.cancelled })
    }

    @Test
    fun `the metal swiped to is kept in the saved state and asks for nothing new`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.addPurchase(MetalType.SILVER, "100", "3")
        val handle = SavedStateHandle()
        val viewModel = fakes.createViewModel(handle)

        viewModel.onAction(DashboardAction.SelectMetal(MetalType.SILVER))

        assertEquals(MetalType.SILVER, viewModel.state.value.metals().selected)
        assertEquals(1, viewModel.state.value.metals().selectedIndex)
        assertEquals(listOf(MetalType.GOLD, MetalType.SILVER), fakes.getPriceHistory.calls.map { it.metal })
        assertTrue(fakes.getPriceHistory.calls.none { it.cancelled })

        val restored = FakeDashboardUseCases().apply {
            addPurchase(MetalType.GOLD, "1", "400")
            addPurchase(MetalType.SILVER, "100", "3")
        }
        assertEquals(MetalType.SILVER, restored.createViewModel(handle).state.value.metals().selected)
    }

    @Test
    fun `a metal sold out falls back to the first held one`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.addPurchase(MetalType.SILVER, "100", "3")
        fakes.addPurchase(MetalType.PLATINUM, "1", "200")
        val viewModel = fakes.createViewModel()
        viewModel.onAction(DashboardAction.SelectMetal(MetalType.PLATINUM))

        fakes.removePurchases(MetalType.PLATINUM)

        val metals = viewModel.state.value.metals()
        assertEquals(listOf(MetalType.GOLD, MetalType.SILVER), metals.cards.map { it.metal })
        assertEquals(MetalType.GOLD, metals.selected)
        assertEquals(0, metals.selectedIndex)

        fakes.removePurchases(MetalType.GOLD)
        fakes.removePurchases(MetalType.SILVER)
        assertEquals(MetalsUi.NoPurchases, viewModel.state.value.metals)
    }

    @Test
    fun `metal card shows the same numbers as the metals screen`() {
        fakes.addPurchase(MetalType.GOLD, "60", "450")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("363.79"))
        val viewModel = fakes.createViewModel()

        val card = viewModel.state.value.metalCard()
        assertEquals(0, BigDecimal("60").compareTo(card.summary.totalWeight))
        assertEquals(0, BigDecimal("21827.40").compareTo(card.summary.currentWorth))
        assertEquals(0, BigDecimal("-5172.60").compareTo(card.summary.profit))
        assertEquals(BigDecimal("-19.16"), card.summary.profitPercent?.setScale(2, RoundingMode.HALF_UP))
        assertEquals(0, BigDecimal("450").compareTo(card.summary.averagePrice))
        assertEquals(RateSource.BANK_BUYBACK, (card.price as MetalPriceUi.Ready).rate.source)
    }

    @Test
    fun `bank rate values a metal when the NBRB rate fails`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("350"))
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().fail(DomainError.Network)

        val state = viewModel.state.value
        assertEquals(RateSource.BANK_BUYBACK, (state.metalCard().price as MetalPriceUi.Ready).rate.source)
        val total = (state.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("700").compareTo(total.amount))
        assertFalse(total.isPartial)
    }

    @Test
    fun `a metal without any rate shows the refresh error`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalCard().price)

        fakes.refreshMarketRate.calls.single().fail(DomainError.Server)

        val card = viewModel.state.value.metalCard()
        assertEquals(MetalPriceUi.Error(DomainError.Server), card.price)
        assertTrue(card.hasError)
    }

    @Test
    fun `a refreshed metal without a usable price shows an error and is left out of the total`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("0")

        val state = viewModel.state.value
        assertEquals(MetalPriceUi.Error(DomainError.NoData), state.metalCard().price)
        assertEquals(listOf(MetalType.GOLD), (state.total as TotalUi.Ready).total.missingMetals)

        viewModel.onAction(DashboardAction.RetryMetal(MetalType.GOLD))
        assertEquals(2, fakes.refreshMarketRate.calls.size)
    }

    @Test
    fun `a refreshed metal waits for its rate to reach the holdings`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().response.complete(Outcome.Success(Unit))
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalCard().price)

        fakes.source.setNbrbRate(MetalType.GOLD, BigDecimal("380"))
        assertTrue(viewModel.state.value.metalCard().price is MetalPriceUi.Ready)
    }

    @Test
    fun `metal chart has no purchase markers and no average line`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400", TODAY.minusDays(1))
        val viewModel = fakes.createViewModel()

        fakes.getPriceHistory.calls.single().respond("400", "410")

        val model = (viewModel.state.value.metalCard().chart as ChartUiState.Ready).model
        assertTrue(model.markers.isEmpty())
        assertNull(model.averageValue)
    }

    // Currencies card

    @Test
    fun `no balances shows the add-amount card and no currency request`() {
        val viewModel = fakes.createViewModel()

        assertEquals(CurrenciesUi.NoBalances, viewModel.state.value.currencies)
        assertTrue(fakes.currency.getRate.calls.isEmpty())
        assertTrue(fakes.currency.getHistory.calls.isEmpty())
    }

    @Test
    fun `cards come only for currencies with a balance`() {
        fakes.setBalances(CurrencyCode.EUR to "50")
        val viewModel = fakes.createViewModel()

        val currencies = viewModel.state.value.currencies()
        assertEquals(listOf(CurrencyCode.EUR), currencies.cards.map { it.currency })
        assertEquals(CurrencyCode.EUR, currencies.selected)
        assertEquals(listOf(CurrencyCode.EUR), fakes.currency.getRate.calls.map { it.currency })
        assertEquals(listOf(CurrencyCode.EUR), fakes.currency.getHistory.calls.map { it.currency })
    }

    @Test
    fun `selecting a currency keeps the choice and falls back when its balance is removed`() {
        fakes.setBalances(CurrencyCode.USD to "100", CurrencyCode.EUR to "50")
        val handle = SavedStateHandle()
        val viewModel = fakes.createViewModel(handle)
        assertEquals(CurrencyCode.USD, viewModel.state.value.currencies().selected)

        viewModel.onAction(DashboardAction.SelectCurrency(CurrencyCode.EUR))
        assertEquals(CurrencyCode.EUR, viewModel.state.value.currencies().selected)
        val restored = FakeDashboardUseCases().apply { setBalances(CurrencyCode.USD to "100", CurrencyCode.EUR to "50") }
        assertEquals(CurrencyCode.EUR, restored.createViewModel(handle).state.value.currencies().selected)

        fakes.setBalances(CurrencyCode.USD to "100")
        assertEquals(CurrencyCode.USD, viewModel.state.value.currencies().selected)
        assertEquals(listOf(CurrencyCode.USD), viewModel.state.value.currencies().cards.map { it.currency })
        assertEquals(listOf(false, true), fakes.currency.getHistory.calls.map { it.cancelled })
    }

    @Test
    fun `currency card shows worth and deviation`() {
        fakes.setBalances(CurrencyCode.USD to "500")
        val viewModel = fakes.createViewModel()

        fakes.currency.getRate.calls.single().respond("3.0385")
        fakes.currency.getHistory.calls.single().respond("3.0", "3.0")

        val card = viewModel.state.value.currencyCard()
        assertEquals(BigDecimal("500"), card.balance)
        assertEquals(0, BigDecimal("1519.25").compareTo(card.worth))
        assertEquals(BigDecimal("1.2833"), card.deviation?.setScale(4, RoundingMode.HALF_UP))
        val chart = (card.chart as ChartUiState.Ready).model
        assertTrue(chart.markers.isEmpty())
        assertNull(chart.averageValue)
    }

    @Test
    fun `a failed currency rate does not block the metals card`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        fakes.currency.getRate.calls.single().fail(DomainError.Network)
        fakes.getPriceHistory.calls.single().respond("400", "410")

        val state = viewModel.state.value
        assertEquals(RateUiState.Error(DomainError.Network), state.currencyCard().rate)
        assertTrue(state.currencyCard().hasError)
        assertTrue(state.metalCard().chart is ChartUiState.Ready)
    }

    // Total

    @Test
    fun `total counts every held asset, not only the ones shown`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.addPurchase(MetalType.SILVER, "10", "3")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("380"))
        fakes.source.setBankRate(MetalType.SILVER, BigDecimal("4"))
        fakes.setBalances(CurrencyCode.USD to "100", CurrencyCode.EUR to "10")
        val viewModel = fakes.createViewModel()

        fakes.currency.getRate.calls.single { it.currency == CurrencyCode.USD }.respond("3")
        fakes.currency.getRate.calls.single { it.currency == CurrencyCode.EUR }.respond("3.5")

        // 2 × 380 + 10 × 4 + 100 × 3 + 10 × 3.5
        val total = (viewModel.state.value.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("1135").compareTo(total.amount))
    }

    @Test
    fun `total waits for rates still loading`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("380")
        assertEquals(TotalUi.Loading, viewModel.state.value.total)

        fakes.currency.getRate.calls.single().respond("3")

        val total = (viewModel.state.value.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("1060").compareTo(total.amount))
    }

    @Test
    fun `total waits for unread balances`() {
        fakes.currency.observeBalance.unread.value = setOf(CurrencyCode.EUR)
        val viewModel = fakes.createViewModel()

        assertEquals(TotalUi.Loading, viewModel.state.value.total)
        assertEquals(CurrenciesUi.Loading, viewModel.state.value.currencies)

        fakes.currency.observeBalance.unread.value = emptySet()
        assertEquals(0, BigDecimal.ZERO.compareTo((viewModel.state.value.total as TotalUi.Ready).total.amount))
    }

    @Test
    fun `total names the assets without a rate`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("380")
        fakes.currency.getRate.calls.single().fail(DomainError.Network)

        val total = (viewModel.state.value.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("760").compareTo(total.amount))
        assertEquals(listOf(CurrencyCode.USD), total.missingCurrencies)
        assertTrue(total.isPartial)
    }

    // Retry and return

    @Test
    fun `retry reloads only what failed on the card`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100", CurrencyCode.EUR to "10")
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().fail(DomainError.Network)
        fakes.getPriceHistory.calls.single().respond("400")
        fakes.currency.getRate.calls.forEach { it.respond("3") }
        fakes.currency.getHistory.calls.first { it.currency == CurrencyCode.USD }.fail(DomainError.Network)

        viewModel.onAction(DashboardAction.RetryMetal(MetalType.GOLD))
        viewModel.onAction(DashboardAction.RetryCurrency(CurrencyCode.USD))
        viewModel.onAction(DashboardAction.RetryCurrency(CurrencyCode.EUR))

        assertEquals(2, fakes.refreshMarketRate.calls.size)
        assertEquals(1, fakes.getPriceHistory.calls.size)
        assertEquals(2, fakes.currency.getRate.calls.size)
        assertEquals(
            listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.USD),
            fakes.currency.getHistory.calls.map { it.currency },
        )
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalCard().price)
        assertEquals(ChartUiState.Loading, viewModel.state.value.currencyCard().chart)
    }

    @Test
    fun `coming back soon after loading asks for nothing again`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        viewModel.onAction(DashboardAction.ScreenShown)

        fakes.passTime(10)
        viewModel.onAction(DashboardAction.ScreenShown)

        assertEquals(1, fakes.refreshMarketRate.calls.size)
        assertEquals(1, fakes.currency.getRate.calls.size)
    }

    @Test
    fun `coming back later refreshes the rates and keeps the shown ones meanwhile`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().respond("380")
        fakes.currency.getRate.calls.single().respond("3.0")
        val loaded = viewModel.state.value

        fakes.passTime(60)
        viewModel.onAction(DashboardAction.ScreenShown)

        assertEquals(2, fakes.refreshMarketRate.calls.size)
        assertEquals(2, fakes.currency.getRate.calls.size)
        assertEquals(loaded.total, viewModel.state.value.total)
        assertEquals(loaded.metalCard().price, viewModel.state.value.metalCard().price)
        assertEquals(loaded.currencyCard().rate, viewModel.state.value.currencyCard().rate)

        fakes.refreshMarketRate.calls.last().respond("390")
        fakes.currency.getRate.calls.last().respond("3.1")

        val price = (viewModel.state.value.metalCard().price as MetalPriceUi.Ready).rate.pricePerGram
        assertEquals(0, BigDecimal("390").compareTo(price))
        val rate = (viewModel.state.value.currencyCard().rate as RateUiState.Ready).rate.perUnit
        assertEquals(0, BigDecimal("3.1").compareTo(rate))
    }

    @Test
    fun `a failed refresh on return keeps the shown rates`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().respond("380")
        fakes.currency.getRate.calls.single().respond("3.0")
        val loaded = viewModel.state.value

        fakes.passTime(60)
        viewModel.onAction(DashboardAction.ScreenShown)
        fakes.refreshMarketRate.calls.last().fail(DomainError.Network)
        fakes.currency.getRate.calls.last().fail(DomainError.Network)

        assertEquals(loaded, viewModel.state.value)
    }

    @Test
    fun `a rate that failed before is asked again on return and its error replaced`() {
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.single().fail(DomainError.Network)

        fakes.passTime(60)
        viewModel.onAction(DashboardAction.ScreenShown)

        assertEquals(RateUiState.Loading, viewModel.state.value.currencyCard().rate)
        fakes.currency.getRate.calls.last().respond("3.0")
        assertTrue(viewModel.state.value.currencyCard().rate is RateUiState.Ready)
    }

    @Test
    fun `charts reload on return only when the day has changed`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        fakes.passTime(60 * 60)
        viewModel.onAction(DashboardAction.ScreenShown)
        assertEquals(1, fakes.getPriceHistory.calls.size)
        assertEquals(1, fakes.currency.getHistory.calls.size)

        fakes.passTime(24 * 60 * 60)
        viewModel.onAction(DashboardAction.ScreenShown)
        assertEquals(2, fakes.getPriceHistory.calls.size)
        assertEquals(2, fakes.currency.getHistory.calls.size)
    }

    private fun DashboardUiState.metals(): MetalsUi.Ready = metals as MetalsUi.Ready

    private fun DashboardUiState.currencies(): CurrenciesUi.Ready = currencies as CurrenciesUi.Ready

    private fun DashboardUiState.metalCard(): MetalCardUi = metals().cards[metals().selectedIndex]

    private fun DashboardUiState.currencyCard(): CurrencyCardUi = currencies().cards[currencies().selectedIndex]
}
