package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.model.RateQuotes
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.usecase.ObserveHoldingsUseCaseImpl
import com.practicum.golddigger.domain.usecase.ObserveValuationRateUseCase
import com.practicum.golddigger.presentation.chart.ChartModelBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.math.BigDecimal
import java.time.LocalDate

/** Purchases of [source] behind the repository the real holdings use case reads. */
class SourcePurchaseRepository(private val source: FakePortfolioSource) : PurchaseRepository {
    override fun observePurchases(): Flow<List<Purchase>> = source.observePurchases()
    override suspend fun getPurchases(): Outcome<List<Purchase>> = unused()
    override suspend fun addPurchase(purchase: Purchase): Outcome<Unit> = unused()
    override suspend fun addPurchases(purchases: List<Purchase>): Outcome<Unit> = unused()
    override suspend fun updatePurchase(purchase: Purchase): Outcome<Unit> = unused()
    override suspend fun deletePurchase(purchase: Purchase): Outcome<Unit> = unused()

    private fun unused(): Nothing = error("The dashboard only reads purchases")
}

class SourceValuationRate(private val source: FakePortfolioSource) : ObserveValuationRateUseCase {
    override fun invoke(metal: MetalType): Flow<RateQuotes> = source.quotes.getValue(metal)
}

class FakeDashboardUseCases {
    val source = FakePortfolioSource()
    // The real use case, so the cards are valued exactly as on the metals screen.
    val observeHoldings = ObserveHoldingsUseCaseImpl(
        purchases = SourcePurchaseRepository(source),
        observeValuationRate = SourceValuationRate(source),
        defaultDispatcher = UnconfinedTestDispatcher(),
    )
    val refreshMarketRate = FakeRefreshMarketRate(source, hold = true)
    val getPriceHistory = FakeGetPriceHistory(hold = true)
    val currency = FakeCurrencyUseCases()
    val clock = MutableClock(fixedClock.instant())

    fun addPurchase(metal: MetalType, grams: String, price: String, date: LocalDate = TODAY.minusYears(1)) {
        val list = source.purchases.getValue(metal)
        list.value += Purchase(
            id = list.value.size + 1 + metal.ordinal * 100,
            metal = metal,
            weightGrams = BigDecimal(grams),
            pricePerGram = BigDecimal(price),
            date = date,
        )
    }

    fun removePurchases(metal: MetalType) {
        source.purchases.getValue(metal).value = emptyList()
    }

    fun setBalances(vararg balances: Pair<CurrencyCode, String>) {
        currency.observeBalance.balances.value = balances.associate { (code, amount) -> code to BigDecimal(amount) }
    }

    fun createViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) = DashboardViewModel(
        observeHoldings = observeHoldings,
        refreshMarketRate = refreshMarketRate,
        getPriceHistory = getPriceHistory,
        observeBalance = currency.observeBalance,
        getCurrencyRate = currency.getRate,
        getCurrencyHistory = currency.getHistory,
        chartModelBuilder = ChartModelBuilder(),
        chartDispatcher = UnconfinedTestDispatcher(),
        clock = clock,
        savedStateHandle = savedStateHandle,
    )

    fun passTime(seconds: Long) {
        clock.instant = clock.instant.plusSeconds(seconds)
    }
}
