package com.practicum.golddigger.domain.repository

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.result.Outcome
import java.time.LocalDate

interface CurrencyRateRepository {
    suspend fun getCurrentRate(currency: CurrencyCode): Outcome<CurrencyRate>

    /** Official rates between [from] and [to], oldest first; each point is BYN for one unit. */
    suspend fun getRateHistory(currency: CurrencyCode, from: LocalDate, to: LocalDate): Outcome<List<PricePoint>>
}
