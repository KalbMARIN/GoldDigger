package com.practicum.golddigger.presentation.viewmodel

import app.cash.turbine.test
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.BalanceSheetMode
import com.practicum.golddigger.presentation.model.CurrencyAction
import com.practicum.golddigger.presentation.model.CurrencyEvent
import com.practicum.golddigger.presentation.model.RateUiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration

class CurrencyViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val fakes = FakeCurrencyUseCases()

    @Test
    fun `starts on the currency from the route`() {
        val viewModel = fakes.createViewModel(currencyHandle(CurrencyCode.EUR))

        assertEquals(CurrencyCode.EUR, viewModel.state.value.selected)
        assertEquals(listOf(CurrencyCode.EUR), fakes.getRate.calls.map { it.currency })
        assertEquals(listOf(CurrencyCode.EUR), fakes.getHistory.calls.map { it.currency })
    }

    @Test
    fun `starts on one year of history`() {
        fakes.createViewModel()

        assertEquals(HistoryPeriod.YEAR, fakes.getHistory.calls.single().period)
    }

    @Test
    fun `shows rate, worth and deviation from the period average`() {
        fakes.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("500"))
        val viewModel = fakes.createViewModel()

        fakes.getRate.calls.single().respond("3.0385")
        fakes.getHistory.calls.single().respond("3.0", "3.0")

        val state = viewModel.state.value
        assertEquals(BigDecimal("500"), state.balance)
        assertEquals(RateUiState.Ready(CurrencyRate(TODAY, BigDecimal("3.0385"))), state.rate)
        assertEquals(0, BigDecimal("1519.25").compareTo(state.worth))
        assertEquals(BigDecimal("1.2833"), state.deviation?.setScale(4, RoundingMode.HALF_UP))
        assertTrue(state.chart is ChartUiState.Ready)
    }

    @Test
    fun `chart has no purchase markers and no average line`() {
        val viewModel = fakes.createViewModel()

        fakes.getHistory.calls.single().respond("3.0", "3.1", "3.2")

        val model = (viewModel.state.value.chart as ChartUiState.Ready).model
        assertTrue(model.markers.isEmpty())
        assertNull(model.averageValue)
    }

    @Test
    fun `no balance means no worth`() {
        val viewModel = fakes.createViewModel()

        fakes.getRate.calls.single().respond("3.0385")

        assertNull(viewModel.state.value.balance)
        assertNull(viewModel.state.value.worth)
    }

    @Test
    fun `switching currency cancels the stale rate and history`() {
        val viewModel = fakes.createViewModel()
        val staleRate = fakes.getRate.calls.single()
        val staleHistory = fakes.getHistory.calls.single()

        viewModel.onAction(CurrencyAction.SelectCurrency(CurrencyCode.EUR))

        assertTrue(staleRate.cancelled)
        assertTrue(staleHistory.cancelled)
        assertEquals(CurrencyCode.EUR, fakes.getRate.calls.last().currency)
        assertEquals(CurrencyCode.EUR, fakes.getHistory.calls.last().currency)
        assertEquals(RateUiState.Loading, viewModel.state.value.rate)
        assertEquals(ChartUiState.Loading, viewModel.state.value.chart)
    }

    @Test
    fun `switching currency shows the balance of the new currency`() {
        fakes.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("500"), CurrencyCode.EUR to BigDecimal("20"))
        val viewModel = fakes.createViewModel()

        viewModel.onAction(CurrencyAction.SelectCurrency(CurrencyCode.EUR))

        assertEquals(BigDecimal("20"), viewModel.state.value.balance)
    }

    @Test
    fun `selecting the shown currency again requests nothing`() {
        val viewModel = fakes.createViewModel()

        viewModel.onAction(CurrencyAction.SelectCurrency(CurrencyCode.USD))

        assertEquals(1, fakes.getRate.calls.size)
        assertEquals(1, fakes.getHistory.calls.size)
    }

    @Test
    fun `switching period reloads only the history`() {
        val viewModel = fakes.createViewModel()
        fakes.getRate.calls.single().respond("3.0385")
        val staleHistory = fakes.getHistory.calls.single()

        viewModel.onAction(CurrencyAction.SelectPeriod(HistoryPeriod.MONTH))

        assertTrue(staleHistory.cancelled)
        assertEquals(HistoryPeriod.MONTH, fakes.getHistory.calls.last().period)
        assertEquals(1, fakes.getRate.calls.size)
        assertEquals(HistoryPeriod.MONTH, viewModel.state.value.period)
    }

    @Test
    fun `currency and period survive a recreated view model`() {
        val handle = currencyHandle(CurrencyCode.USD)
        val first = fakes.createViewModel(handle)
        first.onAction(CurrencyAction.SelectCurrency(CurrencyCode.EUR))
        first.onAction(CurrencyAction.SelectPeriod(HistoryPeriod.ALL))

        val recreated = fakes.createViewModel(handle)

        assertEquals(CurrencyCode.EUR, recreated.state.value.selected)
        assertEquals(HistoryPeriod.ALL, recreated.state.value.period)
    }

    @Test
    fun `rate error is shown and retry asks again`() {
        val viewModel = fakes.createViewModel()

        fakes.getRate.calls.single().fail(DomainError.Network)
        assertEquals(RateUiState.Error(DomainError.Network), viewModel.state.value.rate)

        viewModel.onAction(CurrencyAction.RetryRate)
        assertEquals(2, fakes.getRate.calls.size)
        assertEquals(RateUiState.Loading, viewModel.state.value.rate)
        assertEquals(1, fakes.getHistory.calls.size)
    }

    @Test
    fun `history error is shown and retry asks again`() {
        val viewModel = fakes.createViewModel()

        fakes.getHistory.calls.single().fail(DomainError.Server)
        assertEquals(ChartUiState.Error(DomainError.Server), viewModel.state.value.chart)

        viewModel.onAction(CurrencyAction.RetryHistory)
        assertEquals(2, fakes.getHistory.calls.size)
        assertEquals(ChartUiState.Loading, viewModel.state.value.chart)
        assertEquals(1, fakes.getRate.calls.size)
    }

    @Test
    fun `empty history shows an empty chart`() {
        val viewModel = fakes.createViewModel()

        fakes.getHistory.calls.single().respond()

        assertEquals(ChartUiState.Empty, viewModel.state.value.chart)
    }

    @Test
    fun `shows the average rate of the period, even before the rate of today`() {
        val viewModel = fakes.createViewModel()

        fakes.getHistory.calls.single().respond("3.0", "3.2", "3.1")

        assertEquals(0, BigDecimal("3.1").compareTo(viewModel.state.value.average))
    }

    @Test
    fun `average of the old period is not shown under a new one`() {
        val viewModel = fakes.createViewModel()
        fakes.getHistory.calls.single().respond("3.0", "3.2")

        viewModel.onAction(CurrencyAction.SelectPeriod(HistoryPeriod.MONTH))

        assertNull(viewModel.state.value.average)
    }

    @Test
    fun `deviation is unknown when the history failed`() {
        val viewModel = fakes.createViewModel()

        fakes.getRate.calls.single().respond("3.0385")
        fakes.getHistory.calls.single().fail(DomainError.Network)

        assertNull(viewModel.state.value.deviation)
    }

    @Test
    fun `deviation is unknown until the history of the new period arrives`() {
        val viewModel = fakes.createViewModel()
        fakes.getRate.calls.single().respond("3.0385")
        fakes.getHistory.calls.single().respond("3.0")

        viewModel.onAction(CurrencyAction.SelectPeriod(HistoryPeriod.MONTH))

        assertNull(viewModel.state.value.deviation)
    }

    @Test
    fun `balance sheet opens and closes`() {
        val viewModel = fakes.createViewModel()

        viewModel.onAction(CurrencyAction.OpenBalanceSheet)
        assertTrue(viewModel.state.value.isBalanceSheetOpen)

        viewModel.onAction(CurrencyAction.CloseBalanceSheet)
        assertFalse(viewModel.state.value.isBalanceSheetOpen)
    }

    @Test
    fun `valid balance is saved for the shown currency and the sheet closes`() {
        val viewModel = fakes.createViewModel(currencyHandle(CurrencyCode.EUR))
        viewModel.onAction(CurrencyAction.OpenBalanceSheet)

        viewModel.onAction(CurrencyAction.SaveBalance("500,5"))

        assertEquals(listOf(SavedBalance(CurrencyCode.EUR, BigDecimal("500.5"))), fakes.saveBalance.saved)
        assertFalse(viewModel.state.value.isBalanceSheetOpen)
        assertEquals(BigDecimal("500.5"), viewModel.state.value.balance)
    }

    @Test
    fun `invalid balance is not saved and the sheet stays open`() {
        val viewModel = fakes.createViewModel()
        viewModel.onAction(CurrencyAction.OpenBalanceSheet)

        listOf("0", "-5", "abc", "1 000", "1e5").forEach { viewModel.onAction(CurrencyAction.SaveBalance(it)) }

        assertTrue(fakes.saveBalance.saved.isEmpty())
        assertTrue(viewModel.state.value.isBalanceSheetOpen)
    }

    @Test
    fun `empty input clears the balance`() {
        fakes.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("500"))
        val viewModel = fakes.createViewModel()

        viewModel.onAction(CurrencyAction.SaveBalance("  "))

        assertEquals(listOf(SavedBalance(CurrencyCode.USD, null)), fakes.saveBalance.saved)
        assertNull(viewModel.state.value.balance)
    }

    @Test
    fun `failed save shows an error`() = runTest {
        val viewModel = fakes.createViewModel()
        fakes.saveBalance.failure = DomainError.Storage

        viewModel.events.test {
            viewModel.onAction(CurrencyAction.SaveBalance("10"))
            assertEquals(CurrencyEvent.ShowError(DomainError.Storage), awaitItem())
        }
    }

    // An empty sheet saved before the stored balance arrives would silently delete that balance.
    @Test
    fun `balance sheet does not open before the balance of the shown currency is read`() {
        fakes.observeBalance.balances.value = mapOf(CurrencyCode.EUR to BigDecimal("20"))
        fakes.observeBalance.unread.value = setOf(CurrencyCode.EUR)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(CurrencyAction.SelectCurrency(CurrencyCode.EUR))

        viewModel.onAction(CurrencyAction.OpenBalanceSheet)
        assertFalse(viewModel.state.value.isBalanceSheetOpen)

        fakes.observeBalance.unread.value = emptySet()
        viewModel.onAction(CurrencyAction.OpenBalanceSheet)
        assertTrue(viewModel.state.value.isBalanceSheetOpen)
        assertEquals(BigDecimal("20"), viewModel.state.value.balance)
    }

    // Adding to the balance

    @Test
    fun `add sheet adds the amount to the balance`() {
        fakes.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("1000"))
        val viewModel = fakes.createViewModel()

        viewModel.onAction(CurrencyAction.OpenAddSheet)
        assertEquals(BalanceSheetMode.ADD, viewModel.state.value.balanceSheet)
        viewModel.onAction(CurrencyAction.SaveBalance("200,5"))

        assertEquals(listOf(SavedBalance(CurrencyCode.USD, BigDecimal("1200.5"))), fakes.saveBalance.saved)
        assertFalse(viewModel.state.value.isBalanceSheetOpen)
        assertEquals(0, BigDecimal("1200.5").compareTo(viewModel.state.value.balance))
    }

    @Test
    fun `adding without a balance sets it`() {
        val viewModel = fakes.createViewModel(currencyHandle(CurrencyCode.EUR))

        viewModel.onAction(CurrencyAction.OpenAddSheet)
        viewModel.onAction(CurrencyAction.SaveBalance("300"))

        assertEquals(listOf(SavedBalance(CurrencyCode.EUR, BigDecimal("300"))), fakes.saveBalance.saved)
    }

    // Empty means "remove" only when the whole amount is edited; adding nothing changes nothing.
    @Test
    fun `adding nothing or an invalid amount saves nothing and keeps the sheet`() {
        fakes.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("500"))
        val viewModel = fakes.createViewModel()
        viewModel.onAction(CurrencyAction.OpenAddSheet)

        listOf("", "  ", "0", "-5", "abc").forEach { viewModel.onAction(CurrencyAction.SaveBalance(it)) }

        assertTrue(fakes.saveBalance.saved.isEmpty())
        assertEquals(BalanceSheetMode.ADD, viewModel.state.value.balanceSheet)
    }

    @Test
    fun `editing the amount opens the sheet that replaces it`() {
        val viewModel = fakes.createViewModel()

        viewModel.onAction(CurrencyAction.OpenBalanceSheet)

        assertEquals(BalanceSheetMode.EDIT, viewModel.state.value.balanceSheet)
    }

    // Adding to a balance not read yet would add to nothing and lose the stored amount.
    @Test
    fun `add sheet does not open before the balance of the shown currency is read`() {
        fakes.observeBalance.balances.value = mapOf(CurrencyCode.USD to BigDecimal("20"))
        fakes.observeBalance.unread.value = setOf(CurrencyCode.USD)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(CurrencyAction.OpenAddSheet)
        assertFalse(viewModel.state.value.isBalanceSheetOpen)

        fakes.observeBalance.unread.value = emptySet()
        viewModel.onAction(CurrencyAction.OpenAddSheet)
        viewModel.onAction(CurrencyAction.SaveBalance("5"))
        assertEquals(listOf(SavedBalance(CurrencyCode.USD, BigDecimal("25"))), fakes.saveBalance.saved)
    }

    @Test
    fun `rate and history are asked again when the screen is shown on a new day`() {
        val clock = MutableClock(fixedClock.instant())
        val fakes = FakeCurrencyUseCases(clock)
        val viewModel = fakes.createViewModel()
        fakes.getRate.calls.single().respond("3.0385")
        fakes.getHistory.calls.single().respond("3.0", "3.1")

        clock.instant = clock.instant.plus(Duration.ofDays(1))
        viewModel.onAction(CurrencyAction.ScreenShown)

        assertEquals(2, fakes.getRate.calls.size)
        assertEquals(2, fakes.getHistory.calls.size)
    }

    @Test
    fun `screen shown again on the same day asks for nothing`() {
        val viewModel = fakes.createViewModel()
        fakes.getRate.calls.single().respond("3.0385")
        fakes.getHistory.calls.single().respond("3.0", "3.1")

        viewModel.onAction(CurrencyAction.ScreenShown)

        assertEquals(1, fakes.getRate.calls.size)
        assertEquals(1, fakes.getHistory.calls.size)
    }
}
