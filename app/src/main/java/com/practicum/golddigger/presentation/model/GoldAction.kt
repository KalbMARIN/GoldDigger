package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase

sealed interface GoldAction {
    data object OpenAddSheet : GoldAction
    data object CloseAddSheet : GoldAction
    data class OnWeightChanged(val weight: String) : GoldAction
    data class OnPriceChanged(val price: String) : GoldAction
    data object SavePurchase : GoldAction
    data object OpenPriceDialog : GoldAction
    data object ClosePriceDialog : GoldAction
    data class SaveBankPrice(val text: String) : GoldAction
    data class DeletePurchase(val purchase: Purchase) : GoldAction
    data class UndoDelete(val purchase: Purchase) : GoldAction
    data class DismissUndo(val purchase: Purchase) : GoldAction
    data class EditPurchase(val purchase: Purchase) : GoldAction
    data object OpenDatePicker : GoldAction
    data object CloseDatePicker : GoldAction
    data class OnDateSelected(val timestamp: Long?) : GoldAction
    data object RefreshPrices : GoldAction
    data object ScreenShown : GoldAction
    data class SelectMetal(val metal: MetalType) : GoldAction
    data class ChangeViewMode(val isGraphView: Boolean) : GoldAction
    data class SelectPeriod(val period: HistoryPeriod) : GoldAction
    data object RetryHistory : GoldAction
    data class ExportBackup(val target: String) : GoldAction
    data class ImportBackup(val source: String) : GoldAction
    data object ConfirmImport : GoldAction
    data object DismissImport : GoldAction
}