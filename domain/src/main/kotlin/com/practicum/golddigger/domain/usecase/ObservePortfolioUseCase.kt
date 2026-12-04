package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.dispatcher.DefaultDispatcher
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.portfolio.Holding
import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.repository.PurchaseRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

interface ObservePortfolioUseCase {
    operator fun invoke(metal: MetalType): Flow<Portfolio>
}

class ObservePortfolioUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val observeValuationRate: ObserveValuationRateUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ObservePortfolioUseCase {

    override fun invoke(metal: MetalType): Flow<Portfolio> =
        combine(purchases.observePurchases(), observeValuationRate(metal)) { all, quotes ->
            val ofMetal = all.filter { it.metal == metal }
            val holdings = ofMetal.map { Holding(it.weightGrams, it.pricePerGram) }
            Portfolio(
                metal = metal,
                purchases = ofMetal,
                quotes = quotes,
                summary = PortfolioCalculator.summarize(holdings, quotes.bankBuyback, quotes.nbrb),
            )
        }.flowOn(defaultDispatcher)
}
