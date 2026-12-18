package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.golddigger.domain.currency.CurrencyMath
import com.practicum.golddigger.domain.dispatcher.DefaultDispatcher
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.portfolio.CurrencyHolding
import com.practicum.golddigger.domain.portfolio.SavingsCalculator
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.usecase.GetCurrencyHistoryUseCase
import com.practicum.golddigger.domain.usecase.GetCurrencyRateUseCase
import com.practicum.golddigger.domain.usecase.GetPriceHistoryUseCase
import com.practicum.golddigger.domain.usecase.ObserveCurrencyBalanceUseCase
import com.practicum.golddigger.domain.usecase.ObserveHoldingsUseCase
import com.practicum.golddigger.domain.usecase.RefreshMarketRateUseCase
import com.practicum.golddigger.presentation.chart.ChartModelBuilder
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.CurrencyCardUi
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalCardUi
import com.practicum.golddigger.presentation.model.MetalPriceUi
import com.practicum.golddigger.presentation.model.MetalsUi
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.TotalUi
import com.practicum.golddigger.presentation.model.toUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * Start screen: the total of all savings, then a card for every metal with purchases and for every
 * currency with a balance, swiped through within their section.
 *
 * Every card loads its rate and its history in coroutines of its own, so the cards load in
 * parallel and one failure never blocks another. Each section has one chart period; a newer request
 * cancels the one still running, and every chart keeps the period it answers, so a result never
 * shows under another period.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeHoldings: ObserveHoldingsUseCase,
    private val refreshMarketRate: RefreshMarketRateUseCase,
    private val getPriceHistory: GetPriceHistoryUseCase,
    private val observeBalance: ObserveCurrencyBalanceUseCase,
    private val getCurrencyRate: GetCurrencyRateUseCase,
    private val getCurrencyHistory: GetCurrencyHistoryUseCase,
    private val chartModelBuilder: ChartModelBuilder,
    @DefaultDispatcher private val chartDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val metalPeriod: StateFlow<HistoryPeriod> =
        savedStateHandle.getStateFlow(METAL_PERIOD_KEY, HistoryPeriod.MONTH)
    private val currencyPeriod: StateFlow<HistoryPeriod> =
        savedStateHandle.getStateFlow(CURRENCY_PERIOD_KEY, HistoryPeriod.MONTH)

    /** Metals with purchases; null until they are read. */
    private val holdings: StateFlow<List<Portfolio>?> = observeHoldings()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Balance of every currency; null until all of them are read. */
    private val balances: StateFlow<Map<CurrencyCode, BigDecimal?>?> =
        combine(CurrencyCode.entries.map { observeBalance(it) }) { CurrencyCode.entries.zip(it).toMap() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val chosenMetal: StateFlow<MetalType?> = savedStateHandle.getStateFlow(METAL_KEY, null)
    private val chosenCurrency: StateFlow<CurrencyCode?> = savedStateHandle.getStateFlow(CURRENCY_KEY, null)

    private val attempts = MutableStateFlow<Map<Request, Int>>(emptyMap())

    /** Times the screen came back into view long enough after the last load to ask again. */
    private val returns = MutableStateFlow(0)

    /** Day the charts end on; a new day on return reloads them. */
    private val historyDay = MutableStateFlow(LocalDate.now(clock))
    private var lastLoad: Instant = clock.instant()
    private val metalRefreshes = MutableStateFlow<Map<MetalType, Refresh>>(emptyMap())
    private val metalCharts = MutableStateFlow<Map<MetalType, MetalChart>>(emptyMap())
    private val currencyRates = MutableStateFlow<Map<CurrencyCode, RateUiState>>(emptyMap())
    private val currencyHistories = MutableStateFlow<Map<CurrencyCode, LoadedHistory>>(emptyMap())

    private val metalsCards: Flow<MetalsUi> = combine(
        holdings,
        chosenMetal,
        metalPeriod,
        metalRefreshes,
        metalCharts,
    ) { holdings, chosen, period, refreshes, charts ->
        val held = heldMetals(holdings)
        when {
            holdings == null -> MetalsUi.Loading
            held.isEmpty() -> MetalsUi.NoPurchases
            else -> MetalsUi.Ready(
                cards = held.map { metal ->
                    val portfolio = holdings.first { it.metal == metal }
                    metalCard(portfolio, period, refreshes[metal], charts[metal])
                },
                // The chosen card while its metal is held, otherwise the first one.
                selected = chosen?.takeIf { it in held } ?: held.first(),
                period = period,
            )
        }
    }

    private val currenciesCards: Flow<CurrenciesUi> = combine(
        balances,
        chosenCurrency,
        currencyPeriod,
        currencyRates,
        currencyHistories,
    ) { balances, chosen, period, rates, histories ->
        val held = heldCurrencies(balances)
        when {
            balances == null -> CurrenciesUi.Loading
            held.isEmpty() -> CurrenciesUi.NoBalances
            else -> CurrenciesUi.Ready(
                cards = held.map { currency ->
                    currencyCard(currency, balances.getValue(currency)!!, period, rates[currency], histories[currency])
                },
                selected = chosen?.takeIf { it in held } ?: held.first(),
                period = period,
            )
        }
    }

    private val totalUi: Flow<TotalUi> =
        combine(holdings, balances, metalRefreshes, currencyRates, ::total)

    val state: StateFlow<DashboardUiState> = combine(totalUi, metalsCards, currenciesCards, ::DashboardUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DashboardUiState())

    init {
        MetalType.entries.forEach { metal ->
            viewModelScope.launch { refreshMetalRate(metal) }
            viewModelScope.launch { loadMetalHistory(metal) }
        }
        CurrencyCode.entries.forEach { currency ->
            viewModelScope.launch { loadCurrencyRate(currency) }
            viewModelScope.launch { loadCurrencyHistory(currency) }
        }
    }

    fun onAction(action: DashboardAction) {
        when (action) {
            DashboardAction.ScreenShown -> refreshAfterReturn()
            is DashboardAction.SelectMetal -> savedStateHandle[METAL_KEY] = action.metal
            is DashboardAction.SelectMetalPeriod -> savedStateHandle[METAL_PERIOD_KEY] = action.period
            is DashboardAction.SelectCurrency -> savedStateHandle[CURRENCY_KEY] = action.currency
            is DashboardAction.SelectCurrencyPeriod -> savedStateHandle[CURRENCY_PERIOD_KEY] = action.period
            is DashboardAction.RetryMetal -> {
                val card = (state.value.metals as? MetalsUi.Ready)?.cards?.firstOrNull { it.metal == action.metal } ?: return
                if (card.price is MetalPriceUi.Error) retry(Request.MetalRate(card.metal))
                if (card.chart is ChartUiState.Error) retry(Request.MetalHistory(card.metal))
            }
            is DashboardAction.RetryCurrency -> {
                val card = (state.value.currencies as? CurrenciesUi.Ready)?.cards
                    ?.firstOrNull { it.currency == action.currency } ?: return
                if (card.rate is RateUiState.Error) retry(Request.CurrencyRate(card.currency))
                if (card.chart is ChartUiState.Error) retry(Request.CurrencyHistory(card.currency))
            }
        }
    }

    // Back on the screen after a while: rates are asked again without hiding the ones shown, and
    // the charts are reloaded only when a new day has begun since they were loaded.
    private fun refreshAfterReturn() {
        val now = clock.instant()
        if (Duration.between(lastLoad, now) < REFRESH_AFTER) return
        lastLoad = now
        historyDay.value = LocalDate.now(clock)
        returns.update { it + 1 }
    }

    private suspend fun refreshMetalRate(metal: MetalType) {
        val isHeld = holdings.map { all -> all.orEmpty().any { it.metal == metal } }
        combine(isHeld, attemptsOf(Request.MetalRate(metal)), returns) { held, attempt, returns ->
            (attempt to returns).takeIf { held }
        }
            .distinctUntilChanged()
            .collectLatest { trigger ->
                if (trigger == null) {
                    metalRefreshes.update { it - metal }
                    return@collectLatest
                }
                // A price already shown stays while a newer one is asked for, and stays if that fails.
                val quiet = metalRefreshes.value[metal] == Refresh.Done
                if (!quiet) metalRefreshes.update { it + (metal to Refresh.Loading) }
                val refresh = when (val outcome = refreshMarketRate(metal)) {
                    is Outcome.Success -> {
                        // Holdings are valued on another dispatcher; until the new rate reaches
                        // them, "refreshed but no price" would flash an error.
                        holdings.first { all -> all?.firstOrNull { it.metal == metal }?.quotes?.nbrb != null }
                        Refresh.Done
                    }
                    is Outcome.Failure -> if (quiet) return@collectLatest else Refresh.Failed(outcome.error)
                }
                metalRefreshes.update { it + (metal to refresh) }
            }
    }

    private suspend fun loadMetalHistory(metal: MetalType) {
        val purchaseDates = holdings.map { all -> all?.firstOrNull { it.metal == metal }?.purchases?.map { it.date } }
        combine(purchaseDates, metalPeriod, attemptsOf(Request.MetalHistory(metal)), historyDay) { dates, period, attempt, day ->
            // "All" starts at the first purchase of this metal, like on the metals screen.
            dates?.let { MetalHistoryRequest(period, firstPurchaseDate(period, it), attempt, day) }
        }
            .distinctUntilChanged()
            .collectLatest { request ->
                if (request == null) {
                    metalCharts.update { it - metal }
                    return@collectLatest
                }
                val loading = MetalChart(request.period, request.firstPurchaseDate, ChartUiState.Loading)
                metalCharts.update { it + (metal to loading) }
                val chart = chartOf(getPriceHistory(metal, request.period, request.firstPurchaseDate))
                metalCharts.update { it + (metal to loading.copy(chart = chart)) }
            }
    }

    private suspend fun loadCurrencyRate(currency: CurrencyCode) {
        val isHeld = balances.map { it?.get(currency) != null }
        combine(isHeld, attemptsOf(Request.CurrencyRate(currency)), returns) { held, attempt, returns ->
            (attempt to returns).takeIf { held }
        }
            .distinctUntilChanged()
            .collectLatest { trigger ->
                if (trigger == null) {
                    currencyRates.update { it - currency }
                    return@collectLatest
                }
                val quiet = currencyRates.value[currency] is RateUiState.Ready
                if (!quiet) currencyRates.update { it + (currency to RateUiState.Loading) }
                val rate = when (val outcome = getCurrencyRate(currency)) {
                    is Outcome.Success -> RateUiState.Ready(outcome.value)
                    is Outcome.Failure -> if (quiet) return@collectLatest else RateUiState.Error(outcome.error)
                }
                currencyRates.update { it + (currency to rate) }
            }
    }

    private suspend fun loadCurrencyHistory(currency: CurrencyCode) {
        val isHeld = balances.map { it?.get(currency) != null }
        combine(isHeld, currencyPeriod, attemptsOf(Request.CurrencyHistory(currency)), historyDay) { held, period, attempt, day ->
            CurrencyHistoryRequest(period, attempt, day).takeIf { held }
        }
            .distinctUntilChanged()
            .collectLatest { request ->
                if (request == null) {
                    currencyHistories.update { it - currency }
                    return@collectLatest
                }
                currencyHistories.update { it + (currency to LoadedHistory(request.period, ChartUiState.Loading, points = null)) }
                val outcome = getCurrencyHistory(currency, request.period)
                val points = (outcome as? Outcome.Success)?.value?.points
                currencyHistories.update { it + (currency to LoadedHistory(request.period, chartOf(outcome), points)) }
            }
    }

    private suspend fun chartOf(outcome: Outcome<PriceHistory>): ChartUiState = when (outcome) {
        is Outcome.Failure -> ChartUiState.Error(outcome.error)
        is Outcome.Success -> if (outcome.value.points.isEmpty()) {
            ChartUiState.Empty
        } else {
            withContext(chartDispatcher) { ChartUiState.Ready(chartModelBuilder.build(outcome.value, emptyList())) }
        }
    }

    private fun metalCard(portfolio: Portfolio, period: HistoryPeriod, refresh: Refresh?, chart: MetalChart?): MetalCardUi {
        val valuation = portfolio.summary.valuation
        // A chart answers one period (and one first purchase for "All"); another one is not shown.
        val shownChart = chart?.takeIf {
            it.period == period &&
                it.firstPurchaseDate == firstPurchaseDate(period, portfolio.purchases.map { p -> p.date })
        }
        return MetalCardUi(
            metal = portfolio.metal,
            summary = portfolio.summary.toUi(),
            price = when {
                valuation != null -> MetalPriceUi.Ready(valuation.rate)
                refresh is Refresh.Failed -> MetalPriceUi.Error(refresh.error)
                // Refreshed, yet NBRB gave no usable price: waiting longer would never end.
                refresh is Refresh.Done -> MetalPriceUi.Error(DomainError.NoData)
                else -> MetalPriceUi.Loading
            },
            chart = shownChart?.chart ?: ChartUiState.Loading,
        )
    }

    private fun currencyCard(
        currency: CurrencyCode,
        balance: BigDecimal,
        period: HistoryPeriod,
        rate: RateUiState?,
        loaded: LoadedHistory?,
    ): CurrencyCardUi {
        val perUnit = (rate as? RateUiState.Ready)?.rate?.perUnit
        val history = loaded?.takeIf { it.period == period }
        return CurrencyCardUi(
            currency = currency,
            balance = balance,
            rate = rate ?: RateUiState.Loading,
            worth = perUnit?.let { CurrencyMath.worth(balance, it) },
            deviation = perUnit?.let { now -> history?.points?.let { CurrencyMath.deviationFromAverage(now, it) } },
            chart = history?.chart ?: ChartUiState.Loading,
        )
    }

    // Every held asset counts, not only the ones the cards show.
    private fun total(
        holdings: List<Portfolio>?,
        balances: Map<CurrencyCode, BigDecimal?>?,
        refreshes: Map<MetalType, Refresh>,
        rates: Map<CurrencyCode, RateUiState>,
    ): TotalUi {
        if (holdings == null || balances == null) return TotalUi.Loading
        val total = SavingsCalculator.total(
            metals = holdings,
            currencies = CurrencyCode.entries.map {
                CurrencyHolding(it, balances[it], (rates[it] as? RateUiState.Ready)?.rate?.perUnit)
            },
        )
        val rateStillLoading = total.missingMetals.any { refreshes[it].let { r -> r == null || r == Refresh.Loading } } ||
            total.missingCurrencies.any { rates[it] !is RateUiState.Error }
        return if (rateStillLoading) TotalUi.Loading else TotalUi.Ready(total)
    }

    private fun heldMetals(holdings: List<Portfolio>?): List<MetalType> {
        val held = holdings.orEmpty().map { it.metal }.toSet()
        return MetalType.entries.filter { it in held }
    }

    private fun heldCurrencies(balances: Map<CurrencyCode, BigDecimal?>?): List<CurrencyCode> =
        CurrencyCode.entries.filter { balances?.get(it) != null }

    private fun attemptsOf(request: Request): Flow<Int> = attempts.map { it[request] ?: 0 }.distinctUntilChanged()

    private fun retry(request: Request) {
        attempts.update { it + (request to (it[request] ?: 0) + 1) }
    }

    private sealed interface Request {
        data class MetalRate(val metal: MetalType) : Request
        data class MetalHistory(val metal: MetalType) : Request
        data class CurrencyRate(val currency: CurrencyCode) : Request
        data class CurrencyHistory(val currency: CurrencyCode) : Request
    }

    private sealed interface Refresh {
        data object Loading : Refresh
        data object Done : Refresh
        data class Failed(val error: DomainError) : Refresh
    }

    private data class MetalHistoryRequest(
        val period: HistoryPeriod,
        val firstPurchaseDate: LocalDate?,
        val attempt: Int,
        val day: LocalDate,
    )

    private data class CurrencyHistoryRequest(
        val period: HistoryPeriod,
        val attempt: Int,
        val day: LocalDate,
    )

    private fun firstPurchaseDate(period: HistoryPeriod, dates: List<LocalDate>): LocalDate? =
        if (period == HistoryPeriod.ALL) dates.minOrNull() else null

    private data class MetalChart(
        val period: HistoryPeriod,
        val firstPurchaseDate: LocalDate?,
        val chart: ChartUiState,
    )

    private data class LoadedHistory(
        val period: HistoryPeriod,
        val chart: ChartUiState,
        val points: List<PricePoint>?,
    )

    private companion object {
        const val METAL_PERIOD_KEY = "dashboard_metal_period"
        const val CURRENCY_PERIOD_KEY = "dashboard_currency_period"
        const val METAL_KEY = "dashboard_metal"
        const val CURRENCY_KEY = "dashboard_currency"
        val REFRESH_AFTER: Duration = Duration.ofSeconds(30)
    }
}
