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
        val from = startOf(period, to, firstPurchaseDate)
        return marketRates.getPriceHistory(metal, from, to).map { PriceHistory(from, to, it) }
    }

    private fun startOf(period: HistoryPeriod, today: LocalDate, firstPurchaseDate: LocalDate?): LocalDate =
        when (period) {
            HistoryPeriod.MONTH -> today.minusMonths(1)
            HistoryPeriod.HALF_YEAR -> today.minusMonths(6)
            HistoryPeriod.YEAR -> today.minusYears(1)
            HistoryPeriod.ALL -> {
                val monthAgo = today.minusMonths(1)
                val start = firstPurchaseDate?.minusDays(ALL_LEAD_DAYS)
                when {
                    start == null -> today.minusYears(ALL_WITHOUT_PURCHASES_YEARS)
                    start.isAfter(monthAgo) -> monthAgo
                    else -> start
                }
            }
        }

    private companion object {
        const val ALL_WITHOUT_PURCHASES_YEARS = 5L
        const val ALL_LEAD_DAYS = 7L
    }
}
