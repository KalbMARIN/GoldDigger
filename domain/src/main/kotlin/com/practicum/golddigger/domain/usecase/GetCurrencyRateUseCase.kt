package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.repository.CurrencyRateRepository
import com.practicum.golddigger.domain.result.Outcome
import javax.inject.Inject

interface GetCurrencyRateUseCase {
    suspend operator fun invoke(currency: CurrencyCode): Outcome<CurrencyRate>
}

class GetCurrencyRateUseCaseImpl @Inject constructor(
    private val rates: CurrencyRateRepository,
) : GetCurrencyRateUseCase {

    override suspend fun invoke(currency: CurrencyCode): Outcome<CurrencyRate> = rates.getCurrentRate(currency)
}
