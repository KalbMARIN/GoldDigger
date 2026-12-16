package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import javax.inject.Inject

interface ObserveCurrencyBalanceUseCase {
    operator fun invoke(currency: CurrencyCode): Flow<BigDecimal?>
}

class ObserveCurrencyBalanceUseCaseImpl @Inject constructor(
    private val balances: CurrencyBalanceRepository,
) : ObserveCurrencyBalanceUseCase {

    override fun invoke(currency: CurrencyCode): Flow<BigDecimal?> = balances.observeBalance(currency)
}
