package com.practicum.golddigger.presentation.model

import androidx.compose.runtime.Immutable
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbPriceResponse
import com.practicum.golddigger.domain.model.MetalType

@Immutable
data class GoldSummaryUi(
    val totalWeight: String = "0.00",
    val totalInvested: String = "0.00 BYN",
    val currentWorth: String = "0.00 BYN",
    val profitAmount: String = "0.00 BYN",
    val profitPercentage: String = "0%",
    val isProfit: Boolean = true // Для выбора цвета: зеленый или красный
)

@Immutable
data class AddGoldState(
    val weight: String = "",
    val price: String = "",
    val date: Long = System.currentTimeMillis(),
    val dateText: String = "Today",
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