package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.dispatcher.DefaultDispatcher
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.portfolio.Holding
import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.repository.PurchaseRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

interface ObservePortfolioUseCase {
    operator fun invoke(metal: Flow<MetalType>): Flow<Portfolio>
}

class ObservePortfolioUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val observeValuationRate: ObserveValuationRateUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ObservePortfolioUseCase {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun invoke(metal: Flow<MetalType>): Flow<Portfolio> {
        val quotesOfMetal = metal
            .distinctUntilChanged()
            .flatMapLatest { selected -> observeValuationRate(selected).map { selected to it } }
        return combine(purchases.observePurchases(), quotesOfMetal) { all, (selected, quotes) ->
            val ofMetal = all.filter { it.metal == selected }
            val holdings = ofMetal.map { Holding(it.weightGrams, it.pricePerGram) }
            Portfolio(
                metal = selected,
                purchases = ofMetal,
                quotes = quotes,
                summary = PortfolioCalculator.summarize(holdings, quotes.bankBuyback, quotes.nbrb),
            )
        }.flowOn(defaultDispatcher)
    }
}
