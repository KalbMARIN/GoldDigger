package com.practicum.golddigger.domain.fake

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.repository.CurrencyRateRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import java.time.LocalDate

class FakeCurrencyRateRepository(
    var currentResult: Outcome<CurrencyRate> = Outcome.Failure(DomainError.NoData),
    var historyResult: Outcome<List<PricePoint>> = Outcome.Success(emptyList()),
) : CurrencyRateRepository {

    data class Request(val currency: CurrencyCode, val from: LocalDate, val to: LocalDate)

    val currentRequests = mutableListOf<CurrencyCode>()
    val historyRequests = mutableListOf<Request>()

    override suspend fun getCurrentRate(currency: CurrencyCode): Outcome<CurrencyRate> {
        currentRequests += currency
        return currentResult
    }

    override suspend fun getRateHistory(
        currency: CurrencyCode,
        from: LocalDate,
        to: LocalDate,
    ): Outcome<List<PricePoint>> {
        historyRequests += Request(currency, from, to)
        return historyResult
    }
}
