package com.practicum.golddigger.presentation.model

import androidx.compose.runtime.Immutable
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.portfolio.RateSource
import java.math.BigDecimal
import java.time.LocalDate

enum class ProfitTrend { GAIN, LOSS, NEUTRAL }

@Immutable
data class GoldSummaryUi(
    val totalWeight: BigDecimal = BigDecimal.ZERO,
    val totalInvested: BigDecimal = BigDecimal.ZERO,
    val averagePrice: BigDecimal? = null,
    val currentWorth: BigDecimal? = null,
    val profit: BigDecimal? = null,
    val profitPercent: BigDecimal? = null,
    val rateSource: RateSource? = null,
    val trend: ProfitTrend = ProfitTrend.NEUTRAL,
)

@Immutable
data class AddGoldState(
    val weight: String = "",
    val price: String = "",
    val date: LocalDate = LocalDate.now(),
    val isSheetVisible: Boolean = false,
    val isDatePickerOpen: Boolean = false,
    val isSaving: Boolean = false,
    val editing: Purchase? = null,
) {
    val isEditing: Boolean
        get() = editing != null

    val weightInput: AmountInput
        get() = parseAmountInput(weight)

    val priceInput: AmountInput
        get() = parseAmountInput(price)

    val canSave: Boolean
        get() = !isSaving &&
            weightInput is AmountInput.Valid &&
            priceInput is AmountInput.Valid
}

@Immutable
data class GoldDiggerState(
    val selectedMetal: MetalType = MetalType.GOLD,
    val purchases: List<Purchase> = emptyList(),
    val summary: GoldSummaryUi = GoldSummaryUi(),
    val bankRate: BigDecimal? = null,
    val nbrbRate: BigDecimal? = null,
    val addSheet: AddGoldState = AddGoldState(),
    val isPriceDialogOpen: Boolean = false,
    val isPriceLoading: Boolean = false,
    val isGraphView: Boolean = false,
    val chartPeriod: HistoryPeriod = HistoryPeriod.ALL,
    val chart: ChartUiState = ChartUiState.Loading,
    val pendingUndo: Purchase? = null,
    val importPrompt: ImportPrompt? = null,
)

/**
 * Confirmation shown before an import: purchases in the file, how many of them are new, and the
 * currency balances that will replace the current ones.
 */
data class ImportPrompt(
    val total: Int,
    val newCount: Int,
    val balances: Map<CurrencyCode, BigDecimal> = emptyMap(),
)
