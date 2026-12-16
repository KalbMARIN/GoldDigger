package com.practicum.golddigger.data.repository

import com.practicum.golddigger.data.error.outcomeOf
import com.practicum.golddigger.data.error.remoteErrorOf
import com.practicum.golddigger.data.mapper.NbRbCurrencyQuote
import com.practicum.golddigger.data.mapper.toApiString
import com.practicum.golddigger.data.mapper.toPricePoints
import com.practicum.golddigger.data.mapper.toQuote
import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.repository.CurrencyRateRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * NBRB official rates. The history endpoint takes the NBRB currency id and returns rates for the
 * currency's scale, so both are taken from the current-rate answer instead of being hard-coded:
 * NBRB has changed currency ids before.
 */
@Singleton
class CurrencyRateRepositoryImpl @Inject constructor(
    private val api: NbRbApi,
) : CurrencyRateRepository {

    private val quotes = MutableStateFlow<Map<CurrencyCode, NbRbCurrencyQuote>>(emptyMap())

    override suspend fun getCurrentRate(currency: CurrencyCode): Outcome<CurrencyRate> =
        fetchQuote(currency).map { it.rate }

    override suspend fun getRateHistory(
        currency: CurrencyCode,
        from: LocalDate,
        to: LocalDate,
    ): Outcome<List<PricePoint>> {
        val quote = quotes.value[currency]
            ?: when (val fetched = fetchQuote(currency)) {
                is Outcome.Failure -> return fetched
                is Outcome.Success -> fetched.value
            }
        return outcomeOf(::remoteErrorOf) {
            api.getCurrencyDynamics(quote.id, from.toApiString(), to.toApiString())
                .toPricePoints(quote.id, quote.scale)
        }
    }

    private suspend fun fetchQuote(currency: CurrencyCode): Outcome<NbRbCurrencyQuote> {
        val answer = outcomeOf(::remoteErrorOf) { api.getCurrencyRate(currency.name) }
        if (answer is Outcome.Failure) return answer
        val quote = (answer as Outcome.Success).value.toQuote(currency)
            ?: return Outcome.Failure(DomainError.Server)
        quotes.update { it + (currency to quote) }
        return Outcome.Success(quote)
    }
}
