package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.repository.CurrencyRateRepository
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface GetCurrencyHistoryUseCase {
    /** Official rates for [period] up to today; "All" is the last five years. */
    suspend operator fun invoke(currency: CurrencyCode, period: HistoryPeriod): Outcome<PriceHistory>
}

class GetCurrencyHistoryUseCaseImpl @Inject constructor(
    private val rates: CurrencyRateRepository,
    private val clock: Clock,
) : GetCurrencyHistoryUseCase {

    override suspend fun invoke(currency: CurrencyCode, period: HistoryPeriod): Outcome<PriceHistory> {
        val to = LocalDate.now(clock)
        val from = historyStart(period, to, firstPurchaseDate = null)
        return rates.getRateHistory(currency, from, to).map { PriceHistory(from, to, it) }
    }
}
