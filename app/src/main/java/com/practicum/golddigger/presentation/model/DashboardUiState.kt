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
    val metals: MetalsUi = MetalsUi.Loading,
    val currencies: CurrenciesUi = CurrenciesUi.Loading,
)

@Immutable
sealed interface TotalUi {
    /** Some asset is still being read or valued: a sum now would look final while it is not. */
    data object Loading : TotalUi

    data class Ready(val total: SavingsTotal) : TotalUi
}

/** The metals card: one metal at a time, picked among the metals with purchases. */
@Immutable
sealed interface MetalsUi {
    data object Loading : MetalsUi

    /** No purchases of any metal: the dashboard offers to add the first one. */
    data object NoPurchases : MetalsUi

    data class Ready(
        /** Metals with purchases, in the order of the selector. */
        val options: List<MetalType>,
        val period: HistoryPeriod,
        val card: MetalCardUi,
    ) : MetalsUi
}

/** The currencies card: one currency at a time, picked among the currencies with a balance. */
@Immutable
sealed interface CurrenciesUi {
    data object Loading : CurrenciesUi

    /** No balance in any currency: the dashboard offers to add one. */
    data object NoBalances : CurrenciesUi

    data class Ready(
        /** Currencies with a balance, in the order of the selector. */
        val options: List<CurrencyCode>,
        val period: HistoryPeriod,
        val card: CurrencyCardUi,
    ) : CurrenciesUi
}

@Immutable
data class MetalCardUi(
    val metal: MetalType,
    val summary: GoldSummaryUi,
    val price: MetalPriceUi,
    val chart: ChartUiState,
) {
    val hasError: Boolean get() = price is MetalPriceUi.Error || chart is ChartUiState.Error
}

@Immutable
sealed interface MetalPriceUi {
    data object Loading : MetalPriceUi
    data class Error(val error: DomainError) : MetalPriceUi

    /** Price a gram is valued at: the bank buyback rate when entered, otherwise NBRB. */
    data class Ready(val rate: ValuationRate) : MetalPriceUi
}

@Immutable
data class CurrencyCardUi(
    val currency: CurrencyCode,
    /** Amount the user holds. */
    val balance: BigDecimal,
    val rate: RateUiState = RateUiState.Loading,
    /** Balance in BYN at the NBRB rate; null without a balance or a rate. */
    val worth: BigDecimal? = null,
    /** Current rate against the average of the period, in percent; null when unknown. */
    val deviation: BigDecimal? = null,
    val chart: ChartUiState = ChartUiState.Loading,
) {
    val hasError: Boolean get() = rate is RateUiState.Error || chart is ChartUiState.Error
}

sealed interface DashboardAction {
    /** The screen came into view: on return after a while, rates are asked for again. */
    data object ScreenShown : DashboardAction
    data class SelectMetal(val metal: MetalType) : DashboardAction
    data class SelectMetalPeriod(val period: HistoryPeriod) : DashboardAction
    data class SelectCurrency(val currency: CurrencyCode) : DashboardAction
    data class SelectCurrencyPeriod(val period: HistoryPeriod) : DashboardAction

    /** Asks again for what failed on the metals card. */
    data object RetryMetal : DashboardAction

    /** Asks again for what failed on the currencies card. */
    data object RetryCurrency : DashboardAction
}
