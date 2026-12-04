package com.practicum.golddigger.domain.repository

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.LocalDate

interface MarketRateRepository {
    fun observeLatestRate(metal: MetalType): Flow<BigDecimal?>
    suspend fun refreshLatestRate(metal: MetalType, from: LocalDate, to: LocalDate): Outcome<Unit>
    suspend fun getPriceHistory(metal: MetalType, from: LocalDate, to: LocalDate): Outcome<List<PricePoint>>
}
