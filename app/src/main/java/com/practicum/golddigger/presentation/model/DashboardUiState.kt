package com.practicum.golddigger.presentation.model

import androidx.compose.runtime.Immutable
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.portfolio.SavingsTotal
import com.practicum.golddigger.domain.portfolio.ValuationRate
import com.practicum.golddigger.domain.result.DomainError
import java.math.BigDecimal

@Immutable
data class DashboardUiState(
    val total: TotalUi = TotalUi.Loading,
    /** Period of every trend on the screen. */
    val period: HistoryPeriod = HistoryPeriod.MONTH,
    val metals: MetalsUi = MetalsUi.Loading,
    val currencies: CurrenciesUi = CurrenciesUi.Loading,
)

@Immutable
sealed interface TotalUi {
    /** Some asset is still being read or valued: a sum now would look final while it is not. */
    data object Loading : TotalUi

    data class Ready(
        val total: SavingsTotal,
        /** How the prices moved the value of what is held over the period. */
        val change: TotalChangeUi = TotalChangeUi.Loading,
    ) : TotalUi
}

@Immutable
sealed interface TotalChangeUi {
    data object Loading : TotalChangeUi

    /** Some held asset has no prices for the period: a change of the rest would mislead. */
    data object Unavailable : TotalChangeUi

    data class Ready(
        /** In BYN, from the first day of the period to the last. */
        val amount: BigDecimal,
        val percent: BigDecimal,
        /** Value of the savings over the period, a few dozen days at most, oldest first. */
        val bars: List<BigDecimal>,
    ) : TotalChangeUi
}

/** A row for every metal with purchases. */
@Immutable
sealed interface MetalsUi {
    data object Loading : MetalsUi

    /** No purchases of any metal: the dashboard offers to add the first one. */
    data object NoPurchases : MetalsUi

    data class Ready(val rows: List<MetalRowUi>) : MetalsUi
}

/** A row for every currency with a balance. */
@Immutable
sealed interface CurrenciesUi {
    data object Loading : CurrenciesUi

    /** No balance in any currency: the dashboard offers to add one. */
    data object NoBalances : CurrenciesUi

    data class Ready(val rows: List<CurrencyRowUi>) : CurrenciesUi
}

@Immutable
data class MetalRowUi(
    val metal: MetalType,
    val summary: GoldSummaryUi,
    val price: MetalPriceUi,
    val trend: TrendUi,
) {
    val hasError: Boolean get() = price is MetalPriceUi.Error || trend is TrendUi.Error
}

@Immutable
sealed interface MetalPriceUi {
    data object Loading : MetalPriceUi
    data class Error(val error: DomainError) : MetalPriceUi

    /** Price a gram is valued at: the bank buyback rate when entered, otherwise NBRB. */
    data class Ready(val rate: ValuationRate) : MetalPriceUi
}

@Immutable
data class CurrencyRowUi(
    val currency: CurrencyCode,
    /** Amount the user holds. */
    val balance: BigDecimal,
    val rate: RateUiState = RateUiState.Loading,
    /** Balance in BYN at the NBRB rate; null without a rate. */
    val worth: BigDecimal? = null,
    val trend: TrendUi = TrendUi.Loading,
) {
    val hasError: Boolean get() = rate is RateUiState.Error || trend is TrendUi.Error
}

/** How the NBRB price moved over the period: the points of a small chart and the change. */
@Immutable
sealed interface TrendUi {
    data object Loading : TrendUi

    /** NBRB has no prices for the period. */
    data object Empty : TrendUi

    data class Error(val error: DomainError) : TrendUi

    data class Ready(
        val points: List<BigDecimal>,
        /** From the first point to the last, in percent; null when it cannot be told. */
        val change: BigDecimal?,
    ) : TrendUi
}

sealed interface DashboardAction {
    /** The screen came into view: on return after a while, rates are asked for again. */
    data object ScreenShown : DashboardAction
    data class SelectPeriod(val period: HistoryPeriod) : DashboardAction
    data class RetryMetal(val metal: MetalType) : DashboardAction
    data class RetryCurrency(val currency: CurrencyCode) : DashboardAction
}
