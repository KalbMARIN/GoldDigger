package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.BankRateRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import java.math.BigDecimal
import javax.inject.Inject

interface SaveBankRateUseCase {
    suspend operator fun invoke(metal: MetalType, rate: BigDecimal?): Outcome<Unit>
}

class SaveBankRateUseCaseImpl @Inject constructor(
    private val bankRates: BankRateRepository,
) : SaveBankRateUseCase {

    override suspend fun invoke(metal: MetalType, rate: BigDecimal?): Outcome<Unit> {
        if (rate != null && rate.signum() <= 0) return Outcome.Failure(DomainError.InvalidInput)
        return bankRates.saveBankRate(metal, rate)
    }
}
