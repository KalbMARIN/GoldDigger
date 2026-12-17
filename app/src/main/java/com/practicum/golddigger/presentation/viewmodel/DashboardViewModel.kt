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
import com.practicum.golddigger.presentation.model.CurrenciesUi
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
 * Start screen: the total of all savings, a metals card and a currencies card.
 *
 * Each card shows one asset at a time, picked among those the user holds, with a chart for the
 * card's own period. Rates of every held asset load in coroutines of their own, since the total
 * needs all of them; a chart loads only for the asset shown. A newer request cancels the one still
 * running, and every chart keeps the asset and period it answers, so a result never shows under
 * another choice.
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

    // The metal and currency shown: the chosen one while it is held, otherwise the first held one.
    private val selectedMetal: Flow<MetalType?> =
        combine(holdings, chosenMetal) { holdings, chosen -> pick(heldMetals(holdings), chosen) }
    private val selectedCurrency: Flow<CurrencyCode?> =
        combine(balances, chosenCurrency) { balances, chosen -> pick(heldCurrencies(balances), chosen) }

    private val attempts = MutableStateFlow<Map<Request, Int>>(emptyMap())

    /** Times the screen came back into view long enough after the last load to ask again. */
    private val returns = MutableStateFlow(0)

    /** Day the charts end on; a new day on return reloads them. */
    private val historyDay = MutableStateFlow(LocalDate.now(clock))
    private var lastLoad: Instant = clock.instant()
    private val metalRefreshes = MutableStateFlow<Map<MetalType, Refresh>>(emptyMap())
    private val metalChart = MutableStateFlow<MetalChart?>(null)
    private val currencyRates = MutableStateFlow<Map<CurrencyCode, RateUiState>>(emptyMap())
    private val currencyHistory = MutableStateFlow<LoadedHistory?>(null)

    private val metalsCard: Flow<MetalsUi> = combine(
        holdings,
        chosenMetal,
        metalPeriod,
        metalRefreshes,
        metalChart,
    ) { holdings, chosen, period, refreshes, chart ->
        // Picked here rather than from [selectedMetal], so the card never sees holdings and a
        // selection from different moments.
        val selected = pick(heldMetals(holdings), chosen)
        val shown = holdings?.firstOrNull { it.metal == selected }
        when {
            holdings == null -> MetalsUi.Loading
            shown == null -> MetalsUi.NoPurchases
            else -> MetalsUi.Ready(
                options = heldMetals(holdings),
                period = period,
                card = metalCard(shown, period, refreshes[shown.metal], chart),
            )
        }
    }

    private val currenciesCard: Flow<CurrenciesUi> = combine(
        balances,
        chosenCurrency,
        currencyPeriod,
        currencyRates,
        currencyHistory,
    ) { balances, chosen, period, rates, history ->
        val selected = pick(heldCurrencies(balances), chosen)
        val balance = selected?.let { balances?.get(it) }
        when {
            balances == null -> CurrenciesUi.Loading
            selected == null || balance == null -> CurrenciesUi.NoBalances
            else -> CurrenciesUi.Ready(
                options = heldCurrencies(balances),
                period = period,
                card = currencyCard(selected, balance, period, rates[selected], history),
            )
        }
    }

    private val totalUi: Flow<TotalUi> =
        combine(holdings, balances, metalRefreshes, currencyRates, ::total)

    val state: StateFlow<DashboardUiState> = combine(totalUi, metalsCard, currenciesCard, ::DashboardUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DashboardUiState())

    init {
        MetalType.entries.forEach { metal -> viewModelScope.launch { refreshMetalRate(metal) } }
        CurrencyCode.entries.forEach { currency -> viewModelScope.launch { loadCurrencyRate(currency) } }
        viewModelScope.launch { loadMetalHistory() }
        viewModelScope.launch { loadCurrencyHistory() }
    }

    fun onAction(action: DashboardAction) {
        when (action) {
            DashboardAction.ScreenShown -> refreshAfterReturn()
            is DashboardAction.SelectMetal -> savedStateHandle[METAL_KEY] = action.metal
            is DashboardAction.SelectMetalPeriod -> savedStateHandle[METAL_PERIOD_KEY] = action.period
            is DashboardAction.SelectCurrency -> savedStateHandle[CURRENCY_KEY] = action.currency
            is DashboardAction.SelectCurrencyPeriod -> savedStateHandle[CURRENCY_PERIOD_KEY] = action.period
            DashboardAction.RetryMetal -> {
                val card = (state.value.metals as? MetalsUi.Ready)?.card ?: return
                if (card.price is MetalPriceUi.Error) retry(Request.MetalRate(card.metal))
                if (card.chart is ChartUiState.Error) retry(Request.MetalHistory)
            }
            DashboardAction.RetryCurrency -> {
                val card = (state.value.currencies as? CurrenciesUi.Ready)?.card ?: return
                if (card.rate is RateUiState.Error) retry(Request.CurrencyRate(card.currency))
                if (card.chart is ChartUiState.Error) retry(Request.CurrencyHistory)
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

    private suspend fun loadMetalHistory() {
        val shown = combine(selectedMetal, holdings) { metal, all ->
            metal?.let { m -> all?.firstOrNull { it.metal == m }?.purchases?.map { it.date }?.let { m to it } }
        }
        combine(shown, metalPeriod, attemptsOf(Request.MetalHistory), historyDay) { shown, period, attempt, day ->
            // "All" starts at the first purchase of this metal, like on the metals screen.
            shown?.let { (metal, dates) -> MetalHistoryRequest(metal, period, firstPurchaseDate(period, dates), attempt, day) }
        }
            .distinctUntilChanged()
            .collectLatest { request ->
                if (request == null) {
                    metalChart.value = null
                    return@collectLatest
                }
                val key = MetalChart(request.metal, request.period, request.firstPurchaseDate, ChartUiState.Loading)
                metalChart.value = key
                val chart = chartOf(getPriceHistory(request.metal, request.period, request.firstPurchaseDate))
                metalChart.value = key.copy(chart = chart)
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

    private suspend fun loadCurrencyHistory() {
        combine(selectedCurrency, currencyPeriod, attemptsOf(Request.CurrencyHistory), historyDay) { currency, period, attempt, day ->
            currency?.let { CurrencyHistoryRequest(it, period, attempt, day) }
        }
            .distinctUntilChanged()
            .collectLatest { request ->
                if (request == null) {
                    currencyHistory.value = null
                    return@collectLatest
                }
                currencyHistory.value = LoadedHistory(request.currency, request.period, ChartUiState.Loading, points = null)
                val outcome = getCurrencyHistory(request.currency, request.period)
                val points = (outcome as? Outcome.Success)?.value?.points
                currencyHistory.value = LoadedHistory(request.currency, request.period, chartOf(outcome), points)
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
        // A chart answers one metal and period (and one first purchase for "All"); another is not shown.
        val shownChart = chart?.takeIf {
            it.metal == portfolio.metal &&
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
        val history = loaded?.takeIf { it.currency == currency && it.period == period }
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

    private fun <T> pick(options: List<T>, chosen: T?): T? = chosen?.takeIf { it in options } ?: options.firstOrNull()

    private fun attemptsOf(request: Request): Flow<Int> = attempts.map { it[request] ?: 0 }.distinctUntilChanged()

    private fun retry(request: Request) {
        attempts.update { it + (request to (it[request] ?: 0) + 1) }
    }

    private sealed interface Request {
        data class MetalRate(val metal: MetalType) : Request
        data object MetalHistory : Request
        data class CurrencyRate(val currency: CurrencyCode) : Request
        data object CurrencyHistory : Request
    }

    private sealed interface Refresh {
        data object Loading : Refresh
        data object Done : Refresh
        data class Failed(val error: DomainError) : Refresh
    }

    private data class MetalHistoryRequest(
        val metal: MetalType,
        val period: HistoryPeriod,
        val firstPurchaseDate: LocalDate?,
        val attempt: Int,
        val day: LocalDate,
    )

    private data class CurrencyHistoryRequest(
        val currency: CurrencyCode,
        val period: HistoryPeriod,
        val attempt: Int,
        val day: LocalDate,
    )

    private fun firstPurchaseDate(period: HistoryPeriod, dates: List<LocalDate>): LocalDate? =
        if (period == HistoryPeriod.ALL) dates.minOrNull() else null

    private data class MetalChart(
        val metal: MetalType,
        val period: HistoryPeriod,
        val firstPurchaseDate: LocalDate?,
        val chart: ChartUiState,
    )

    private data class LoadedHistory(
        val currency: CurrencyCode,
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
