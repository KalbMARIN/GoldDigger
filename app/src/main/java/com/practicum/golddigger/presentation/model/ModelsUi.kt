package com.practicum.golddigger.presentation.model

import androidx.compose.runtime.Immutable
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbPriceResponse
import com.practicum.golddigger.domain.model.MetalType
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
) {
    val weightInput: AmountInput
        get() = parseAmountInput(weight)

    val priceInput: AmountInput
        get() = parseAmountInput(price)

    val canSave: Boolean
        get() = !isSaving &&
            weightInput is AmountInput.Valid &&
            priceInput is AmountInput.Valid
}

// Единое состояние всего экрана (задел на будущее)
@Immutable
data class GoldDiggerState(
    val selectedMetal: MetalType = MetalType.GOLD,
    val summary: GoldSummaryUi = GoldSummaryUi(),
    val addSheet: AddGoldState = AddGoldState(),
    val isPriceDialogOpen: Boolean = false,
    val bankPrice: Double = 0.0,
    val purchaseToDelete: GoldPurchaseEntity? = null, // Если не null — показываем диалог
    val isDeleteDialogVisible: Boolean = false,
    val nbrbPrice: Double? = null,
    val isPriceLoading: Boolean = false,
    val isHistoryLoading: Boolean = false,
    val isGraphView: Boolean = false, // false - список (справа), true - график (слева)
    val marketHistory: List<NbRbPriceResponse> = emptyList()
)