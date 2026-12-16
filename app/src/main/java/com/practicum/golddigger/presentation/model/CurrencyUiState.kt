package com.practicum.golddigger.presentation.model

import androidx.compose.runtime.Immutable
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.result.DomainError
import java.math.BigDecimal

@Immutable
data class CurrencyUiState(
    val selected: CurrencyCode = CurrencyCode.USD,
    /** Amount the user holds; null when it was never set. */
    val balance: BigDecimal? = null,
    val rate: RateUiState = RateUiState.Loading,
    /** Balance in BYN at the NBRB rate; null without a balance or a rate. */
    val worth: BigDecimal? = null,
    /** Current rate against the average of [period], in percent; null when unknown. */
    val deviation: BigDecimal? = null,
    val period: HistoryPeriod = HistoryPeriod.YEAR,
    val chart: ChartUiState = ChartUiState.Loading,
    val isBalanceSheetOpen: Boolean = false,
)

@Immutable
sealed interface RateUiState {
    data object Loading : RateUiState
    data class Error(val error: DomainError) : RateUiState
    data class Ready(val rate: CurrencyRate) : RateUiState
}

sealed interface CurrencyAction {
    data class SelectCurrency(val currency: CurrencyCode) : CurrencyAction
    data class SelectPeriod(val period: HistoryPeriod) : CurrencyAction
    data object RetryRate : CurrencyAction
    data object RetryHistory : CurrencyAction
    data object OpenBalanceSheet : CurrencyAction
    data object CloseBalanceSheet : CurrencyAction
    data class SaveBalance(val text: String) : CurrencyAction
}

sealed interface CurrencyEvent {
    data class ShowError(val error: DomainError) : CurrencyEvent
}
