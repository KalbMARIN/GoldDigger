package com.practicum.golddigger.presentation.viewmodel

import app.cash.turbine.test
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.model.GoldAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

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

        assertFalse(viewModel.state.value.isLoading)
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

    private fun GoldViewModel.fillAddSheet(weight: String, price: String) {
        onAction(GoldAction.OpenAddSheet)
        onAction(GoldAction.OnWeightChanged(weight))
        onAction(GoldAction.OnPriceChanged(price))
    }
}
