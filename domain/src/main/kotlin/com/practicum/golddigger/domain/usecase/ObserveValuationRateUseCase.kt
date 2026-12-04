package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.RateQuotes
import com.practicum.golddigger.domain.repository.BankRateRepository
import com.practicum.golddigger.domain.repository.MarketRateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

interface ObserveValuationRateUseCase {
    operator fun invoke(metal: MetalType): Flow<RateQuotes>
}

class ObserveValuationRateUseCaseImpl @Inject constructor(
    private val bankRates: BankRateRepository,
    private val marketRates: MarketRateRepository,
) : ObserveValuationRateUseCase {

    override fun invoke(metal: MetalType): Flow<RateQuotes> =
        combine(bankRates.observeBankRate(metal), marketRates.observeLatestRate(metal)) { bank, nbrb ->
            RateQuotes(bankBuyback = bank, nbrb = nbrb)
        }
}
