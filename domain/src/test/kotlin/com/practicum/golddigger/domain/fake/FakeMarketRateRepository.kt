package com.practicum.golddigger.domain.fake

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.repository.MarketRateRepository
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.time.LocalDate

class FakeMarketRateRepository(
    var refreshResult: Outcome<Unit> = Outcome.Success(Unit),
    var historyResult: Outcome<List<PricePoint>> = Outcome.Success(emptyList()),
) : MarketRateRepository {

    data class Request(val metal: MetalType, val from: LocalDate, val to: LocalDate)

    val rates = MutableStateFlow<Map<MetalType, BigDecimal?>>(emptyMap())
    val refreshRequests = mutableListOf<Request>()
    val historyRequests = mutableListOf<Request>()

    override fun observeLatestRate(metal: MetalType): Flow<BigDecimal?> = rates.map { it[metal] }

    override suspend fun refreshLatestRate(metal: MetalType, from: LocalDate, to: LocalDate): Outcome<Unit> {
        refreshRequests += Request(metal, from, to)
        return refreshResult
    }

    override suspend fun getPriceHistory(
        metal: MetalType,
        from: LocalDate,
        to: LocalDate,
    ): Outcome<List<PricePoint>> {
        historyRequests += Request(metal, from, to)
        return historyResult
    }
}
