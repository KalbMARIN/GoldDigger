package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.golddigger.domain.currency.CurrencyMath
import com.practicum.golddigger.domain.history.HeldHistory
import com.practicum.golddigger.domain.history.PriceChange
import com.practicum.golddigger.domain.history.SavingsHistory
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
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.CurrencyRowUi
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalPriceUi
import com.practicum.golddigger.presentation.model.MetalRowUi
import com.practicum.golddigger.presentation.model.MetalsUi
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.TotalChangeUi
import com.practicum.golddigger.presentation.model.TotalUi
import com.practicum.golddigger.presentation.model.TrendUi
import com.practicum.golddigger.presentation.model.toUi
import dagger.hilt.android.lifecycle.HiltViewModel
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
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * Start screen: the total of all savings and a row for every metal with purchases and every
 * currency with a balance, each with how its NBRB price moved over one shared period.
 *
 * Every asset loads its rate and its history in coroutines of its own, so the rows load in
 * parallel and one failure never blocks another. A newer request cancels the one still running,
 * and every trend keeps the period it answers, so a result never shows under another period.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeHoldings: ObserveHoldingsUseCase,
    private val refreshMarketRate: RefreshMarketRateUseCase,
    private val getPriceHistory: GetPriceHistoryUseCase,
    private val observeBalance: ObserveCurrencyBalanceUseCase,
    private val getCurrencyRate: GetCurrencyRateUseCase,
    private val getCurrencyHistory: GetCurrencyHistoryUseCase,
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

    /** Day the trends end on; a new day on return reloads them. */
    private val historyDay = MutableStateFlow(LocalDate.now(clock))
    private var lastLoad: Instant = clock.instant()
    private val metalRefreshes = MutableStateFlow<Map<MetalType, Refresh>>(emptyMap())
    private val metalTrends = MutableStateFlow<Map<MetalType, LoadedTrend>>(emptyMap())
    private val currencyRates = MutableStateFlow<Map<CurrencyCode, RateUiState>>(emptyMap())
    private val currencyTrends = MutableStateFlow<Map<CurrencyCode, LoadedTrend>>(emptyMap())

    private val metalRows: Flow<MetalsUi> =
        combine(holdings, period, metalRefreshes, metalTrends) { holdings, period, refreshes, trends ->
            val held = heldMetals(holdings)
            when {
                holdings == null -> MetalsUi.Loading
                held.isEmpty() -> MetalsUi.NoPurchases
                else -> MetalsUi.Ready(
                    held.map { metal ->
                        metalRow(holdings.first { it.metal == metal }, period, refreshes[metal], trends[metal])
                    },
                )
            }
        }

    private val currencyRows: Flow<CurrenciesUi> =
        combine(balances, period, currencyRates, currencyTrends) { balances, period, rates, trends ->
            val held = heldCurrencies(balances)
            when {
                balances == null -> CurrenciesUi.Loading
                held.isEmpty() -> CurrenciesUi.NoBalances
                else -> CurrenciesUi.Ready(
                    held.map { currency ->
                        currencyRow(currency, balances.getValue(currency)!!, period, rates[currency], trends[currency])
                    },
                )
            }
        }

    private val totalUi: Flow<TotalUi> = combine(
        holdings,
        balances,
        metalRefreshes,
        currencyRates,
        combine(period, metalTrends, currencyTrends, ::Trends),
        ::total,
    )

    val state: StateFlow<DashboardUiState> = combine(totalUi, period, metalRows, currencyRows, ::DashboardUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DashboardUiState())

    init {
        MetalType.entries.forEach { metal ->
            viewModelScope.launch { refreshMetalRate(metal) }
            viewModelScope.launch { loadMetalTrend(metal) }
        }
        CurrencyCode.entries.forEach { currency ->
            viewModelScope.launch { loadCurrencyRate(currency) }
            viewModelScope.launch { loadCurrencyTrend(currency) }
        }
    }

    fun onAction(action: DashboardAction) {
        when (action) {
            DashboardAction.ScreenShown -> refreshAfterReturn()
            is DashboardAction.SelectPeriod -> savedStateHandle[PERIOD_KEY] = action.period
            is DashboardAction.RetryMetal -> {
                val row = (state.value.metals as? MetalsUi.Ready)?.rows?.firstOrNull { it.metal == action.metal } ?: return
                if (row.price is MetalPriceUi.Error) retry(Request.MetalRate(row.metal))
                if (row.trend is TrendUi.Error) retry(Request.MetalHistory(row.metal))
            }
            is DashboardAction.RetryCurrency -> {
                val row = (state.value.currencies as? CurrenciesUi.Ready)?.rows
                    ?.firstOrNull { it.currency == action.currency } ?: return
                if (row.rate is RateUiState.Error) retry(Request.CurrencyRate(row.currency))
                if (row.trend is TrendUi.Error) retry(Request.CurrencyHistory(row.currency))
            }
        }
    }

    // Back on the screen after a while: rates are asked again without hiding the ones shown, and
    // the trends are reloaded only when a new day has begun since they were loaded.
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

    private suspend fun loadMetalTrend(metal: MetalType) {
        val purchaseDates = holdings.map { all -> all?.firstOrNull { it.metal == metal }?.purchases?.map { it.date } }
        combine(purchaseDates, period, attemptsOf(Request.MetalHistory(metal)), historyDay) { dates, period, attempt, day ->
            // "All" starts at the first purchase of this metal, like on the metals screen.
            dates?.let { TrendRequest(period, firstPurchaseDate(period, it), attempt, day) }
        }
            .distinctUntilChanged()
            .collectLatest { request ->
                if (request == null) {
                    metalTrends.update { it - metal }
                    return@collectLatest
                }
                val loading = LoadedTrend(request.period, request.firstPurchaseDate, TrendUi.Loading)
                metalTrends.update { it + (metal to loading) }
                metalTrends.update { it + (metal to loaded(loading, getPriceHistory(metal, request.period, request.firstPurchaseDate))) }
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

    private suspend fun loadCurrencyTrend(currency: CurrencyCode) {
        val isHeld = balances.map { it?.get(currency) != null }
        combine(isHeld, period, attemptsOf(Request.CurrencyHistory(currency)), historyDay) { held, period, attempt, day ->
            TrendRequest(period, firstPurchaseDate = null, attempt, day).takeIf { held }
        }
            .distinctUntilChanged()
            .collectLatest { request ->
                if (request == null) {
                    currencyTrends.update { it - currency }
                    return@collectLatest
                }
                val loading = LoadedTrend(request.period, firstPurchaseDate = null, TrendUi.Loading)
                currencyTrends.update { it + (currency to loading) }
                currencyTrends.update { it + (currency to loaded(loading, getCurrencyHistory(currency, request.period))) }
            }
    }

    private fun loaded(loading: LoadedTrend, outcome: Outcome<PriceHistory>): LoadedTrend = when (outcome) {
        is Outcome.Failure -> loading.copy(trend = TrendUi.Error(outcome.error))
        is Outcome.Success -> {
            val points = outcome.value.points
            if (points.isEmpty()) {
                loading.copy(trend = TrendUi.Empty)
            } else {
                val values = points.map { it.pricePerGram }
                loading.copy(trend = TrendUi.Ready(sample(values, MAX_TREND_POINTS), PriceChange.percent(points)), prices = points)
            }
        }
    }

    private fun metalRow(portfolio: Portfolio, period: HistoryPeriod, refresh: Refresh?, loaded: LoadedTrend?): MetalRowUi {
        val valuation = portfolio.summary.valuation
        val trend = loaded?.answering(period, portfolio)
        return MetalRowUi(
            metal = portfolio.metal,
            summary = portfolio.summary.toUi(),
            price = when {
                valuation != null -> MetalPriceUi.Ready(valuation.rate)
                refresh is Refresh.Failed -> MetalPriceUi.Error(refresh.error)
                // Refreshed, yet NBRB gave no usable price: waiting longer would never end.
                refresh is Refresh.Done -> MetalPriceUi.Error(DomainError.NoData)
                else -> MetalPriceUi.Loading
            },
            trend = trend?.trend ?: TrendUi.Loading,
        )
    }

    private fun currencyRow(
        currency: CurrencyCode,
        balance: BigDecimal,
        period: HistoryPeriod,
        rate: RateUiState?,
        loaded: LoadedTrend?,
    ): CurrencyRowUi {
        val perUnit = (rate as? RateUiState.Ready)?.rate?.perUnit
        return CurrencyRowUi(
            currency = currency,
            balance = balance,
            rate = rate ?: RateUiState.Loading,
            worth = perUnit?.let { CurrencyMath.worth(balance, it) },
            trend = loaded?.answering(period)?.trend ?: TrendUi.Loading,
        )
    }

    // Every held asset counts, whatever the trends show.
    private fun total(
        holdings: List<Portfolio>?,
        balances: Map<CurrencyCode, BigDecimal?>?,
        refreshes: Map<MetalType, Refresh>,
        rates: Map<CurrencyCode, RateUiState>,
        trends: Trends,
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
        return if (rateStillLoading) TotalUi.Loading else TotalUi.Ready(total, totalChange(holdings, balances, trends))
    }

    // Prices of every held asset over the period; one missing would leave its value out unseen.
    private fun totalChange(holdings: List<Portfolio>, balances: Map<CurrencyCode, BigDecimal?>, trends: Trends): TotalChangeUi {
        val held = holdings.filter { it.summary.totalWeight.signum() > 0 }.map { portfolio ->
            portfolio.summary.totalWeight to trends.metals[portfolio.metal]?.answering(trends.period, portfolio)
        } + heldCurrencies(balances).map { currency ->
            balances.getValue(currency)!! to trends.currencies[currency]?.answering(trends.period)
        }
        if (held.isEmpty()) return TotalChangeUi.Unavailable
        if (held.any { (_, loaded) -> loaded == null || loaded.trend == TrendUi.Loading }) return TotalChangeUi.Loading
        val histories = held.map { (amount, loaded) -> HeldHistory(amount, loaded?.prices ?: return TotalChangeUi.Unavailable) }
        val series = SavingsHistory.series(histories)
        val change = SavingsHistory.change(series) ?: return TotalChangeUi.Unavailable
        return TotalChangeUi.Ready(change.amount, change.percent, sample(series.map { it.value }, MAX_TOTAL_BARS))
    }

    // A trend answers one period (and one first purchase for "All"); another one is not used.
    private fun LoadedTrend.answering(period: HistoryPeriod, portfolio: Portfolio): LoadedTrend? = takeIf {
        it.period == period && it.firstPurchaseDate == firstPurchaseDate(period, portfolio.purchases.map { p -> p.date })
    }

    private fun LoadedTrend.answering(period: HistoryPeriod): LoadedTrend? = takeIf { it.period == period }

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

    private fun firstPurchaseDate(period: HistoryPeriod, dates: List<LocalDate>): LocalDate? =
        if (period == HistoryPeriod.ALL) dates.minOrNull() else null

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

    private data class TrendRequest(
        val period: HistoryPeriod,
        val firstPurchaseDate: LocalDate?,
        val attempt: Int,
        val day: LocalDate,
    )

    private data class LoadedTrend(
        val period: HistoryPeriod,
        val firstPurchaseDate: LocalDate?,
        val trend: TrendUi,
        /** Every NBRB price of the period, for the total; null until they are loaded. */
        val prices: List<PricePoint>? = null,
    )

    private data class Trends(
        val period: HistoryPeriod,
        val metals: Map<MetalType, LoadedTrend>,
        val currencies: Map<CurrencyCode, LoadedTrend>,
    )

    private companion object {
        const val PERIOD_KEY = "dashboard_period"
        val REFRESH_AFTER: Duration = Duration.ofSeconds(30)

        /** A row's chart is a few dozen pixels wide: more points than this draw nothing new. */
        const val MAX_TREND_POINTS = 120

        /** Bars under the total; thinner ones would not tell more. */
        const val MAX_TOTAL_BARS = 24

        /** Every n-th value, always keeping the last one, which the change ends on. */
        fun sample(values: List<BigDecimal>, max: Int): List<BigDecimal> {
            if (values.size <= max) return values
            val step = (values.size + max - 1) / max
            val sampled = values.filterIndexed { index, _ -> index % step == 0 }
            return if ((values.size - 1) % step == 0) sampled else sampled + values.last()
        }
    }
}
