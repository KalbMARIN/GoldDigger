package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.repository.MarketRateRepository
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface GetPriceHistoryUseCase {
    suspend operator fun invoke(
        metal: MetalType,
        period: HistoryPeriod,
        firstPurchaseDate: LocalDate?,
    ): Outcome<PriceHistory>
}

class GetPriceHistoryUseCaseImpl @Inject constructor(
    private val marketRates: MarketRateRepository,
    private val clock: Clock,
) : GetPriceHistoryUseCase {

    override suspend fun invoke(
        metal: MetalType,
        period: HistoryPeriod,
        firstPurchaseDate: LocalDate?,
    ): Outcome<PriceHistory> {
        val to = LocalDate.now(clock)
        val from = historyStart(period, to, firstPurchaseDate)
        return marketRates.getPriceHistory(metal, from, to).map { PriceHistory(from, to, it) }
    }
}
