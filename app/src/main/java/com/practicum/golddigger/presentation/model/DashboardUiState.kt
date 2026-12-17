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
    val period: HistoryPeriod = HistoryPeriod.MONTH,
    val total: TotalUi = TotalUi.Loading,
    val metals: MetalCardsUi = MetalCardsUi.Loading,
    val currencies: List<CurrencyCardUi> = CurrencyCode.entries.map { CurrencyCardUi(it) },
)

@Immutable
sealed interface TotalUi {
    /** Some asset is still being read or valued: a sum now would look final while it is not. */
    data object Loading : TotalUi

    data class Ready(val total: SavingsTotal) : TotalUi
}

@Immutable
sealed interface MetalCardsUi {
    data object Loading : MetalCardsUi

    /** No purchases of any metal: the dashboard offers to add the first one. */
    data object NoPurchases : MetalCardsUi

    data class Cards(val cards: List<MetalCardUi>) : MetalCardsUi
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
    /** Amount the user holds; null when it was never set. */
    val balance: BigDecimal? = null,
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
    data class SelectPeriod(val period: HistoryPeriod) : DashboardAction
    data class RetryMetal(val metal: MetalType) : DashboardAction
    data class RetryCurrency(val currency: CurrencyCode) : DashboardAction
}
