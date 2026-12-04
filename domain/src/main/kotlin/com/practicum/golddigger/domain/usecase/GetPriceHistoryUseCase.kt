package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.repository.MarketRateRepository
import com.practicum.golddigger.domain.result.Outcome
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface GetPriceHistoryUseCase {
    suspend operator fun invoke(metal: MetalType, firstPurchaseDate: LocalDate?): Outcome<List<PricePoint>>
}

class GetPriceHistoryUseCaseImpl @Inject constructor(
    private val marketRates: MarketRateRepository,
    private val clock: Clock,
) : GetPriceHistoryUseCase {

    override suspend fun invoke(metal: MetalType, firstPurchaseDate: LocalDate?): Outcome<List<PricePoint>> {
        val today = LocalDate.now(clock)
        val from = firstPurchaseDate?.minusDays(LEAD_DAYS) ?: today.minusDays(DEFAULT_RANGE_DAYS)
        return marketRates.getPriceHistory(metal, from, today)
    }

    private companion object {
        const val LEAD_DAYS = 10L
        const val DEFAULT_RANGE_DAYS = 30L
    }
}
