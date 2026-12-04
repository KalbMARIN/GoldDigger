package com.practicum.golddigger.presentation.viewmodel

import app.cash.turbine.test
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.model.id
import com.practicum.golddigger.presentation.model.GoldAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.practicum.golddigger.presentation.format.toApiString
import com.practicum.golddigger.presentation.format.toUtcMillis
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.domain.portfolio.RateSource
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate

class GoldViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `add sheet opens and closes on actions`() = runTest {
        val viewModel = GoldViewModel(FakeGoldRepository())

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
        val repository = FakeGoldRepository(marketPricesError = IOException("No network"))

        val viewModel = GoldViewModel(repository)

        assertFalse(viewModel.state.value.isPriceLoading)
    }

    @Test
    fun `bank price from storage reaches state as number`() = runTest {
        val repository = FakeGoldRepository()
        repository.bankPrices.getValue(MetalType.GOLD).value = 10_000_000.0

        val viewModel = GoldViewModel(repository)

        assertEquals(10_000_000.0, viewModel.state.value.bankPrice, 0.0)
    }

    @Test
    fun `save bank price parses comma and closes dialog`() = runTest {
        val repository = FakeGoldRepository()
        val viewModel = GoldViewModel(repository)
        viewModel.onAction(GoldAction.OpenPriceDialog)

        viewModel.onAction(GoldAction.SaveBankPrice("12,5"))

        assertEquals(listOf(MetalType.GOLD to 12.5), repository.savedBankPrices)
        assertEquals(12.5, viewModel.state.value.bankPrice, 0.0)
        assertFalse(viewModel.state.value.isPriceDialogOpen)
    }

    @Test
    fun `empty bank price clears saved rate`() = runTest {
        val repository = FakeGoldRepository()
        repository.bankPrices.getValue(MetalType.GOLD).value = 250.0
        val viewModel = GoldViewModel(repository)

        viewModel.onAction(GoldAction.SaveBankPrice(" "))

        assertEquals(listOf(MetalType.GOLD to 0.0), repository.savedBankPrices)
        assertEquals(0.0, viewModel.state.value.bankPrice, 0.0)
    }

    @Test
    fun `invalid bank price is not saved and dialog stays open`() = runTest {
        val repository = FakeGoldRepository()
        val viewModel = GoldViewModel(repository)
        viewModel.onAction(GoldAction.OpenPriceDialog)

        viewModel.onAction(GoldAction.SaveBankPrice("12,5,1"))
        viewModel.onAction(GoldAction.SaveBankPrice("-3"))
        viewModel.onAction(GoldAction.SaveBankPrice("1e5"))
        viewModel.onAction(GoldAction.SaveBankPrice("Infinity"))
        viewModel.onAction(GoldAction.SaveBankPrice("12f"))

        assertTrue(repository.savedBankPrices.isEmpty())
        assertTrue(viewModel.state.value.isPriceDialogOpen)
    }

    @Test
    fun `bank price is saved for selected metal`() = runTest {
        val repository = FakeGoldRepository()
        val viewModel = GoldViewModel(repository)
        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

        viewModel.onAction(GoldAction.SaveBankPrice("3.1"))

        assertEquals(listOf(MetalType.SILVER to 3.1), repository.savedBankPrices)
        assertEquals(3.1, viewModel.state.value.bankPrice, 0.0)
    }

    @Test
    fun `double save inserts purchase once`() = runTest {
        val repository = FakeGoldRepository().apply { insertGate = CompletableDeferred() }
        val viewModel = GoldViewModel(repository)
        viewModel.fillAddSheet(weight = "10", price = "250,5")

        viewModel.onAction(GoldAction.SavePurchase)
        viewModel.onAction(GoldAction.SavePurchase)
        repository.insertGate?.complete(Unit)

        assertEquals(1, repository.insertedPurchases.size)
        val sheet = viewModel.state.value.addSheet
        assertFalse(sheet.isSheetVisible)
        assertFalse(sheet.isSaving)
        assertEquals("", sheet.weight)
        assertEquals("", sheet.price)
    }

    @Test
    fun `save button disabled while saving`() = runTest {
        val repository = FakeGoldRepository().apply { insertGate = CompletableDeferred() }
        val viewModel = GoldViewModel(repository)
        viewModel.fillAddSheet(weight = "10", price = "250")

        viewModel.onAction(GoldAction.SavePurchase)

        assertTrue(viewModel.state.value.addSheet.isSaving)
        assertFalse(viewModel.state.value.addSheet.canSave)
    }

    @Test
    fun `failed insert keeps form and allows retry`() = runTest {
        val repository = FakeGoldRepository().apply { insertError = IOException("Disk full") }
        val viewModel = GoldViewModel(repository)
        viewModel.fillAddSheet(weight = "10", price = "250")

        viewModel.onAction(GoldAction.SavePurchase)

        val sheet = viewModel.state.value.addSheet
        assertTrue(sheet.isSheetVisible)
        assertEquals("10", sheet.weight)
        assertTrue(sheet.canSave)
    }

    @Test
    fun `price of previous metal is cleared on metal switch`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        val viewModel = GoldViewModel(repository)
        repository.marketPriceCalls.single().respond(200.0)

        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

        assertNull(viewModel.state.value.nbrbPrice)
    }

    @Test
    fun `selecting current metal keeps loaded price`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        val viewModel = GoldViewModel(repository)
        repository.marketPriceCalls.single().respond(200.0)

        viewModel.onAction(GoldAction.SelectMetal(MetalType.GOLD))

        assertEquals(200.0, viewModel.state.value.nbrbPrice!!, 0.0)
    }

    @Test
    fun `price loading stays on until latest request finishes`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        val viewModel = GoldViewModel(repository)
        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
        val (goldCall, silverCall) = repository.marketPriceCalls

        goldCall.respond(200.0)
        assertTrue(viewModel.state.value.isPriceLoading)

        silverCall.respond(3.0)
        assertFalse(viewModel.state.value.isPriceLoading)
        assertEquals(3.0, viewModel.state.value.nbrbPrice!!, 0.0)
    }

    @Test
    fun `manual refresh cancels previous request`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        val viewModel = GoldViewModel(repository)

        viewModel.onAction(GoldAction.RefreshPrices)

        val (initialCall, refreshCall) = repository.marketPriceCalls
        assertTrue(initialCall.cancelled)
        assertFalse(refreshCall.cancelled)
    }

    @Test
    fun `refresh opens price dialog after load`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        val viewModel = GoldViewModel(repository)

        viewModel.onAction(GoldAction.RefreshPrices)
        assertFalse(viewModel.state.value.isPriceDialogOpen)

        repository.marketPriceCalls.last().respond(210.0)
        assertTrue(viewModel.state.value.isPriceDialogOpen)
        assertEquals(210.0, viewModel.state.value.nbrbPrice!!, 0.0)
    }

    @Test
    fun `stale history of previous metal is ignored`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        val viewModel = GoldViewModel(repository)
        viewModel.onAction(GoldAction.ChangeViewMode(isGraphView = true))

        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))
        val (silverCalls, goldCalls) = repository.marketPriceCalls
            .partition { it.metalId == MetalType.SILVER.id }
        silverCalls.forEach { it.respond(3.0, 3.1) }
        goldCalls.forEach { it.respond(200.0, 201.0) }

        val history = viewModel.state.value.marketHistory
        assertEquals(listOf(3.0, 3.1), history.map { it.value })
        assertTrue(goldCalls.all { it.cancelled })
    }

    @Test
    fun `picked date is stored as utc midnight of that day`() = runTest {
        val repository = FakeGoldRepository()
        val viewModel = GoldViewModel(repository)
        val day = LocalDate.of(2024, 3, 1)
        viewModel.fillAddSheet(weight = "10", price = "250")

        viewModel.onAction(GoldAction.OnDateSelected(day.toUtcMillis()))
        viewModel.onAction(GoldAction.SavePurchase)

        assertEquals(day.toUtcMillis(), repository.insertedPurchases.single().date)
    }

    @Test
    fun `future date is ignored`() = runTest {
        val viewModel = GoldViewModel(FakeGoldRepository())
        val before = viewModel.state.value.addSheet.date

        viewModel.onAction(GoldAction.OnDateSelected(LocalDate.now().plusDays(2).toUtcMillis()))

        assertEquals(before, viewModel.state.value.addSheet.date)
    }

    @Test
    fun `market price request uses iso dates`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)

        GoldViewModel(repository)

        val call = repository.marketPriceCalls.single()
        assertEquals(LocalDate.now().toApiString(), call.endDate)
        assertEquals(LocalDate.now().minusDays(5).toApiString(), call.startDate)
    }

    @Test
    fun `summary values portfolio by bank rate before nbrb`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        repository.purchases.value = listOf(goldPurchase(weight = 10.0, price = 200.0))
        repository.bankPrices.getValue(MetalType.GOLD).value = 250.0
        val viewModel = GoldViewModel(repository)

        repository.marketPriceCalls.single().respond(210.0)

        val summary = viewModel.state.value.summary
        assertEquals(RateSource.BANK_BUYBACK, summary.rateSource)
        assertEquals(0, BigDecimal("2500").compareTo(summary.currentWorth))
    }

    @Test
    fun `summary falls back to nbrb rate`() = runTest {
        val repository = FakeGoldRepository(holdMarketPrices = true)
        repository.purchases.value = listOf(goldPurchase(weight = 10.0, price = 200.0))
        val viewModel = GoldViewModel(repository)

        repository.marketPriceCalls.single().respond(210.0)

        val summary = viewModel.state.value.summary
        assertEquals(RateSource.NBRB, summary.rateSource)
        assertEquals(0, BigDecimal("2100").compareTo(summary.currentWorth))
    }

    @Test
    fun `summary without any rate has no worth`() = runTest {
        val repository = FakeGoldRepository()
        repository.purchases.value = listOf(goldPurchase(weight = 10.0, price = 200.0))
        val viewModel = GoldViewModel(repository)

        val summary = viewModel.state.value.summary
        assertNull(summary.currentWorth)
        assertEquals(0, BigDecimal("2000").compareTo(summary.totalInvested))
    }

    private fun goldPurchase(weight: Double, price: Double) = GoldPurchaseEntity(
        weight = weight,
        priceAtBuy = price,
        date = 0L,
        metalType = MetalType.GOLD.name,
    )

    private fun GoldViewModel.fillAddSheet(weight: String, price: String) {
        onAction(GoldAction.OpenAddSheet)
        onAction(GoldAction.OnWeightChanged(weight))
        onAction(GoldAction.OnPriceChanged(price))
    }
}
