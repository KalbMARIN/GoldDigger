package com.practicum.golddigger.presentation.viewmodel

import app.cash.turbine.test
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.portfolio.RateSource
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.presentation.format.toUtcMillis
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.model.GoldEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class GoldViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `add sheet opens and closes on actions`() = runTest {
        val viewModel = FakeUseCases().createViewModel()

        viewModel.state
            .map { it.addSheet.isSheetVisible }
            .distinctUntilChanged()
            .test {
                assertFalse(awaitItem())

                viewModel.onAction(GoldAction.OpenAddSheet)
                assertTrue(awaitItem())

                viewModel.onAction(GoldAction.CloseAddSheet)
                assertFalse(awaitItem())
            }
    }

    @Test
    fun `failed market price request stops loading`() = runTest {
        val fakes = FakeUseCases().apply { refreshMarketRate.failure = DomainError.Network }

        val viewModel = fakes.createViewModel()

        assertFalse(viewModel.state.value.isPriceLoading)
    }

    @Test
    fun `bank price from storage reaches state as number`() = runTest {
        val fakes = FakeUseCases()
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("10000000"))

        val viewModel = fakes.createViewModel()

        assertEquals(BigDecimal("10000000"), viewModel.state.value.bankRate)
    }

    @Test
    fun `save bank price parses comma and closes dialog`() = runTest {
        val fakes = FakeUseCases()
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.OpenPriceDialog)

        viewModel.onAction(GoldAction.SaveBankPrice("12,5"))

        assertEquals(listOf(MetalType.GOLD to BigDecimal("12.5")), fakes.saveBankRate.saved)
        assertEquals(BigDecimal("12.5"), viewModel.state.value.bankRate)
        assertFalse(viewModel.state.value.isPriceDialogOpen)
    }

    @Test
    fun `empty bank price clears saved rate`() = runTest {
        val fakes = FakeUseCases()
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("250"))
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.SaveBankPrice(" "))

        assertEquals(listOf(MetalType.GOLD to null), fakes.saveBankRate.saved)
        assertNull(viewModel.state.value.bankRate)
    }

    @Test
    fun `invalid bank price is not saved and dialog stays open`() = runTest {
        val fakes = FakeUseCases()
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.OpenPriceDialog)

        viewModel.onAction(GoldAction.SaveBankPrice("12,5,1"))
        viewModel.onAction(GoldAction.SaveBankPrice("-3"))
        viewModel.onAction(GoldAction.SaveBankPrice("1e5"))
        viewModel.onAction(GoldAction.SaveBankPrice("Infinity"))
        viewModel.onAction(GoldAction.SaveBankPrice("12f"))

        assertTrue(fakes.saveBankRate.saved.isEmpty())
        assertTrue(viewModel.state.value.isPriceDialogOpen)
    }

    @Test
    fun `bank price is saved for selected metal`() = runTest {
        val fakes = FakeUseCases()
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

        viewModel.onAction(GoldAction.SaveBankPrice("3.1"))

        assertEquals(listOf(MetalType.SILVER to BigDecimal("3.1")), fakes.saveBankRate.saved)
        assertEquals(BigDecimal("3.1"), viewModel.state.value.bankRate)
    }

    @Test
    fun `failed bank price save shows storage error`() = runTest {
        val fakes = FakeUseCases().apply { saveBankRate.failure = DomainError.Storage }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.SaveBankPrice("12.5"))

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
    }

    @Test
    fun `double save inserts purchase once`() = runTest {
        val fakes = FakeUseCases().apply { addPurchase.gate = CompletableDeferred() }
        val viewModel = fakes.createViewModel()
        viewModel.fillAddSheet(weight = "10", price = "250,5")

        viewModel.onAction(GoldAction.SavePurchase)
        viewModel.onAction(GoldAction.SavePurchase)
        fakes.addPurchase.gate?.complete(Unit)

        assertEquals(
            listOf(AddedPurchase(MetalType.GOLD, BigDecimal("10"), BigDecimal("250.5"), TODAY)),
            fakes.addPurchase.added,
        )
        val sheet = viewModel.state.value.addSheet
        assertFalse(sheet.isSheetVisible)
        assertFalse(sheet.isSaving)
        assertEquals("", sheet.weight)
        assertEquals("", sheet.price)
        assertEquals(TODAY, sheet.date)
    }

    @Test
    fun `save button disabled while saving`() = runTest {
        val fakes = FakeUseCases().apply { addPurchase.gate = CompletableDeferred() }
        val viewModel = fakes.createViewModel()
        viewModel.fillAddSheet(weight = "10", price = "250")

        viewModel.onAction(GoldAction.SavePurchase)

        assertTrue(viewModel.state.value.addSheet.isSaving)
        assertFalse(viewModel.state.value.addSheet.canSave)
    }

    @Test
    fun `failed insert keeps form and allows retry`() = runTest {
        val fakes = FakeUseCases().apply { addPurchase.failure = DomainError.Storage }
        val viewModel = fakes.createViewModel()
        viewModel.fillAddSheet(weight = "10", price = "250")

        viewModel.onAction(GoldAction.SavePurchase)

        val sheet = viewModel.state.value.addSheet
        assertTrue(sheet.isSheetVisible)
        assertEquals("10", sheet.weight)
        assertTrue(sheet.canSave)
    }

    @Test
    fun `failed insert shows storage error and keeps form`() = runTest {
        val fakes = FakeUseCases().apply { addPurchase.failure = DomainError.Storage }
        val viewModel = fakes.createViewModel()
        viewModel.fillAddSheet(weight = "10", price = "250")

        viewModel.events.test {
            viewModel.onAction(GoldAction.SavePurchase)

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
        val sheet = viewModel.state.value.addSheet
        assertTrue(sheet.isSheetVisible)
        assertEquals("250", sheet.price)
        assertFalse(sheet.isSaving)
    }

    @Test
    fun `price of previous metal is cleared on metal switch`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().respond("200.0")

        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

        assertNull(viewModel.state.value.nbrbRate)
    }

    @Test
    fun `selecting current metal keeps loaded price`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        fakes.refreshMarketRate.calls.single().respond("200.0")

        viewModel.onAction(GoldAction.SelectMetal(MetalType.GOLD))

        assertEquals(BigDecimal("200.0"), viewModel.state.value.nbrbRate)
        assertEquals(1, fakes.refreshMarketRate.calls.size)
    }

    @Test
    fun `price loading stays on until latest request finishes`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
        val (goldCall, silverCall) = fakes.refreshMarketRate.calls

        goldCall.respond("200.0")
        assertTrue(viewModel.state.value.isPriceLoading)

        silverCall.respond("3.0")
        assertFalse(viewModel.state.value.isPriceLoading)
        assertEquals(BigDecimal("3.0"), viewModel.state.value.nbrbRate)
    }

    @Test
    fun `manual refresh cancels previous request`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.RefreshPrices)

        val (initialCall, refreshCall) = fakes.refreshMarketRate.calls
        assertTrue(initialCall.cancelled)
        assertFalse(refreshCall.cancelled)
    }

    @Test
    fun `successful refresh opens price dialog after load`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.RefreshPrices)
        assertFalse(viewModel.state.value.isPriceDialogOpen)

        fakes.refreshMarketRate.calls.last().respond("210.0")
        assertTrue(viewModel.state.value.isPriceDialogOpen)
        assertEquals(BigDecimal("210.0"), viewModel.state.value.nbrbRate)
    }

    @Test
    fun `failed refresh does not open price dialog`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.RefreshPrices)
            fakes.refreshMarketRate.calls.last().fail(DomainError.Network)

            assertEquals(GoldEvent.ShowError(DomainError.Network), awaitItem())
        }
        assertFalse(viewModel.state.value.isPriceDialogOpen)
        assertFalse(viewModel.state.value.isPriceLoading)
    }

    @Test
    fun `failed refresh shows network error`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            fakes.refreshMarketRate.calls.single().fail(DomainError.Network)

            assertEquals(GoldEvent.ShowError(DomainError.Network), awaitItem())
        }
        assertFalse(viewModel.state.value.isPriceLoading)
        assertNull(viewModel.state.value.nbrbRate)
    }

    @Test
    fun `cancelled refresh does not show error`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.RefreshPrices)
            viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
            fakes.refreshMarketRate.calls.last().respond("3.0")

            expectNoEvents()
        }
        assertTrue(fakes.refreshMarketRate.calls.dropLast(1).all { it.cancelled })
    }

    @Test
    fun `stale history of previous metal is ignored`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
        val (silverCalls, goldCalls) = fakes.getPriceHistory.calls
            .partition { it.metal == MetalType.SILVER }
        silverCalls.forEach { it.respond("3.0", "3.1") }
        goldCalls.forEach { it.respond("200.0", "201.0") }

        val chart = viewModel.state.value.chart as ChartUiState.Ready
        assertTrue(chart.model.yTicks.all { it.value < 10.0 })
        assertTrue(goldCalls.isNotEmpty())
        assertTrue(goldCalls.all { it.cancelled })
    }

    @Test
    fun `history reloads when first purchase date changes in graph view`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        val older = LocalDate.of(2026, 10, 1)
        fakes.source.purchases.getValue(MetalType.GOLD).value =
            listOf(goldPurchase(weight = "10", price = "200", date = older))

        val calls = fakes.getPriceHistory.calls
        assertEquals(listOf(null, older), calls.map { it.firstPurchaseDate })
        assertTrue(calls.first().cancelled)
        assertEquals(ChartUiState.Loading, viewModel.state.value.chart)
    }

    @Test
    fun `picked date is saved as that day`() = runTest {
        val fakes = FakeUseCases()
        val viewModel = fakes.createViewModel()
        val day = LocalDate.of(2024, 3, 1)
        viewModel.fillAddSheet(weight = "10", price = "250")

        viewModel.onAction(GoldAction.OnDateSelected(day.toUtcMillis()))
        viewModel.onAction(GoldAction.SavePurchase)

        assertEquals(day, fakes.addPurchase.added.single().date)
    }

    @Test
    fun `future date is ignored`() = runTest {
        val viewModel = FakeUseCases().createViewModel()
        val before = viewModel.state.value.addSheet.date

        viewModel.onAction(GoldAction.OnDateSelected(TODAY.plusDays(1).toUtcMillis()))

        assertEquals(TODAY, before)
        assertEquals(before, viewModel.state.value.addSheet.date)
    }

    @Test
    fun `market price is refreshed for selected metal on start`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)

        val viewModel = fakes.createViewModel()

        assertEquals(listOf(MetalType.GOLD), fakes.refreshMarketRate.calls.map { it.metal })
        assertTrue(viewModel.state.value.isPriceLoading)
    }

    @Test
    fun `summary values portfolio by bank rate before nbrb`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(goldPurchase(weight = "10", price = "200"))
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("250"))
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("210.0")

        val summary = viewModel.state.value.summary
        assertEquals(RateSource.BANK_BUYBACK, summary.rateSource)
        assertEquals(0, BigDecimal("2500").compareTo(summary.currentWorth))
    }

    @Test
    fun `summary falls back to nbrb rate`() = runTest {
        val fakes = FakeUseCases(holdRequests = true)
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(goldPurchase(weight = "10", price = "200"))
        val viewModel = fakes.createViewModel()

        fakes.refreshMarketRate.calls.single().respond("210.0")

        val summary = viewModel.state.value.summary
        assertEquals(RateSource.NBRB, summary.rateSource)
        assertEquals(0, BigDecimal("2100").compareTo(summary.currentWorth))
    }

    @Test
    fun `summary without any rate has no worth`() = runTest {
        val fakes = FakeUseCases()
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(goldPurchase(weight = "10", price = "200"))
        val viewModel = fakes.createViewModel()

        val summary = viewModel.state.value.summary
        assertNull(summary.currentWorth)
        assertEquals(0, BigDecimal("2000").compareTo(summary.totalInvested))
    }

    @Test
    fun `purchases of selected metal reach state`() = runTest {
        val fakes = FakeUseCases()
        val older = goldPurchase(weight = "1", price = "200", date = LocalDate.of(2026, 1, 10), id = 1)
        val newer = goldPurchase(weight = "2", price = "210", date = LocalDate.of(2026, 2, 10), id = 2)
        val silver = Purchase(
            id = 3,
            metal = MetalType.SILVER,
            weightGrams = BigDecimal("100"),
            pricePerGram = BigDecimal("3"),
            date = LocalDate.of(2026, 3, 1),
        )
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(older, newer)
        fakes.source.purchases.getValue(MetalType.SILVER).value = listOf(silver)
        val viewModel = fakes.createViewModel()

        assertEquals(listOf(newer, older), viewModel.state.value.purchases)

        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

        assertEquals(listOf(silver), viewModel.state.value.purchases)
    }

    @Test
    fun `metal switch keeps purchases of the shown metal on screen`() = runTest {
        val fakes = FakeUseCases().apply { source.purchasesLoadDelayMillis = 50 }
        val gold = goldPurchase(weight = "10", price = "200")
        val silver = Purchase(
            id = 2,
            metal = MetalType.SILVER,
            weightGrams = BigDecimal("100"),
            pricePerGram = BigDecimal("3"),
            date = LocalDate.of(2026, 3, 1),
        )
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(gold)
        fakes.source.purchases.getValue(MetalType.SILVER).value = listOf(silver)
        fakes.source.setBankRate(MetalType.GOLD, BigDecimal("250"))
        fakes.source.setBankRate(MetalType.SILVER, BigDecimal("4"))
        val viewModel = fakes.createViewModel()
        val seen = mutableListOf<GoldDiggerState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.toList(seen) }
        advanceUntilIdle()
        val loaded = seen.size - 1

        repeat(3) {
            viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
            advanceUntilIdle()
            viewModel.onAction(GoldAction.SelectMetal(MetalType.GOLD))
            advanceUntilIdle()
        }

        assertEquals(1, fakes.source.purchaseSubscriptions)
        val shown = seen.drop(loaded)
        assertEquals(listOf(MetalType.GOLD, MetalType.SILVER), shown.map { it.selectedMetal }.distinct())
        shown.forEach { state ->
            val expected = if (state.selectedMetal == MetalType.GOLD) gold else silver
            assertEquals(listOf(expected), state.purchases)
            assertEquals(0, expected.weightGrams.compareTo(state.summary.totalWeight))
            val expectedRate = if (state.selectedMetal == MetalType.GOLD) BigDecimal("250") else BigDecimal("4")
            assertEquals(expectedRate, state.bankRate)
        }
    }

    @Test
    fun `confirm delete removes purchase and closes dialog`() = runTest {
        val fakes = FakeUseCases()
        val purchase = goldPurchase(weight = "10", price = "200")
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(purchase)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.RequestDelete(purchase))
        assertEquals(purchase, viewModel.state.value.purchaseToDelete)
        assertTrue(viewModel.state.value.isDeleteDialogVisible)

        viewModel.onAction(GoldAction.ConfirmDelete)

        assertEquals(listOf(purchase), fakes.deletePurchase.deleted)
        assertTrue(viewModel.state.value.purchases.isEmpty())
        assertNull(viewModel.state.value.purchaseToDelete)
        assertFalse(viewModel.state.value.isDeleteDialogVisible)
    }

    @Test
    fun `failed delete shows error`() = runTest {
        val fakes = FakeUseCases().apply { deletePurchase.failure = DomainError.Storage }
        val purchase = goldPurchase(weight = "10", price = "200")
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(purchase)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.RequestDelete(purchase))

        viewModel.events.test {
            viewModel.onAction(GoldAction.ConfirmDelete)

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
        assertEquals(listOf(purchase), viewModel.state.value.purchases)
        assertFalse(viewModel.state.value.isDeleteDialogVisible)
    }

    @Test
    fun `failed history load shows no snackbar`() = runTest {
        val fakes = FakeUseCases().apply { getPriceHistory.failure = DomainError.Network }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))
            viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

            expectNoEvents()
        }
        assertEquals(2, fakes.getPriceHistory.calls.size)
        assertEquals(ChartUiState.Error(DomainError.Network), viewModel.state.value.chart)
    }

    @Test
    fun `refresh failing after cancellation shows no error`() = runTest {
        val fakes = FakeUseCases(holdRequests = true).apply { refreshMarketRate.failOnCancel = true }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

            expectNoEvents()
        }
        assertTrue(fakes.refreshMarketRate.calls.first().cancelled)
    }

    @Test
    fun `double confirm deletes once`() = runTest {
        val fakes = FakeUseCases().apply { deletePurchase.gate = CompletableDeferred() }
        val purchase = goldPurchase(weight = "10", price = "200")
        fakes.source.purchases.getValue(MetalType.GOLD).value = listOf(purchase)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.RequestDelete(purchase))

        viewModel.onAction(GoldAction.ConfirmDelete)
        viewModel.onAction(GoldAction.ConfirmDelete)
        fakes.deletePurchase.gate?.complete(Unit)

        assertEquals(listOf(purchase), fakes.deletePurchase.deleted)
        assertFalse(viewModel.state.value.isDeleteDialogVisible)
    }

    @Test
    fun `untouched add sheet opens with current date`() = runTest {
        val clock = MutableClock(fixedClock.instant())
        val viewModel = FakeUseCases(clock = clock).createViewModel()
        viewModel.onAction(GoldAction.OpenAddSheet)
        viewModel.onAction(GoldAction.CloseAddSheet)

        clock.instant = clock.instant.plus(Duration.ofDays(1))
        viewModel.onAction(GoldAction.OpenAddSheet)

        assertEquals(TODAY.plusDays(1), viewModel.state.value.addSheet.date)
    }

    @Test
    fun `filled add sheet keeps its date on reopen`() = runTest {
        val clock = MutableClock(fixedClock.instant())
        val viewModel = FakeUseCases(clock = clock).createViewModel()
        viewModel.onAction(GoldAction.OpenAddSheet)
        viewModel.onAction(GoldAction.OnWeightChanged("10"))
        viewModel.onAction(GoldAction.CloseAddSheet)

        clock.instant = clock.instant.plus(Duration.ofDays(1))
        viewModel.onAction(GoldAction.OpenAddSheet)

        assertEquals(TODAY, viewModel.state.value.addSheet.date)
        assertEquals("10", viewModel.state.value.addSheet.weight)
    }

    private fun goldPurchase(
        weight: String,
        price: String,
        date: LocalDate = LocalDate.of(2026, 1, 1),
        id: Int = 1,
    ) = Purchase(
        id = id,
        metal = MetalType.GOLD,
        weightGrams = BigDecimal(weight),
        pricePerGram = BigDecimal(price),
        date = date,
    )

    private fun GoldViewModel.fillAddSheet(weight: String, price: String) {
        onAction(GoldAction.OpenAddSheet)
        onAction(GoldAction.OnWeightChanged(weight))
        onAction(GoldAction.OnPriceChanged(price))
    }
}
