package com.practicum.golddigger.data.repository

import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import com.practicum.golddigger.data.error.outcomeOf
import com.practicum.golddigger.data.mapper.nbrbId
import com.practicum.golddigger.data.mapper.toApiString
import com.practicum.golddigger.data.mapper.toPricePoints
import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.repository.MarketRateRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import retrofit2.HttpException
import java.io.EOFException
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MarketRateRepositoryImpl @Inject constructor(
    private val api: NbRbApi,
) : MarketRateRepository {

    private val latestRates = MutableStateFlow<Map<MetalType, BigDecimal>>(emptyMap())

    override fun observeLatestRate(metal: MetalType): Flow<BigDecimal?> =
        latestRates.map { it[metal] }.distinctUntilChanged()

    override suspend fun refreshLatestRate(
        metal: MetalType,
        from: LocalDate,
        to: LocalDate,
    ): Outcome<Unit> =
        when (val history = getPriceHistory(metal, from, to)) {
            is Outcome.Failure -> history
            is Outcome.Success -> {
                val latest = history.value.lastOrNull()
                if (latest == null) {
                    Outcome.Failure(DomainError.NoData)
                } else {
                    latestRates.update { it + (metal to latest.pricePerGram) }
                    Outcome.Success(Unit)
                }
            }
        }

    override suspend fun getPriceHistory(
        metal: MetalType,
        from: LocalDate,
        to: LocalDate,
    ): Outcome<List<PricePoint>> =
        outcomeOf(::errorOf) {
            api.getPrices(metal.nbrbId, from.toApiString(), to.toApiString()).toPricePoints(metal)
        }

    private fun errorOf(e: Exception): DomainError = when (e) {
        is MalformedJsonException, is EOFException -> DomainError.Server
        is IOException -> DomainError.Network
        is HttpException, is JsonParseException, is IllegalStateException -> DomainError.Server
        else -> DomainError.Unknown
    }
}
