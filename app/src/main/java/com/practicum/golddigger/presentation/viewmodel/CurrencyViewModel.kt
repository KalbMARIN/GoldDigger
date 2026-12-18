package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.golddigger.domain.currency.CurrencyMath
import com.practicum.golddigger.domain.dispatcher.DefaultDispatcher
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.onFailure
import com.practicum.golddigger.domain.usecase.GetCurrencyHistoryUseCase
import com.practicum.golddigger.domain.usecase.GetCurrencyRateUseCase
import com.practicum.golddigger.domain.usecase.ObserveCurrencyBalanceUseCase
import com.practicum.golddigger.domain.usecase.SaveCurrencyBalanceUseCase
import com.practicum.golddigger.presentation.chart.ChartModelBuilder
import com.practicum.golddigger.presentation.model.AmountInput
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.BalanceSheetMode
import com.practicum.golddigger.presentation.model.CurrencyAction
import com.practicum.golddigger.presentation.model.CurrencyEvent
import com.practicum.golddigger.presentation.model.CurrencyUiState
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.parseAmountInput
import com.practicum.golddigger.presentation.navigation.currencyRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CurrencyViewModel @Inject constructor(
    observeBalance: ObserveCurrencyBalanceUseCase,
    private val saveBalance: SaveCurrencyBalanceUseCase,
    private val getRate: GetCurrencyRateUseCase,
    private val getHistory: GetCurrencyHistoryUseCase,
    private val chartModelBuilder: ChartModelBuilder,
    @DefaultDispatcher private val chartDispatcher: CoroutineDispatcher,
    private val savedStateHandle: SavedStateHandle,
    private val clock: Clock,
) : ViewModel() {

    private val selected: StateFlow<CurrencyCode> =
        savedStateHandle.getStateFlow(SELECTED_CURRENCY_KEY, savedStateHandle.currencyRoute().currency)

    private val period: StateFlow<HistoryPeriod> = savedStateHandle.getStateFlow(PERIOD_KEY, HistoryPeriod.YEAR)

    private val rateRetries = MutableStateFlow(0)
    private val historyRetries = MutableStateFlow(0)

    // The day the rate and history were asked for: a new one asks again, so a screen kept in
    // memory overnight does not stop at yesterday.
    private val day = MutableStateFlow(LocalDate.now(clock))
    private val balanceSheet = MutableStateFlow<BalanceSheetMode?>(null)

    // Every result carries the request it answers, so a stale one never shows under a new choice.
    private val rate = MutableStateFlow<Tagged<RateUiState>?>(null)
    private val history = MutableStateFlow<HistoryResult?>(null)

    private val eventChannel = Channel<CurrencyEvent>(Channel.BUFFERED)
    val events: Flow<CurrencyEvent> = eventChannel.receiveAsFlow()

    private val balance: StateFlow<Tagged<BigDecimal?>?> = selected
        .flatMapLatest { currency -> observeBalance(currency).map { Tagged(currency, it) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val chart: StateFlow<ChartUiState> = history
        .mapLatest(::chartState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ChartUiState.Loading)

    private val inputs = combine(selected, period, balanceSheet, ::Choice)

    val state: StateFlow<CurrencyUiState> =
        combine(inputs, balance, rate, history, chart) { choice, balance, rate, history, chart ->
            val currentRate = (rate?.takeIf { it.currency == choice.currency }?.value as? RateUiState.Ready)?.rate
            val currentBalance = balance?.takeIf { it.currency == choice.currency }?.value
            val currentHistory = history?.takeIf { it.currency == choice.currency && it.period == choice.period }
            CurrencyUiState(
                selected = choice.currency,
                balance = currentBalance,
                rate = rate?.takeIf { it.currency == choice.currency }?.value ?: RateUiState.Loading,
                worth = if (currentBalance != null && currentRate != null) {
                    CurrencyMath.worth(currentBalance, currentRate.perUnit)
                } else {
                    null
                },
                average = (currentHistory?.outcome as? Outcome.Success)?.value?.points?.let(CurrencyMath::average),
                deviation = currentRate?.let { rateNow ->
                    (currentHistory?.outcome as? Outcome.Success)?.value?.points
                        ?.let { CurrencyMath.deviationFromAverage(rateNow.perUnit, it) }
                },
                period = choice.period,
                chart = if (currentHistory != null) chart else ChartUiState.Loading,
                balanceSheet = choice.balanceSheet,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            // The first frame already shows the chosen currency and period.
            CurrencyUiState(selected = selected.value, period = period.value),
        )

    init {
        viewModelScope.launch {
            combine(selected, rateRetries, day) { currency, _, _ -> currency }.collectLatest { currency ->
                rate.value = Tagged(currency, RateUiState.Loading)
                val result = when (val outcome = getRate(currency)) {
                    is Outcome.Success -> RateUiState.Ready(outcome.value)
                    is Outcome.Failure -> RateUiState.Error(outcome.error)
                }
                rate.value = Tagged(currency, result)
            }
        }
        viewModelScope.launch {
            combine(selected, period, historyRetries, day) { currency, period, _, _ -> currency to period }
                .collectLatest { (currency, period) ->
                    history.value = null
                    history.value = HistoryResult(currency, period, getHistory(currency, period))
                }
        }
    }

    fun onAction(action: CurrencyAction) {
        when (action) {
            is CurrencyAction.SelectCurrency -> savedStateHandle[SELECTED_CURRENCY_KEY] = action.currency
            is CurrencyAction.SelectPeriod -> savedStateHandle[PERIOD_KEY] = action.period
            CurrencyAction.RetryRate -> rateRetries.update { it + 1 }
            CurrencyAction.RetryHistory -> historyRetries.update { it + 1 }
            CurrencyAction.ScreenShown -> day.value = LocalDate.now(clock)
            CurrencyAction.OpenBalanceSheet -> openBalanceSheet(BalanceSheetMode.EDIT)
            CurrencyAction.OpenAddSheet -> openBalanceSheet(BalanceSheetMode.ADD)
            CurrencyAction.CloseBalanceSheet -> balanceSheet.value = null
            is CurrencyAction.SaveBalance -> save(action.text)
        }
    }

    private suspend fun chartState(result: HistoryResult?): ChartUiState = when (val outcome = result?.outcome) {
        null -> ChartUiState.Loading
        is Outcome.Failure -> ChartUiState.Error(outcome.error)
        is Outcome.Success -> if (outcome.value.points.isEmpty()) {
            ChartUiState.Empty
        } else {
            withContext(chartDispatcher) { ChartUiState.Ready(chartModelBuilder.build(outcome.value, emptyList())) }
        }
    }

    // Both sheets work from the stored balance: opened before it is read, editing would store
    // "no balance" over it and adding would add to nothing.
    private fun openBalanceSheet(mode: BalanceSheetMode) {
        if (balance.value?.currency != selected.value) return
        balanceSheet.value = mode
    }

    private fun save(text: String) {
        val mode = balanceSheet.value ?: BalanceSheetMode.EDIT
        val input = parseAmountInput(text)
        val amount = when (mode) {
            BalanceSheetMode.EDIT -> when (input) {
                AmountInput.Invalid -> return
                AmountInput.Empty -> null
                is AmountInput.Valid -> input.value
            }
            // Adding nothing is no change, so an empty field is not a way to remove the amount here.
            BalanceSheetMode.ADD -> {
                val added = (input as? AmountInput.Valid)?.value ?: return
                val held = balance.value?.takeIf { it.currency == selected.value }?.value ?: BigDecimal.ZERO
                held + added
            }
        }
        val currency = selected.value
        balanceSheet.value = null
        viewModelScope.launch {
            saveBalance(currency, amount).onFailure { showError(it) }
        }
    }

    private suspend fun showError(error: DomainError) {
        eventChannel.send(CurrencyEvent.ShowError(error))
    }

    private data class Tagged<T>(val currency: CurrencyCode, val value: T)

    private data class HistoryResult(
        val currency: CurrencyCode,
        val period: HistoryPeriod,
        val outcome: Outcome<PriceHistory>,
    )

    private data class Choice(
        val currency: CurrencyCode,
        val period: HistoryPeriod,
        val balanceSheet: BalanceSheetMode?,
    )

    private companion object {
        const val SELECTED_CURRENCY_KEY = "selected_currency"
        const val PERIOD_KEY = "chart_period"
    }
}
