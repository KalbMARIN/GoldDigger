package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.onFailure
import com.practicum.golddigger.domain.result.onSuccess
import com.practicum.golddigger.domain.usecase.AddPurchaseUseCase
import com.practicum.golddigger.domain.usecase.DeletePurchaseUseCase
import com.practicum.golddigger.domain.usecase.GetPriceHistoryUseCase
import com.practicum.golddigger.domain.usecase.ObservePortfolioUseCase
import com.practicum.golddigger.domain.usecase.RefreshMarketRateUseCase
import com.practicum.golddigger.domain.usecase.SaveBankRateUseCase
import com.practicum.golddigger.presentation.format.isSelectablePurchaseDate
import com.practicum.golddigger.presentation.format.utcMillisToLocalDate
import com.practicum.golddigger.presentation.model.AddGoldState
import com.practicum.golddigger.presentation.model.AmountInput
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.model.GoldEvent
import com.practicum.golddigger.presentation.model.GoldSummaryUi
import com.practicum.golddigger.presentation.model.parseAmountInput
import com.practicum.golddigger.presentation.model.toUi
import com.practicum.golddigger.presentation.model.valueOrNull
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GoldViewModel @Inject constructor(
    observePortfolio: ObservePortfolioUseCase,
    private val refreshMarketRate: RefreshMarketRateUseCase,
    private val getPriceHistory: GetPriceHistoryUseCase,
    private val addPurchase: AddPurchaseUseCase,
    private val deletePurchase: DeletePurchaseUseCase,
    private val saveBankRate: SaveBankRateUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val selectedMetal = MutableStateFlow(MetalType.GOLD)

    private val flags = MutableStateFlow(ScreenFlags(addSheet = newAddSheet()))

    private val refreshTicks = MutableStateFlow(0)

    private var openPriceDialogAfterRefresh = false

    private val eventChannel = Channel<GoldEvent>(Channel.BUFFERED)
    val events: Flow<GoldEvent> = eventChannel.receiveAsFlow()

    private val portfolio: StateFlow<Portfolio?> = selectedMetal
        .flatMapLatest(observePortfolio::invoke)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<GoldDiggerState> =
        combine(selectedMetal, portfolio, flags) { metal, portfolio, flags ->
            val current = portfolio?.takeIf { it.metal == metal }
            GoldDiggerState(
                selectedMetal = metal,
                purchases = current?.purchases.orEmpty(),
                summary = current?.summary?.toUi() ?: GoldSummaryUi(),
                bankRate = current?.quotes?.bankBuyback,
                nbrbRate = current?.quotes?.nbrb,
                addSheet = flags.addSheet,
                isPriceDialogOpen = flags.isPriceDialogOpen,
                purchaseToDelete = flags.purchaseToDelete,
                isPriceLoading = flags.isPriceLoading,
                isHistoryLoading = flags.isHistoryLoading,
                isGraphView = flags.isGraphView,
                priceHistory = flags.priceHistory,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, GoldDiggerState())

    init {
        viewModelScope.launch {
            combine(selectedMetal, refreshTicks) { metal, _ -> metal }
                .collectLatest(::refreshPrice)
        }

        viewModelScope.launch {
            combine(selectedMetal, flags.map { it.isGraphView }, portfolio) { metal, isGraphView, portfolio ->
                when {
                    !isGraphView -> HistoryRequest.None
                    portfolio?.metal != metal -> HistoryRequest.Waiting
                    else -> HistoryRequest.Load(metal, portfolio.purchases.minOfOrNull { it.date })
                }
            }
                .distinctUntilChanged()
                .collectLatest(::loadHistory)
        }
    }

    fun onAction(action: GoldAction) {
        when (action) {
            GoldAction.OpenAddSheet -> openAddSheet()
            GoldAction.CloseAddSheet -> updateAddSheet { it.copy(isSheetVisible = false) }
            is GoldAction.OnWeightChanged -> updateAddSheet { it.copy(weight = action.weight) }
            is GoldAction.OnPriceChanged -> updateAddSheet { it.copy(price = action.price) }
            GoldAction.OpenDatePicker -> updateAddSheet { it.copy(isDatePickerOpen = true) }
            GoldAction.CloseDatePicker -> updateAddSheet { it.copy(isDatePickerOpen = false) }
            is GoldAction.OnDateSelected -> selectDate(action.timestamp)
            GoldAction.SavePurchase -> savePurchase()

            GoldAction.OpenPriceDialog -> flags.update { it.copy(isPriceDialogOpen = true) }
            GoldAction.ClosePriceDialog -> flags.update { it.copy(isPriceDialogOpen = false) }
            is GoldAction.SaveBankPrice -> saveBankPrice(action.text)

            is GoldAction.RequestDelete -> flags.update { it.copy(purchaseToDelete = action.purchase) }
            GoldAction.HideDeleteDialog -> flags.update { it.copy(purchaseToDelete = null) }
            GoldAction.ConfirmDelete -> confirmDelete()

            GoldAction.RefreshPrices -> {
                openPriceDialogAfterRefresh = true
                refreshTicks.update { it + 1 }
            }

            is GoldAction.SelectMetal -> {
                if (action.metal == selectedMetal.value) return
                flags.update { it.copy(priceHistory = emptyList()) }
                selectedMetal.value = action.metal
            }

            is GoldAction.ChangeViewMode -> flags.update { it.copy(isGraphView = action.isGraphView) }
        }
    }

    private suspend fun refreshPrice(metal: MetalType) {
        flags.update { it.copy(isPriceLoading = true) }
        refreshMarketRate(metal).onFailure { showError(it) }
        val openDialog = openPriceDialogAfterRefresh
        openPriceDialogAfterRefresh = false
        flags.update {
            it.copy(isPriceLoading = false, isPriceDialogOpen = it.isPriceDialogOpen || openDialog)
        }
    }

    private suspend fun loadHistory(request: HistoryRequest) {
        when (request) {
            HistoryRequest.None -> flags.update { it.copy(isHistoryLoading = false) }
            HistoryRequest.Waiting -> flags.update { it.copy(isHistoryLoading = true, priceHistory = emptyList()) }
            is HistoryRequest.Load -> {
                flags.update { it.copy(isHistoryLoading = true) }
                getPriceHistory(request.metal, request.firstPurchaseDate)
                    .onSuccess { history -> flags.update { it.copy(priceHistory = history) } }
                flags.update { it.copy(isHistoryLoading = false) }
            }
        }
    }

    private fun openAddSheet() {
        updateAddSheet { sheet ->
            val untouched = sheet.weight.isEmpty() && sheet.price.isEmpty()
            val date = if (untouched) LocalDate.now(clock) else sheet.date
            sheet.copy(isSheetVisible = true, date = date)
        }
    }

    private fun selectDate(utcMillis: Long?) {
        val millis = utcMillis ?: return
        if (!isSelectablePurchaseDate(millis, LocalDate.now(clock))) return
        updateAddSheet { it.copy(date = utcMillisToLocalDate(millis), isDatePickerOpen = false) }
    }

    private fun savePurchase() {
        val sheet = flags.value.addSheet
        if (!sheet.canSave) return
        val weight = sheet.weightInput.valueOrNull ?: return
        val price = sheet.priceInput.valueOrNull ?: return
        val metal = selectedMetal.value

        updateAddSheet { it.copy(isSaving = true) }
        viewModelScope.launch {
            addPurchase(metal, weight, price, sheet.date)
                .onSuccess { flags.update { it.copy(addSheet = newAddSheet()) } }
                .onFailure { error ->
                    updateAddSheet { it.copy(isSaving = false) }
                    showError(error)
                }
        }
    }

    private fun saveBankPrice(text: String) {
        val rate = when (val input = parseAmountInput(text)) {
            AmountInput.Empty -> null
            AmountInput.Invalid -> return
            is AmountInput.Valid -> input.value
        }
        val metal = selectedMetal.value

        flags.update { it.copy(isPriceDialogOpen = false) }
        viewModelScope.launch {
            saveBankRate(metal, rate).onFailure { showError(it) }
        }
    }

    private fun confirmDelete() {
        val purchase = flags.value.purchaseToDelete ?: return
        flags.update { it.copy(purchaseToDelete = null) }
        viewModelScope.launch {
            deletePurchase(purchase).onFailure { showError(it) }
        }
    }

    private suspend fun showError(error: DomainError) {
        currentCoroutineContext().ensureActive()
        eventChannel.send(GoldEvent.ShowError(error))
    }

    private fun updateAddSheet(transform: (AddGoldState) -> AddGoldState) {
        flags.update { it.copy(addSheet = transform(it.addSheet)) }
    }

    private fun newAddSheet() = AddGoldState(date = LocalDate.now(clock))

    private data class ScreenFlags(
        val addSheet: AddGoldState,
        val isPriceDialogOpen: Boolean = false,
        val purchaseToDelete: Purchase? = null,
        val isPriceLoading: Boolean = false,
        val isHistoryLoading: Boolean = false,
        val isGraphView: Boolean = false,
        val priceHistory: List<PricePoint> = emptyList(),
    )

    private sealed interface HistoryRequest {
        data object None : HistoryRequest
        data object Waiting : HistoryRequest
        data class Load(val metal: MetalType, val firstPurchaseDate: LocalDate?) : HistoryRequest
    }
}
