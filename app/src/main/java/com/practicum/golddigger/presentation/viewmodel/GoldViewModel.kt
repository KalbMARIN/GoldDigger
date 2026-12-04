package com.practicum.golddigger.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.golddigger.data.local.GoldDao
import com.practicum.golddigger.data.local.GoldPrefs
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.GoldRepository
import com.practicum.golddigger.presentation.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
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
            _selectedMetal
        ) { purchases, bankPrice, selectedMetal ->
            val filteredPurchases = purchases.filter {
                it.metalType == selectedMetal.name
            }
            calculateSummary(filteredPurchases, bankPrice)
        }.onEach { newSummary ->
            _state.update { it.copy(summary = newSummary) }
        }.launchIn(viewModelScope)
    }

    private suspend fun loadLatestPrice(metal: MetalType) {
        _state.update { it.copy(isPriceLoading = true) }

        val formatter = SimpleDateFormat("yyyy-M-d", Locale.getDefault())
        val calendar = Calendar.getInstance()
        val endDate = formatter.format(calendar.time)
        calendar.add(Calendar.DAY_OF_YEAR, -5)
        val startDate = formatter.format(calendar.time)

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
                action.timestamp?.let { ts ->
                    val formattedDate = SimpleDateFormat("dd.MM.yyyy",
                        Locale.getDefault()).format(Date(ts)
                    )
                    _state.update {
                        it.copy(
                            addSheet = it.addSheet.copy(
                                date = ts,
                                dateText = formattedDate,
                                isDatePickerOpen = false
                            )
                        )
                    }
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

    private fun calculateSummary(
        purchases: List<GoldPurchaseEntity>,
        marketPrice: Double
    ): GoldSummaryUi {
        if (purchases.isEmpty()) return GoldSummaryUi()

        val totalWeight = purchases.sumOf { it.weight }
        val totalInvested = purchases.sumOf { it.weight * it.priceAtBuy }
        val currentWorth = if (marketPrice > 0.0) totalWeight * marketPrice else totalInvested
        val profitAmount = if (marketPrice > 0.0) currentWorth - totalInvested else 0.0
        val profitPercentage =
            if (marketPrice > 0.0 && totalInvested > 0) (profitAmount / totalInvested) * 100 else 0.0

        return GoldSummaryUi(
            totalWeight = String.format(Locale.getDefault(), "%.1f", totalWeight),
            totalInvested = String.format(Locale.getDefault(), "%.2f BYN", totalInvested),
            currentWorth = String.format(Locale.getDefault(), "%.2f BYN", currentWorth),
            profitAmount = String.format(Locale.getDefault(), "%+.2f BYN", profitAmount),
            profitPercentage = String.format(Locale.getDefault(), "%+.1f%%", profitPercentage),
            isProfit = profitAmount >= 0
        )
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
            date = sheetState.date,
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

        val formatter = SimpleDateFormat("yyyy-M-d", Locale.getDefault())
        val calendar = Calendar.getInstance()
        val endDate = formatter.format(calendar.time)
        if (request.firstPurchaseDate != null) {
            calendar.timeInMillis = request.firstPurchaseDate
            calendar.add(Calendar.DAY_OF_YEAR, -10)
        } else {
            calendar.add(Calendar.DAY_OF_YEAR, -30)
        }
        val startDate = formatter.format(calendar.time)

        suspendRunCatching {
            repository.getMarketPrices(metalId = request.metal.id, startDate = startDate, endDate = endDate)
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
