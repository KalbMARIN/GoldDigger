package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import java.math.BigDecimal
import javax.inject.Inject

interface SaveCurrencyBalanceUseCase {
    /** Saves [amount] of [currency]; null or zero clears the balance. */
    suspend operator fun invoke(currency: CurrencyCode, amount: BigDecimal?): Outcome<Unit>
}

class SaveCurrencyBalanceUseCaseImpl @Inject constructor(
    private val balances: CurrencyBalanceRepository,
) : SaveCurrencyBalanceUseCase {

    override suspend fun invoke(currency: CurrencyCode, amount: BigDecimal?): Outcome<Unit> {
        if (amount != null && amount.signum() < 0) return Outcome.Failure(DomainError.InvalidInput)
        return balances.saveBalance(currency, amount?.takeIf { it.signum() > 0 })
    }
}
