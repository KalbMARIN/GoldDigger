package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.portfolio.Holding
import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.usecase.ObserveHoldingsUseCase
import com.practicum.golddigger.presentation.chart.ChartModelBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.math.BigDecimal
import java.time.LocalDate

/** Values every metal with purchases the way the real use case does, from [source]. */
class FakeObserveHoldings(private val source: FakePortfolioSource) : ObserveHoldingsUseCase {

    override fun invoke(): Flow<List<Portfolio>> {
        val quotes = combine(MetalType.entries.map { source.quotes.getValue(it) }) { it.toList() }
        return combine(source.observePurchases(), quotes) { all, quotesByMetal ->
            MetalType.entries.mapNotNull { metal ->
                val ofMetal = all.filter { it.metal == metal }
                if (ofMetal.isEmpty()) return@mapNotNull null
                val metalQuotes = quotesByMetal[metal.ordinal]
                Portfolio(
                    metal = metal,
                    purchases = ofMetal,
                    quotes = metalQuotes,
                    summary = PortfolioCalculator.summarize(
                        ofMetal.map { Holding(it.weightGrams, it.pricePerGram) },
                        metalQuotes.bankBuyback,
                        metalQuotes.nbrb,
                    ),
                )
            }
        }
    }
}

class FakeDashboardUseCases {
    val source = FakePortfolioSource()
    val observeHoldings = FakeObserveHoldings(source)
    val refreshMarketRate = FakeRefreshMarketRate(source, hold = true)
    val getPriceHistory = FakeGetPriceHistory(hold = true)
    val currency = FakeCurrencyUseCases()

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

    fun createViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) = DashboardViewModel(
        observeHoldings = observeHoldings,
        refreshMarketRate = refreshMarketRate,
        getPriceHistory = getPriceHistory,
        observeBalance = currency.observeBalance,
        getCurrencyRate = currency.getRate,
        getCurrencyHistory = currency.getHistory,
        chartModelBuilder = ChartModelBuilder(),
        chartDispatcher = UnconfinedTestDispatcher(),
        savedStateHandle = savedStateHandle,
    )
}
