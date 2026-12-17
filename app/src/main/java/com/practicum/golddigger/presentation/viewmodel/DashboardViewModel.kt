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
import com.practicum.golddigger.presentation.model.CurrencyCardUi
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalCardUi
import com.practicum.golddigger.presentation.model.MetalCardsUi
import com.practicum.golddigger.presentation.model.MetalPriceUi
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
 * Start screen: every asset with its value and a chart for one shared period.
 *
 * Each asset loads its rate and its history in a coroutine of its own, so the cards load in
 * parallel and one failure never blocks another. A newer request cancels the one still running,
 * and every chart keeps the period it answers, so a result never shows under another period.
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

    private val period: StateFlow<HistoryPeriod> = savedStateHandle.getStateFlow(PERIOD_KEY, HistoryPeriod.MONTH)

    /** Metals with purchases; null until they are read. */
    private val holdings: StateFlow<List<Portfolio>?> = observeHoldings()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Balance of every currency; null until all of them are read. */
    private val balances: StateFlow<Map<CurrencyCode, BigDecimal?>?> =
        combine(CurrencyCode.entries.map { observeBalance(it) }) { CurrencyCode.entries.zip(it).toMap() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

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

    val state: StateFlow<DashboardUiState> = combine(
        period,
        holdings,
        balances,
        combine(metalRefreshes, metalCharts, ::MetalLoads),
        combine(currencyRates, currencyHistories, ::CurrencyLoads),
    ) { period, holdings, balances, metalLoads, currencyLoads ->
        val currencies = CurrencyCode.entries.map { currencyCard(it, balances?.get(it), period, currencyLoads) }
        DashboardUiState(
            period = period,
            total = total(holdings, balances, currencies, metalLoads),
            metals = when {
                holdings == null -> MetalCardsUi.Loading
                holdings.isEmpty() -> MetalCardsUi.NoPurchases
                else -> MetalCardsUi.Cards(holdings.map { metalCard(it, period, metalLoads) })
            },
            currencies = currencies,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DashboardUiState())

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
            is DashboardAction.SelectPeriod -> savedStateHandle[PERIOD_KEY] = action.period
            is DashboardAction.RetryMetal -> {
                val card = (state.value.metals as? MetalCardsUi.Cards)?.cards?.firstOrNull { it.metal == action.metal }
                if (card?.price is MetalPriceUi.Error) retry(Request.MetalRate(action.metal))
                if (card?.chart is ChartUiState.Error) retry(Request.MetalHistory(action.metal))
            }
            is DashboardAction.RetryCurrency -> {
                if (currencyRates.value[action.currency] is RateUiState.Error) retry(Request.CurrencyRate(action.currency))
                if (currencyHistories.value[action.currency]?.chart is ChartUiState.Error) {
                    retry(Request.CurrencyHistory(action.currency))
                }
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
        combine(purchaseDates, period, attemptsOf(Request.MetalHistory(metal)), historyDay) { dates, period, attempt, day ->
            // "All" starts at the first purchase of this metal, like on the metals screen.
            dates?.let { MetalHistoryRequest(period, firstPurchaseDate(period, it), attempt, day) }
        }
            .distinctUntilChanged()
            .collectLatest { request ->
                if (request == null) {
                    metalCharts.update { it - metal }
                    return@collectLatest
                }
                metalCharts.update { it + (metal to MetalChart(request.period, request.firstPurchaseDate, ChartUiState.Loading)) }
                val chart = chartOf(getPriceHistory(metal, request.period, request.firstPurchaseDate))
                metalCharts.update { it + (metal to MetalChart(request.period, request.firstPurchaseDate, chart)) }
            }
    }

    private suspend fun loadCurrencyRate(currency: CurrencyCode) {
        combine(attemptsOf(Request.CurrencyRate(currency)), returns, ::Pair).collectLatest {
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
        combine(period, attemptsOf(Request.CurrencyHistory(currency)), historyDay, ::Triple).collectLatest { (period, _, _) ->
            currencyHistories.update { it + (currency to LoadedHistory(period, ChartUiState.Loading, points = null)) }
            val outcome = getCurrencyHistory(currency, period)
            val points = (outcome as? Outcome.Success)?.value?.points
            currencyHistories.update { it + (currency to LoadedHistory(period, chartOf(outcome), points)) }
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

    private fun metalCard(portfolio: Portfolio, period: HistoryPeriod, loads: MetalLoads): MetalCardUi {
        val refresh = loads.refreshes[portfolio.metal]
        val valuation = portfolio.summary.valuation
        // A chart answers one period (and one first purchase for "All"); another one is not shown.
        val chart = loads.charts[portfolio.metal]?.takeIf {
            it.period == period && it.firstPurchaseDate == firstPurchaseDate(period, portfolio.purchases.map { p -> p.date })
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
            chart = chart?.chart ?: ChartUiState.Loading,
        )
    }

    private fun currencyCard(
        currency: CurrencyCode,
        balance: BigDecimal?,
        period: HistoryPeriod,
        loads: CurrencyLoads,
    ): CurrencyCardUi {
        val rate = loads.rates[currency] ?: RateUiState.Loading
        val perUnit = (rate as? RateUiState.Ready)?.rate?.perUnit
        val history = loads.histories[currency]?.takeIf { it.period == period }
        return CurrencyCardUi(
            currency = currency,
            balance = balance,
            rate = rate,
            worth = if (balance != null && perUnit != null) CurrencyMath.worth(balance, perUnit) else null,
            deviation = perUnit?.let { now -> history?.points?.let { CurrencyMath.deviationFromAverage(now, it) } },
            chart = history?.chart ?: ChartUiState.Loading,
        )
    }

    private fun total(
        holdings: List<Portfolio>?,
        balances: Map<CurrencyCode, BigDecimal?>?,
        currencies: List<CurrencyCardUi>,
        metalLoads: MetalLoads,
    ): TotalUi {
        if (holdings == null || balances == null) return TotalUi.Loading
        val total = SavingsCalculator.total(
            metals = holdings,
            currencies = currencies.map {
                CurrencyHolding(it.currency, it.balance, (it.rate as? RateUiState.Ready)?.rate?.perUnit)
            },
        )
        val rateStillLoading = total.missingMetals.any { metalLoads.refreshes[it].let { r -> r == null || r == Refresh.Loading } } ||
            total.missingCurrencies.any { currency -> currencies.first { it.currency == currency }.rate !is RateUiState.Error }
        return if (rateStillLoading) TotalUi.Loading else TotalUi.Ready(total)
    }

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

    private data class MetalLoads(
        val refreshes: Map<MetalType, Refresh>,
        val charts: Map<MetalType, MetalChart>,
    )

    private data class CurrencyLoads(
        val rates: Map<CurrencyCode, RateUiState>,
        val histories: Map<CurrencyCode, LoadedHistory>,
    )

    private companion object {
        const val PERIOD_KEY = "dashboard_period"
        val REFRESH_AFTER: Duration = Duration.ofSeconds(30)
    }
}
