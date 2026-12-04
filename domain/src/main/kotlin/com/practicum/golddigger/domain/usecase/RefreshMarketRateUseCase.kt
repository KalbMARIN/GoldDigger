package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.MarketRateRepository
import com.practicum.golddigger.domain.result.Outcome
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface RefreshMarketRateUseCase {
    suspend operator fun invoke(metal: MetalType): Outcome<Unit>
}

class RefreshMarketRateUseCaseImpl @Inject constructor(
    private val marketRates: MarketRateRepository,
    private val clock: Clock,
) : RefreshMarketRateUseCase {

    override suspend fun invoke(metal: MetalType): Outcome<Unit> {
        val today = LocalDate.now(clock)
        return marketRates.refreshLatestRate(metal, today.minusDays(RECENT_DAYS), today)
    }

    private companion object {
        const val RECENT_DAYS = 5L
    }
}
