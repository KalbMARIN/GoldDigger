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

    init {
        // Когда меняется _selectedMetal, мы переподключаемся к нужному ключу в Prefs
        _selectedMetal.flatMapLatest { metal ->
            repository.getBankPrice(metal)
        }.onEach { savedPrice ->
            _currentBankPrice.value = savedPrice
            _state.update { it.copy(bankPrice = savedPrice) }
        }.launchIn(viewModelScope)

        // 2. Авто-обновление курса НБРБ при старте (без открытия шторки)
        fetchNbRbPrice(openSheet = false)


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

    private fun fetchNbRbPrice(openSheet: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            // Форматируем даты: сегодня и 5 дней назад
            val formatter = SimpleDateFormat("yyyy-M-d", Locale.getDefault())
            val calendar = Calendar.getInstance()
            val endDate = formatter.format(calendar.time) // Сегодня
            calendar.add(Calendar.DAY_OF_YEAR, -5)
            val startDate = formatter.format(calendar.time) // 5 дней назад

            suspendRunCatching {
                repository.getMarketPrices(
                    metalId = _selectedMetal.value.id,
                    startDate = startDate,
                    endDate = endDate
                )
            }.onSuccess { response ->
                val goldData = response.findLast { it.metalId == _selectedMetal.value.id }

                _state.update { currentState ->
                    currentState.copy(
                        // Если данные нашли — обновляем текст, если нет — оставляем старый
                        nbrbPriceText = goldData?.let { String.format("%.2f", it.value) } ?: currentState.nbrbPriceText,
                        isLoading = false,
                        isPriceDialogOpen = if (openSheet) true else currentState.isPriceDialogOpen
                    )
                }
            }.onFailure { e ->
                Log.e("GOLD_DEBUG", "Ошибка: ${e.message}")
                _state.update { it.copy(isLoading = false, isPriceDialogOpen = if (openSheet) true else it.isPriceDialogOpen) }
            }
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

            GoldAction.RefreshPrices -> fetchNbRbPrice(openSheet = true)

            is GoldAction.SelectMetal -> {
                _selectedMetal.value = action.metal
                _state.update {
                    it.copy(
                        selectedMetal = action.metal,
                        marketHistory = emptyList()
                        )

                }

                // Сразу запрашиваем свежий курс для выбранного металла
                fetchNbRbPrice(openSheet = false)

                if (_state.value.isGraphView) {
                    fetchMarketHistory()
                }
            }

            is GoldAction.ChangeViewMode -> {
                _state.update { it.copy(isGraphView = action.isGraphView) }
                if (action.isGraphView) {
                    // Здесь позже вызовем загрузку истории цен Нацбанка за 30 дней или год
                    fetchMarketHistory()
                }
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
        val normalized = text.trim().replace(',', '.')
        val price = if (normalized.isEmpty()) 0.0 else normalized.toDoubleOrNull()
        if (price == null || !price.isFinite() || price < 0.0) return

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

        val weight = sheetState.weight.toPositiveAmountOrNull() ?: return
        val price = sheetState.price.toPositiveAmountOrNull() ?: return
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

    private fun fetchMarketHistory() {
        viewModelScope.launch {
            val currentMetal = _selectedMetal.value
            val formatter = SimpleDateFormat("yyyy-M-d", Locale.getDefault())
            val calendar = Calendar.getInstance()

            // 1. Форматируем даты
            val endDate = formatter.format(calendar.time) // Сегодня

            // 2. Ищем самую первую покупку для текущего металла
            val allPurchasesList = allPurchases.value // Берем текущий список из StateFlow
            val firstPurchase = allPurchasesList
                .filter { it.metalType == currentMetal.name }
                .minByOrNull { it.date } // Находим самую старую покупку

            val startDate = if (firstPurchase != null) {
                calendar.timeInMillis = firstPurchase.date
                calendar.add(Calendar.DAY_OF_YEAR, -10)
                formatter.format(calendar.time)
            } else {
                // Если покупок нет: показываем стандартные последние 30 дней
                calendar.add(Calendar.DAY_OF_YEAR, -30)
                formatter.format(calendar.time)
            }

            suspendRunCatching {
                // 2. Делаем запрос к нашему проверенному API за период
                repository.getMarketPrices(
                    metalId = currentMetal.id,
                    startDate = startDate,
                    endDate = endDate
                )
            }.onSuccess { response ->
                // 3. Кладем список точек в стейт
                _state.update { it.copy(marketHistory = response) }

                Log.d("GOLD_GRAPH", "Успешно загружено точек: ${response.size}")
            }.onFailure { e ->
                Log.e("GOLD_GRAPH", "Ошибка загрузки истории: ${e.message}")
            }
        }
    }
}
