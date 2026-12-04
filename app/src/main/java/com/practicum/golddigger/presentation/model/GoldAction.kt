package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.domain.model.MetalType

sealed interface GoldAction {
    data object OpenAddSheet : GoldAction
    data object CloseAddSheet : GoldAction
    data class OnWeightChanged(val weight: String) : GoldAction
    data class OnPriceChanged(val price: String) : GoldAction
    data object SavePurchase : GoldAction
    data object OpenPriceDialog : GoldAction
    data object ClosePriceDialog : GoldAction
    data class UpdateCurrentBankPrice(val price: String) : GoldAction // Ручной ввод текущего курса
    data class DeletePurchase(val purchase: GoldPurchaseEntity) : GoldAction
    data object OpenDatePicker : GoldAction
    data object CloseDatePicker : GoldAction
    data class OnDateSelected(val timestamp: Long?) : GoldAction
    data object HideDeleteDialog : GoldAction
    data object ConfirmDelete : GoldAction
    object RefreshPrices : GoldAction
    data class SelectMetal(val metal: MetalType) : GoldAction
    data class ChangeViewMode(val isGraphView: Boolean) : GoldAction
}