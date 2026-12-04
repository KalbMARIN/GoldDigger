package com.practicum.golddigger.domain.repository

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

interface BankRateRepository {
    fun observeBankRate(metal: MetalType): Flow<BigDecimal?>
    suspend fun saveBankRate(metal: MetalType, rate: BigDecimal?): Outcome<Unit>
}
