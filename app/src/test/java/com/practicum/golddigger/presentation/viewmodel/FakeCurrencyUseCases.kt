package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.usecase.GetCurrencyHistoryUseCase
import com.practicum.golddigger.domain.usecase.GetCurrencyRateUseCase
import com.practicum.golddigger.domain.usecase.ObserveCurrencyBalanceUseCase
import com.practicum.golddigger.domain.usecase.SaveCurrencyBalanceUseCase
import com.practicum.golddigger.presentation.chart.ChartModelBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.math.BigDecimal
import java.time.Clock

/** Arguments the navigation library puts into the handle for a Currency route. */
fun currencyHandle(currency: CurrencyCode) = SavedStateHandle(mapOf("currency" to currency))

class FakeObserveCurrencyBalance : ObserveCurrencyBalanceUseCase {
    val balances = MutableStateFlow<Map<CurrencyCode, BigDecimal>>(emptyMap())

    /** Currencies whose stored balance has not been read yet, like a slow DataStore. */
    val unread = MutableStateFlow<Set<CurrencyCode>>(emptySet())

    override fun invoke(currency: CurrencyCode): Flow<BigDecimal?> =
        combine(balances, unread) { all, unread -> all to unread }
            .filter { (_, unread) -> currency !in unread }
            .map { (all, _) -> all[currency] }
            .distinctUntilChanged()
}

data class SavedBalance(val currency: CurrencyCode, val amount: BigDecimal?)

class FakeSaveCurrencyBalance(private val observe: FakeObserveCurrencyBalance) : SaveCurrencyBalanceUseCase {
    var failure: DomainError? = null
    val saved = mutableListOf<SavedBalance>()

    override suspend fun invoke(currency: CurrencyCode, amount: BigDecimal?): Outcome<Unit> {
        failure?.let { return Outcome.Failure(it) }
        saved += SavedBalance(currency, amount)
        observe.balances.update { if (amount == null) it - currency else it + (currency to amount) }
        return Outcome.Success(Unit)
    }
}

class FakeGetCurrencyRate : GetCurrencyRateUseCase {
    val calls = mutableListOf<RateRequest>()

    override suspend fun invoke(currency: CurrencyCode): Outcome<CurrencyRate> {
        val call = RateRequest(currency)
        calls += call
        try {
            return call.response.await()
        } catch (e: CancellationException) {
            call.cancelled = true
            throw e
        }
    }
}

class RateRequest(val currency: CurrencyCode) {
    val response = CompletableDeferred<Outcome<CurrencyRate>>()
    var cancelled = false

    fun respond(rate: String) {
        response.complete(Outcome.Success(CurrencyRate(TODAY, BigDecimal(rate))))
    }

    fun fail(error: DomainError) {
        response.complete(Outcome.Failure(error))
    }
}

class FakeGetCurrencyHistory : GetCurrencyHistoryUseCase {
    val calls = mutableListOf<CurrencyHistoryRequest>()

    override suspend fun invoke(currency: CurrencyCode, period: HistoryPeriod): Outcome<PriceHistory> {
        val call = CurrencyHistoryRequest(currency, period)
        calls += call
        try {
            return call.response.await()
        } catch (e: CancellationException) {
            call.cancelled = true
            throw e
        }
    }
}

class CurrencyHistoryRequest(val currency: CurrencyCode, val period: HistoryPeriod) {
    val response = CompletableDeferred<Outcome<PriceHistory>>()
    var cancelled = false

    fun respond(vararg rates: String) {
        val points = rates.mapIndexed { index, rate ->
            PricePoint(TODAY.minusDays((rates.size - 1 - index).toLong()), BigDecimal(rate))
        }
        response.complete(Outcome.Success(PriceHistory(TODAY.minusMonths(1), TODAY, points)))
    }

    fun fail(error: DomainError) {
        response.complete(Outcome.Failure(error))
    }
}

class FakeCurrencyUseCases(private val clock: Clock = fixedClock) {
    val observeBalance = FakeObserveCurrencyBalance()
    val saveBalance = FakeSaveCurrencyBalance(observeBalance)
    val getRate = FakeGetCurrencyRate()
    val getHistory = FakeGetCurrencyHistory()

    fun createViewModel(savedStateHandle: SavedStateHandle = currencyHandle(CurrencyCode.USD)) = CurrencyViewModel(
        observeBalance = observeBalance,
        saveBalance = saveBalance,
        getRate = getRate,
        getHistory = getHistory,
        chartModelBuilder = ChartModelBuilder(),
        chartDispatcher = UnconfinedTestDispatcher(),
        clock = clock,
        savedStateHandle = savedStateHandle,
    )
}
