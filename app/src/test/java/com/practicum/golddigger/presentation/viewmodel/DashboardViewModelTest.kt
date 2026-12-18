package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.portfolio.RateSource
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.CurrencyRowUi
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalPriceUi
import com.practicum.golddigger.presentation.model.MetalRowUi
import com.practicum.golddigger.presentation.model.MetalsUi
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.TotalChangeUi
import com.practicum.golddigger.presentation.model.TotalUi
import com.practicum.golddigger.presentation.model.TrendUi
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

    // Period

    @Test
    fun `starts on one month and keeps the period in the saved state`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val handle = SavedStateHandle()
        val viewModel = fakes.createViewModel(handle)
        assertEquals(HistoryPeriod.MONTH, viewModel.state.value.period)

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.YEAR))
        val restored = FakeDashboardUseCases().apply {
            addPurchase(MetalType.GOLD, "1", "400")
            setBalances(CurrencyCode.USD to "100")
        }
        restored.createViewModel(handle)

        assertEquals(HistoryPeriod.YEAR, viewModel.state.value.period)
        assertEquals(HistoryPeriod.YEAR, restored.getPriceHistory.calls.single().period)
        assertEquals(HistoryPeriod.YEAR, restored.currency.getHistory.calls.single().period)
    }

    @Test
    fun `period change cancels the trends still loading and keeps the rates`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.HALF_YEAR))
        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.YEAR))

        val metalCalls = fakes.getPriceHistory.calls
        assertEquals(listOf(true, true, false), metalCalls.map { it.cancelled })
        assertEquals(HistoryPeriod.YEAR, metalCalls.last().period)
        assertEquals(listOf(true, true, false), fakes.currency.getHistory.calls.map { it.cancelled })
        assertEquals(1, fakes.refreshMarketRate.calls.size)
        assertEquals(1, fakes.currency.getRate.calls.size)

        metalCalls.first().respond("1", "2")
        assertEquals(TrendUi.Loading, viewModel.state.value.metalRow(MetalType.GOLD).trend)
        metalCalls.last().respond("3", "4")
        assertTrue(viewModel.state.value.metalRow(MetalType.GOLD).trend is TrendUi.Ready)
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
    fun `a trend of the old period is not shown under a new one`() {
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.currency.getHistory.calls.single().respond("3.0", "3.1")
        assertTrue(viewModel.state.value.currencyRow(CurrencyCode.USD).trend is TrendUi.Ready)

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.YEAR))

        assertEquals(TrendUi.Loading, viewModel.state.value.currencyRow(CurrencyCode.USD).trend)
    }

    // Rows

    @Test
    fun `nothing held offers both first steps and asks for nothing`() {
        val viewModel = fakes.createViewModel()

        assertEquals(MetalsUi.NoPurchases, viewModel.state.value.metals)
        assertEquals(CurrenciesUi.NoBalances, viewModel.state.value.currencies)
        assertTrue(fakes.refreshMarketRate.calls.isEmpty())
        assertTrue(fakes.getPriceHistory.calls.isEmpty())
        assertTrue(fakes.currency.getRate.calls.isEmpty())
        assertTrue(fakes.currency.getHistory.calls.isEmpty())
    }

    @Test
    fun `rows come only for held assets and load in parallel`() {
        fakes.addPurchase(MetalType.PLATINUM, "1", "200")
        fakes.addPurchase(MetalType.SILVER, "100", "3")
        fakes.setBalances(CurrencyCode.EUR to "50")
        val viewModel = fakes.createViewModel()

        val state = viewModel.state.value
        assertEquals(listOf(MetalType.SILVER, MetalType.PLATINUM), (state.metals as MetalsUi.Ready).rows.map { it.metal })
        assertEquals(listOf(CurrencyCode.EUR), (state.currencies as CurrenciesUi.Ready).rows.map { it.currency })
        assertEquals(listOf(MetalType.SILVER, MetalType.PLATINUM), fakes.refreshMarketRate.calls.map { it.metal })
        assertEquals(listOf(MetalType.SILVER, MetalType.PLATINUM), fakes.getPriceHistory.calls.map { it.metal })
        assertEquals(listOf(CurrencyCode.EUR), fakes.currency.getRate.calls.map { it.currency })
        assertEquals(listOf(CurrencyCode.EUR), fakes.currency.getHistory.calls.map { it.currency })
        assertTrue(fakes.getPriceHistory.calls.none { it.cancelled })
    }

    @Test
    fun `a removed balance takes its row away and cancels its trend`() {
        fakes.setBalances(CurrencyCode.USD to "100", CurrencyCode.EUR to "50")
        val viewModel = fakes.createViewModel()

        fakes.setBalances(CurrencyCode.USD to "100")

        val rows = (viewModel.state.value.currencies as CurrenciesUi.Ready).rows
        assertEquals(listOf(CurrencyCode.USD), rows.map { it.currency })
        assertTrue(fakes.currency.getHistory.calls.single { it.currency == CurrencyCode.EUR }.cancelled)

        fakes.setBalances()
        assertEquals(CurrenciesUi.NoBalances, viewModel.state.value.currencies)
    }

    @Test
    fun `metal row shows the same numbers as the metals screen`() {
        fakes.addPurchase(MetalType.GOLD, "60", "450")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("363.79"))
        val viewModel = fakes.createViewModel()

        val row = viewModel.state.value.metalRow(MetalType.GOLD)
        assertEquals(0, BigDecimal("60").compareTo(row.summary.totalWeight))
        assertEquals(0, BigDecimal("21827.40").compareTo(row.summary.currentWorth))
        assertEquals(BigDecimal("-19.16"), row.summary.profitPercent?.setScale(2, RoundingMode.HALF_UP))
        assertEquals(RateSource.BANK_BUYBACK, (row.price as MetalPriceUi.Ready).rate.source)
    }

    @Test
    fun `trend shows the NBRB prices and how they moved over the period`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()

        fakes.getPriceHistory.calls.single().respond("400", "410", "420")

        val trend = viewModel.state.value.metalRow(MetalType.GOLD).trend as TrendUi.Ready
        assertEquals(listOf("400", "410", "420").map(::BigDecimal), trend.points)
        assertEquals(0, BigDecimal("5").compareTo(trend.change))
    }

    @Test
    fun `a long trend is thinned out and keeps its last price`() {
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        // 1001 prices: taking every n-th one alone would leave the last price out.
        fakes.currency.getHistory.calls.single().respond(*Array(1001) { BigDecimal("3").add(BigDecimal(it).movePointLeft(3)).toPlainString() })

        val trend = viewModel.state.value.currencyRow(CurrencyCode.USD).trend as TrendUi.Ready
        assertTrue(trend.points.size in 100..121)
        assertEquals(0, BigDecimal("4").compareTo(trend.points.last()))
        // From the first price to the last one, whatever was left out between them: 3 to 4.
        assertEquals(BigDecimal("33.33"), trend.change?.setScale(2, RoundingMode.HALF_UP))
    }

    @Test
    fun `an empty or failed trend says so`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        fakes.getPriceHistory.calls.single().respond()
        fakes.currency.getHistory.calls.single().fail(DomainError.Network)

        assertEquals(TrendUi.Empty, viewModel.state.value.metalRow(MetalType.GOLD).trend)
        val currency = viewModel.state.value.currencyRow(CurrencyCode.USD)
        assertEquals(TrendUi.Error(DomainError.Network), currency.trend)
        assertTrue(currency.hasError)
    }

    @Test
    fun `bank rate values a metal when the NBRB rate fails`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("350"))
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().fail(DomainError.Network)

        val state = viewModel.state.value
        assertEquals(RateSource.BANK_BUYBACK, (state.metalRow(MetalType.GOLD).price as MetalPriceUi.Ready).rate.source)
        val total = (state.total as TotalUi.Ready).total
        assertEquals(0, BigDecimal("700").compareTo(total.amount))
        assertFalse(total.isPartial)
    }

    @Test
    fun `a metal without any rate shows the refresh error`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalRow(MetalType.GOLD).price)

        fakes.refreshMarketRate.calls.single().fail(DomainError.Server)

        val row = viewModel.state.value.metalRow(MetalType.GOLD)
        assertEquals(MetalPriceUi.Error(DomainError.Server), row.price)
        assertTrue(row.hasError)
    }

    @Test
    fun `a refreshed metal without a usable price shows an error and is left out of the total`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("0")

        val state = viewModel.state.value
        assertEquals(MetalPriceUi.Error(DomainError.NoData), state.metalRow(MetalType.GOLD).price)
        assertEquals(listOf(MetalType.GOLD), (state.total as TotalUi.Ready).total.missingMetals)

        viewModel.onAction(DashboardAction.RetryMetal(MetalType.GOLD))
        assertEquals(2, fakes.refreshMarketRate.calls.size)
    }

    @Test
    fun `a refreshed metal waits for its rate to reach the holdings`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().response.complete(Outcome.Success(Unit))
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalRow(MetalType.GOLD).price)

        fakes.source.setNbrbRate(MetalType.GOLD, BigDecimal("380"))
        assertTrue(viewModel.state.value.metalRow(MetalType.GOLD).price is MetalPriceUi.Ready)
    }

    @Test
    fun `currency row shows its worth`() {
        fakes.setBalances(CurrencyCode.USD to "500")
        val viewModel = fakes.createViewModel()

        fakes.currency.getRate.calls.single().respond("3.0385")

        val row = viewModel.state.value.currencyRow(CurrencyCode.USD)
        assertEquals(BigDecimal("500"), row.balance)
        assertEquals(0, BigDecimal("1519.25").compareTo(row.worth))
    }

    @Test
    fun `a failed currency rate does not block the metal rows`() {
        fakes.addPurchase(MetalType.GOLD, "1", "400")
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()

        fakes.currency.getRate.calls.single().fail(DomainError.Network)
        fakes.getPriceHistory.calls.single().respond("400", "410")

        val state = viewModel.state.value
        assertEquals(RateUiState.Error(DomainError.Network), state.currencyRow(CurrencyCode.USD).rate)
        assertTrue(state.currencyRow(CurrencyCode.USD).hasError)
        assertTrue(state.metalRow(MetalType.GOLD).trend is TrendUi.Ready)
    }

    // Total

    @Test
    fun `total counts every held asset`() {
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


    // Change of the total

    @Test
    fun `total shows how the prices moved what is held over the period`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("380"))
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.single().respond("3")
        assertEquals(TotalChangeUi.Loading, viewModel.state.value.totalChange())

        fakes.getPriceHistory.calls.single().respond("400", "420")
        assertEquals(TotalChangeUi.Loading, viewModel.state.value.totalChange())
        fakes.currency.getHistory.calls.single().respond("3", "3.2")

        // 2 g from 400 to 420 and 100 USD from 3 to 3.2: 1100 to 1160.
        val change = viewModel.state.value.totalChange() as TotalChangeUi.Ready
        assertEquals(0, BigDecimal("60").compareTo(change.amount))
        assertEquals(BigDecimal("5.45"), change.percent.setScale(2, RoundingMode.HALF_UP))
        assertEquals(listOf(0, 0), listOf("1100", "1160").zip(change.bars) { expected, bar -> BigDecimal(expected).compareTo(bar) })
    }

    @Test
    fun `a held asset without prices leaves the change out rather than shrinking it`() {
        fakes.addPurchase(MetalType.GOLD, "2", "400")
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("380"))
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.single().respond("3")

        fakes.getPriceHistory.calls.single().respond("400", "420")
        fakes.currency.getHistory.calls.single().fail(DomainError.Network)

        assertEquals(TotalChangeUi.Unavailable, viewModel.state.value.totalChange())
    }

    @Test
    fun `change of an old period is not shown under a new one`() {
        fakes.setBalances(CurrencyCode.USD to "100")
        val viewModel = fakes.createViewModel()
        fakes.currency.getRate.calls.single().respond("3")
        fakes.currency.getHistory.calls.single().respond("3", "3.2")
        assertTrue(viewModel.state.value.totalChange() is TotalChangeUi.Ready)

        viewModel.onAction(DashboardAction.SelectPeriod(HistoryPeriod.YEAR))

        assertEquals(TotalChangeUi.Loading, viewModel.state.value.totalChange())
    }

    // Retry and return

    @Test
    fun `retry reloads only what failed in the row`() {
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
        assertEquals(MetalPriceUi.Loading, viewModel.state.value.metalRow(MetalType.GOLD).price)
        assertEquals(TrendUi.Loading, viewModel.state.value.currencyRow(CurrencyCode.USD).trend)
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
        assertEquals(loaded, viewModel.state.value)

        fakes.refreshMarketRate.calls.last().respond("390")
        fakes.currency.getRate.calls.last().respond("3.1")

        val price = (viewModel.state.value.metalRow(MetalType.GOLD).price as MetalPriceUi.Ready).rate.pricePerGram
        assertEquals(0, BigDecimal("390").compareTo(price))
        val rate = (viewModel.state.value.currencyRow(CurrencyCode.USD).rate as RateUiState.Ready).rate.perUnit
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

        assertEquals(RateUiState.Loading, viewModel.state.value.currencyRow(CurrencyCode.USD).rate)
        fakes.currency.getRate.calls.last().respond("3.0")
        assertTrue(viewModel.state.value.currencyRow(CurrencyCode.USD).rate is RateUiState.Ready)
    }

    @Test
    fun `trends reload on return only when the day has changed`() {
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

    private fun DashboardUiState.totalChange(): TotalChangeUi = (total as TotalUi.Ready).change

    private fun DashboardUiState.metalRow(metal: MetalType): MetalRowUi =
        (metals as MetalsUi.Ready).rows.single { it.metal == metal }

    private fun DashboardUiState.currencyRow(currency: CurrencyCode): CurrencyRowUi =
        (currencies as CurrenciesUi.Ready).rows.single { it.currency == currency }
}
