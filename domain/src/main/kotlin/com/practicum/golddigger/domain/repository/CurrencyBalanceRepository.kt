package com.practicum.golddigger.domain.repository

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

/** How much of each currency the user holds. A missing balance means it was never set. */
interface CurrencyBalanceRepository {
    fun observeBalance(currency: CurrencyCode): Flow<BigDecimal?>
    suspend fun getBalances(): Outcome<Map<CurrencyCode, BigDecimal>>
    suspend fun saveBalance(currency: CurrencyCode, amount: BigDecimal?): Outcome<Unit>

    /** Sets every given balance at once and leaves the other currencies as they are. */
    suspend fun saveBalances(balances: Map<CurrencyCode, BigDecimal>): Outcome<Unit>
}
