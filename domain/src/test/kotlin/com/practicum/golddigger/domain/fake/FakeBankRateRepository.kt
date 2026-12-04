package com.practicum.golddigger.domain.fake

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.BankRateRepository
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

class FakeBankRateRepository(
    var result: Outcome<Unit> = Outcome.Success(Unit),
) : BankRateRepository {

    val rates = MutableStateFlow<Map<MetalType, BigDecimal?>>(emptyMap())
    val saved = mutableListOf<Pair<MetalType, BigDecimal?>>()

    override fun observeBankRate(metal: MetalType): Flow<BigDecimal?> = rates.map { it[metal] }

    override suspend fun saveBankRate(metal: MetalType, rate: BigDecimal?): Outcome<Unit> {
        saved += metal to rate
        return result
    }
}
