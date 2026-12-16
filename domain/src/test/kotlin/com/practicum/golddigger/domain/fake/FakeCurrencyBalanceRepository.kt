package com.practicum.golddigger.domain.fake

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

class FakeCurrencyBalanceRepository(
    initial: Map<CurrencyCode, BigDecimal> = emptyMap(),
    var result: Outcome<Unit> = Outcome.Success(Unit),
    var readResult: Outcome<Unit> = Outcome.Success(Unit),
) : CurrencyBalanceRepository {

    val balances = MutableStateFlow(initial)
    val saved = mutableListOf<Pair<CurrencyCode, BigDecimal?>>()
    val savedAll = mutableListOf<Map<CurrencyCode, BigDecimal>>()

    override fun observeBalance(currency: CurrencyCode): Flow<BigDecimal?> = balances.map { it[currency] }

    override suspend fun getBalances(): Outcome<Map<CurrencyCode, BigDecimal>> = when (val read = readResult) {
        is Outcome.Success -> Outcome.Success(balances.value)
        is Outcome.Failure -> read
    }

    override suspend fun saveBalance(currency: CurrencyCode, amount: BigDecimal?): Outcome<Unit> {
        saved += currency to amount
        if (result is Outcome.Success) {
            balances.value = if (amount == null) balances.value - currency else balances.value + (currency to amount)
        }
        return result
    }

    override suspend fun saveBalances(balances: Map<CurrencyCode, BigDecimal>): Outcome<Unit> {
        savedAll += balances
        if (result is Outcome.Success) this.balances.value += balances
        return result
    }
}
