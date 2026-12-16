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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

interface ObserveHoldingsUseCase {
    /** One portfolio per metal that has purchases, in [MetalType] order, valued like the metals screen. */
    operator fun invoke(): Flow<List<Portfolio>>
}

class ObserveHoldingsUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val observeValuationRate: ObserveValuationRateUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ObserveHoldingsUseCase {

    override fun invoke(): Flow<List<Portfolio>> {
        val quotes = combine(MetalType.entries.map { observeValuationRate(it).distinctUntilChanged() }) { it.toList() }
        return combine(purchases.observePurchases(), quotes) { all, quotesByMetal ->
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
        }.flowOn(defaultDispatcher)
    }
}
