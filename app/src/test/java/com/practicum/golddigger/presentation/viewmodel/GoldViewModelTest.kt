package com.practicum.golddigger.presentation.viewmodel

import app.cash.turbine.test
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbPriceResponse
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.GoldRepository
import com.practicum.golddigger.presentation.model.GoldAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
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
}

private class FakeGoldRepository(
    private val marketPricesError: Exception? = null,
) : GoldRepository {

    override fun getAllPurchases(): Flow<List<GoldPurchaseEntity>> = flowOf(emptyList())

    override suspend fun insertPurchase(purchase: GoldPurchaseEntity) = Unit

    override suspend fun deletePurchase(purchase: GoldPurchaseEntity) = Unit

    override fun getBankPrice(metalType: MetalType): Flow<Double> = flowOf(0.0)

    override suspend fun saveBankPrice(metalType: MetalType, price: Double) = Unit

    override suspend fun getMarketPrices(
        metalId: Int,
        startDate: String,
        endDate: String,
    ): List<NbRbPriceResponse> {
        marketPricesError?.let { throw it }
        return emptyList()
    }
}
