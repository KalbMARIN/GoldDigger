package com.practicum.golddigger.presentation.viewmodel

import app.cash.turbine.test
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.presentation.model.AddGoldState
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class GoldViewModelEditTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val gold = Purchase(
        id = 5,
        metal = MetalType.GOLD,
        weightGrams = BigDecimal("1.5"),
        pricePerGram = BigDecimal("200.50"),
        date = LocalDate.of(2026, 3, 10),
        note = "bar",
    )

    private val otherGold = gold.copy(id = 6, weightGrams = BigDecimal("2"), date = LocalDate.of(2026, 4, 1))

    private fun fakesWith(vararg purchases: Purchase) = FakeUseCases().apply {
        purchases.groupBy { it.metal }.forEach { (metal, list) -> source.purchases.getValue(metal).value = list }
    }

    @Test
    fun `delete removes purchase and offers undo`() = runTest {
        val fakes = fakesWith(gold)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.DeletePurchase(gold))

        assertEquals(gold, viewModel.state.value.pendingUndo)
        assertEquals(listOf(gold), fakes.deletePurchase.deleted)
        assertTrue(viewModel.state.value.purchases.isEmpty())
    }

    @Test
    fun `undo restores the same purchase`() = runTest {
        val fakes = fakesWith(gold)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.DeletePurchase(gold))

        viewModel.onAction(GoldAction.UndoDelete(gold))

        assertEquals(listOf(gold), fakes.restorePurchase.restored)
        assertEquals(listOf(gold), viewModel.state.value.purchases)
        assertNull(viewModel.state.value.pendingUndo)
    }

    @Test
    fun `dismissed undo keeps the purchase deleted`() = runTest {
        val fakes = fakesWith(gold)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.DeletePurchase(gold))

        viewModel.onAction(GoldAction.DismissUndo(gold))

        assertNull(viewModel.state.value.pendingUndo)
        assertTrue(fakes.restorePurchase.restored.isEmpty())
        assertTrue(viewModel.state.value.purchases.isEmpty())
    }

    @Test
    fun `an error while undo is offered keeps the undo`() = runTest {
        val fakes = fakesWith(gold).apply { refreshMarketRate.failure = DomainError.Network }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.DeletePurchase(gold))

        viewModel.events.test {
            viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

            assertEquals(GoldEvent.ShowError(DomainError.Network), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(gold, viewModel.state.value.pendingUndo)
    }

    @Test
    fun `dismissing an older undo keeps the newer one`() = runTest {
        val viewModel = fakesWith(gold, otherGold).createViewModel()
        viewModel.onAction(GoldAction.DeletePurchase(gold))
        viewModel.onAction(GoldAction.DeletePurchase(otherGold))

        viewModel.onAction(GoldAction.DismissUndo(gold))

        assertEquals(otherGold, viewModel.state.value.pendingUndo)
    }

    @Test
    fun `undo after metal switch restores purchase of the previous metal`() = runTest {
        val fakes = fakesWith(gold)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.DeletePurchase(gold))
        viewModel.onAction(GoldAction.SelectMetal(MetalType.SILVER))

        viewModel.onAction(GoldAction.UndoDelete(gold))

        assertTrue(viewModel.state.value.purchases.isEmpty())
        viewModel.onAction(GoldAction.SelectMetal(MetalType.GOLD))
        assertEquals(listOf(gold), viewModel.state.value.purchases)
    }

    @Test
    fun `each delete carries its own purchase for undo`() = runTest {
        val fakes = fakesWith(gold, otherGold)
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.DeletePurchase(gold))
        viewModel.onAction(GoldAction.DeletePurchase(otherGold))
        assertEquals(otherGold, viewModel.state.value.pendingUndo)

        viewModel.onAction(GoldAction.UndoDelete(gold))

        assertEquals(listOf(gold), viewModel.state.value.purchases)
    }

    @Test
    fun `failed delete shows error and offers no undo`() = runTest {
        val fakes = fakesWith(gold).apply { deletePurchase.failure = DomainError.Storage }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.DeletePurchase(gold))

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
        assertNull(viewModel.state.value.pendingUndo)
        assertEquals(listOf(gold), viewModel.state.value.purchases)
    }

    @Test
    fun `failed undo shows error`() = runTest {
        val fakes = fakesWith(gold).apply { restorePurchase.failure = DomainError.Storage }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.DeletePurchase(gold))

        viewModel.events.test {
            viewModel.onAction(GoldAction.UndoDelete(gold))

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
    }

    @Test
    fun `edit opens sheet filled with the purchase`() = runTest {
        val viewModel = fakesWith(gold).createViewModel()

        viewModel.onAction(GoldAction.EditPurchase(gold))

        val sheet = viewModel.state.value.addSheet
        assertTrue(sheet.isSheetVisible)
        assertTrue(sheet.isEditing)
        assertEquals("1.5", sheet.weight)
        assertEquals("200.5", sheet.price)
        assertEquals(gold.date, sheet.date)
    }

    @Test
    fun `saving an edit updates the purchase keeping id metal and note`() = runTest {
        val fakes = fakesWith(gold)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.EditPurchase(gold))
        viewModel.onAction(GoldAction.OnWeightChanged("2,25"))
        viewModel.onAction(GoldAction.OnPriceChanged("210"))

        viewModel.onAction(GoldAction.SavePurchase)

        val expected = gold.copy(weightGrams = BigDecimal("2.25"), pricePerGram = BigDecimal("210"))
        assertEquals(listOf(expected), fakes.updatePurchase.updated)
        assertTrue(fakes.addPurchase.added.isEmpty())
        assertFalse(viewModel.state.value.addSheet.isSheetVisible)
        assertFalse(viewModel.state.value.addSheet.isEditing)
        assertEquals(listOf(expected), viewModel.state.value.purchases)
    }

    @Test
    fun `failed edit keeps sheet open and shows error`() = runTest {
        val fakes = fakesWith(gold).apply { updatePurchase.failure = DomainError.Storage }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.EditPurchase(gold))

        viewModel.events.test {
            viewModel.onAction(GoldAction.SavePurchase)

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
        val sheet = viewModel.state.value.addSheet
        assertTrue(sheet.isSheetVisible)
        assertTrue(sheet.isEditing)
        assertTrue(sheet.canSave)
    }

    @Test
    fun `invalid edit is not saved`() = runTest {
        val fakes = fakesWith(gold)
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.EditPurchase(gold))
        viewModel.onAction(GoldAction.OnWeightChanged("0"))

        viewModel.onAction(GoldAction.SavePurchase)

        assertTrue(fakes.updatePurchase.updated.isEmpty())
        assertTrue(viewModel.state.value.addSheet.isSheetVisible)
    }

    @Test
    fun `closing an edit leaves an empty form for the next purchase`() = runTest {
        val viewModel = fakesWith(gold).createViewModel()
        viewModel.onAction(GoldAction.EditPurchase(gold))
        viewModel.onAction(GoldAction.CloseAddSheet)

        viewModel.onAction(GoldAction.OpenAddSheet)

        val sheet = viewModel.state.value.addSheet
        assertFalse(sheet.isEditing)
        assertNull(sheet.editing)
        assertEquals("", sheet.weight)
        assertEquals("", sheet.price)
        assertEquals(TODAY, sheet.date)
    }

    @Test
    fun `closing an edit brings back the unsaved new purchase`() = runTest {
        val viewModel = fakesWith(gold).createViewModel()
        viewModel.typeDraftAndHide()
        viewModel.onAction(GoldAction.EditPurchase(gold))
        viewModel.onAction(GoldAction.CloseAddSheet)

        viewModel.onAction(GoldAction.OpenAddSheet)

        viewModel.state.value.addSheet.assertDraft()
    }

    @Test
    fun `saving an edit brings back the unsaved new purchase`() = runTest {
        val viewModel = fakesWith(gold).createViewModel()
        viewModel.typeDraftAndHide()
        viewModel.onAction(GoldAction.EditPurchase(gold))
        viewModel.onAction(GoldAction.SavePurchase)

        viewModel.onAction(GoldAction.OpenAddSheet)

        viewModel.state.value.addSheet.assertDraft()
    }

    private fun GoldViewModel.typeDraftAndHide() {
        onAction(GoldAction.OpenAddSheet)
        onAction(GoldAction.OnWeightChanged("3"))
        onAction(GoldAction.OnPriceChanged("150"))
        onAction(GoldAction.CloseAddSheet)
    }

    private fun AddGoldState.assertDraft() {
        assertTrue(isSheetVisible)
        assertFalse(isEditing)
        assertEquals("3", weight)
        assertEquals("150", price)
        assertEquals(TODAY, date)
    }
}
