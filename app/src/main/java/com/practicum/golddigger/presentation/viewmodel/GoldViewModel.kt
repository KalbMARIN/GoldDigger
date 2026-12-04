package com.practicum.golddigger.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.golddigger.data.local.GoldDao
import com.practicum.golddigger.data.local.GoldPrefs
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.model.id
import com.practicum.golddigger.domain.portfolio.Holding
import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.repository.GoldRepository
import com.practicum.golddigger.presentation.format.isSelectablePurchaseDate
import com.practicum.golddigger.presentation.format.purchaseMillisToLocalDate
import com.practicum.golddigger.presentation.format.toApiString
import com.practicum.golddigger.presentation.format.toUtcMillis
import com.practicum.golddigger.presentation.format.utcMillisToLocalDate
import com.practicum.golddigger.presentation.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GoldViewModel @Inject constructor(
    private val repository: GoldRepository
) : ViewModel() {

    // Состояние всего экрана
    private val _state = MutableStateFlow(GoldDiggerState())
    val state = _state.asStateFlow()

    // Поток всех покупок из базы данных
    val allPurchases = repository.getAllPurchases()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _currentBankPrice = MutableStateFlow(0.0)

    private val _selectedMetal = MutableStateFlow(MetalType.GOLD)

    private val isGraphView = MutableStateFlow(false)

    private val priceRefreshes = MutableStateFlow(0)

    private var openPriceDialogAfterRefresh = false

    init {
        // Когда меняется _selectedMetal, мы переподключаемся к нужному ключу в Prefs
        _selectedMetal.flatMapLatest { metal ->
            repository.getBankPrice(metal)
        }.onEach { savedPrice ->
            _currentBankPrice.value = savedPrice
            _state.update { it.copy(bankPrice = savedPrice) }
        }.launchIn(viewModelScope)

        viewModelScope.launch {
            combine(_selectedMetal, priceRefreshes) { metal, _ -> metal }
                .collectLatest { metal -> loadLatestPrice(metal) }
        }

        viewModelScope.launch {
            combine(_selectedMetal, isGraphView, allPurchases) { metal, graphView, purchases ->
                if (graphView) {
                    HistoryRequest(
                        metal = metal,
                        firstPurchaseDate = purchases
                            .filter { it.metalType == metal.name }
                            .minOfOrNull { it.date }
                    )
                } else {
                    null
                }
            }
                .distinctUntilChanged()
                .collectLatest { request -> loadHistory(request) }
        }


        combine(
            allPurchases,
            _currentBankPrice,
            _selectedMetal,
            _state.map { it.nbrbPrice }.distinctUntilChanged()
        ) { purchases, bankPrice, selectedMetal, nbrbPrice ->
            val holdings = purchases
                .filter { it.metalType == selectedMetal.name }
                .map { Holding(BigDecimal.valueOf(it.weight), BigDecimal.valueOf(it.priceAtBuy)) }
            PortfolioCalculator.summarize(
                holdings = holdings,
                bankBuyback = BigDecimal.valueOf(bankPrice),
                nbrb = nbrbPrice?.let(BigDecimal::valueOf)
            ).toUi()
        }.onEach { newSummary ->
            _state.update { it.copy(summary = newSummary) }
        }.launchIn(viewModelScope)
    }

    private suspend fun loadLatestPrice(metal: MetalType) {
        _state.update { it.copy(isPriceLoading = true) }

        val today = LocalDate.now()
        val endDate = today.toApiString()
        val startDate = today.minusDays(5).toApiString()

        val latestPrice = suspendRunCatching {
            repository.getMarketPrices(metalId = metal.id, startDate = startDate, endDate = endDate)
        }
            .onFailure { e -> Log.e("GOLD_RATE", "Failed to load NBRB rate: ${e.message}") }
            .getOrNull()
            ?.lastOrNull { it.metalId == metal.id }
            ?.value

        val openDialog = openPriceDialogAfterRefresh
        openPriceDialogAfterRefresh = false
        _state.update {
            it.copy(
                nbrbPrice = latestPrice ?: it.nbrbPrice,
                isPriceLoading = false,
                isPriceDialogOpen = it.isPriceDialogOpen || openDialog
            )
        }
    }

    fun onAction(action: GoldAction) {
        when (action) {
            GoldAction.OpenAddSheet -> {
                _state.update { it.copy(addSheet = it.addSheet.copy(isSheetVisible = true)) }
            }

            GoldAction.CloseAddSheet -> {
                _state.update { it.copy(addSheet = it.addSheet.copy(isSheetVisible = false)) }
            }

            is GoldAction.OnWeightChanged -> {
                _state.update { it.copy(addSheet = it.addSheet.copy(weight = action.weight)) }
            }

            is GoldAction.OnPriceChanged -> {
                _state.update { it.copy(addSheet = it.addSheet.copy(price = action.price)) }
            }

            GoldAction.SavePurchase -> saveToDb()


            is GoldAction.DeletePurchase -> {
                _state.update {
                    it.copy(
                        isDeleteDialogVisible = true,
                        purchaseToDelete = action.purchase
                    )
                }
            }

            is GoldAction.SaveBankPrice -> saveBankPrice(action.text)

            GoldAction.ClosePriceDialog -> {
                _state.update { it.copy(isPriceDialogOpen = false) }
            }

            GoldAction.OpenPriceDialog -> {
                _state.update { it.copy(isPriceDialogOpen = true) }
            }

            GoldAction.CloseDatePicker -> {
                _state.update { it.copy(addSheet = it.addSheet.copy(isDatePickerOpen = false)) }
            }

            is GoldAction.OnDateSelected -> {
                val millis = action.timestamp ?: return
                if (!isSelectablePurchaseDate(millis, LocalDate.now())) return
                _state.update {
                    it.copy(
                        addSheet = it.addSheet.copy(
                            date = utcMillisToLocalDate(millis),
                            isDatePickerOpen = false
                        )
                    )
                }
            }

            GoldAction.OpenDatePicker -> {
                _state.update { it.copy(addSheet = it.addSheet.copy(isDatePickerOpen = true)) }
            }

            GoldAction.ConfirmDelete -> {
                val purchase = _state.value.purchaseToDelete
                if (purchase != null) {
                    viewModelScope.launch {
                        repository.deletePurchase(purchase)
                        _state.update {
                            it.copy(isDeleteDialogVisible = false, purchaseToDelete = null)
                        }
                    }
                }
            }

            GoldAction.HideDeleteDialog -> {
                _state.update { it.copy(isDeleteDialogVisible = false, purchaseToDelete = null) }
            }

            GoldAction.RefreshPrices -> {
                openPriceDialogAfterRefresh = true
                priceRefreshes.update { it + 1 }
            }

            is GoldAction.SelectMetal -> {
                if (action.metal == _selectedMetal.value) return
                _state.update {
                    it.copy(
                        selectedMetal = action.metal,
                        nbrbPrice = null,
                        marketHistory = emptyList()
                    )
                }
                _selectedMetal.value = action.metal
            }

            is GoldAction.ChangeViewMode -> {
                _state.update { it.copy(isGraphView = action.isGraphView) }
                isGraphView.value = action.isGraphView
            }
        }
    }

    private fun saveBankPrice(text: String) {
        val price = when (val input = parseAmountInput(text)) {
            AmountInput.Empty -> 0.0
            AmountInput.Invalid -> return
            is AmountInput.Valid -> input.value.toDouble()
        }

        val metal = _selectedMetal.value
        _state.update { it.copy(isPriceDialogOpen = false) }
        viewModelScope.launch {
            repository.saveBankPrice(metal, price)
        }
    }

    private fun saveToDb() {
        val state = _state.value
        val sheetState = state.addSheet
        if (!sheetState.canSave) return

        val weight = sheetState.weightInput.valueOrNull?.toDouble() ?: return
        val price = sheetState.priceInput.valueOrNull?.toDouble() ?: return
        val purchase = GoldPurchaseEntity(
            weight = weight,
            priceAtBuy = price,
            date = sheetState.date.toUtcMillis(),
            metalType = state.selectedMetal.name
        )

        _state.update { it.copy(addSheet = it.addSheet.copy(isSaving = true)) }
        viewModelScope.launch {
            suspendRunCatching { repository.insertPurchase(purchase) }
                .onSuccess {
                    _state.update { it.copy(addSheet = AddGoldState(isSheetVisible = false)) }
                }
                .onFailure { e ->
                    Log.e("GOLD_DB", "Failed to save purchase: ${e.message}")
                    _state.update { it.copy(addSheet = it.addSheet.copy(isSaving = false)) }
                }
        }
    }

    private suspend fun loadHistory(request: HistoryRequest?) {
        if (request == null) {
            _state.update { it.copy(isHistoryLoading = false) }
            return
        }
        _state.update { it.copy(isHistoryLoading = true) }

        val today = LocalDate.now()
        val endDate = today.toApiString()
        val startDate = request.firstPurchaseDate
            ?.let { purchaseMillisToLocalDate(it).minusDays(10) }
            ?: today.minusDays(30)

        suspendRunCatching {
            repository.getMarketPrices(
                metalId = request.metal.id,
                startDate = startDate.toApiString(),
                endDate = endDate
            )
        }.onSuccess { response ->
            _state.update { it.copy(marketHistory = response, isHistoryLoading = false) }
        }.onFailure { e ->
            Log.e("GOLD_GRAPH", "Failed to load price history: ${e.message}")
            _state.update { it.copy(isHistoryLoading = false) }
        }
    }

    private data class HistoryRequest(
        val metal: MetalType,
        val firstPurchaseDate: Long?,
    )
}
