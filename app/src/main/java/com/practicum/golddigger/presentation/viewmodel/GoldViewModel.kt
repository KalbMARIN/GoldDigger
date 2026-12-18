package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.golddigger.domain.dispatcher.DefaultDispatcher
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.onFailure
import com.practicum.golddigger.domain.result.onSuccess
import com.practicum.golddigger.domain.usecase.AddPurchaseUseCase
import com.practicum.golddigger.domain.usecase.DeletePurchaseUseCase
import com.practicum.golddigger.domain.usecase.ExportBackupUseCase
import com.practicum.golddigger.domain.usecase.GetPriceHistoryUseCase
import com.practicum.golddigger.domain.usecase.ImportBackupUseCase
import com.practicum.golddigger.domain.usecase.ImportPreview
import com.practicum.golddigger.domain.usecase.ObservePortfolioUseCase
import com.practicum.golddigger.domain.usecase.PrepareImportUseCase
import com.practicum.golddigger.domain.usecase.RefreshMarketRateUseCase
import com.practicum.golddigger.domain.usecase.RestorePurchaseUseCase
import com.practicum.golddigger.domain.usecase.SaveBankRateUseCase
import com.practicum.golddigger.domain.usecase.UpdatePurchaseUseCase
import com.practicum.golddigger.presentation.chart.ChartModelBuilder
import com.practicum.golddigger.presentation.format.isSelectablePurchaseDate
import com.practicum.golddigger.presentation.format.utcMillisToLocalDate
import com.practicum.golddigger.presentation.model.AddGoldState
import com.practicum.golddigger.presentation.model.AmountInput
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.model.GoldEvent
import com.practicum.golddigger.presentation.model.GoldSummaryUi
import com.practicum.golddigger.presentation.model.ImportPrompt
import com.practicum.golddigger.presentation.model.parseAmountInput
import com.practicum.golddigger.presentation.model.rateInputText
import com.practicum.golddigger.presentation.model.toUi
import com.practicum.golddigger.presentation.model.valueOrNull
import com.practicum.golddigger.presentation.navigation.metalsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class GoldViewModel @Inject constructor(
    observePortfolio: ObservePortfolioUseCase,
    private val refreshMarketRate: RefreshMarketRateUseCase,
    private val getPriceHistory: GetPriceHistoryUseCase,
    private val addPurchase: AddPurchaseUseCase,
    private val deletePurchase: DeletePurchaseUseCase,
    private val updatePurchase: UpdatePurchaseUseCase,
    private val restorePurchase: RestorePurchaseUseCase,
    private val saveBankRate: SaveBankRateUseCase,
    private val exportBackup: ExportBackupUseCase,
    private val prepareImport: PrepareImportUseCase,
    private val importBackup: ImportBackupUseCase,
    private val clock: Clock,
    private val chartModelBuilder: ChartModelBuilder,
    @DefaultDispatcher private val chartDispatcher: CoroutineDispatcher,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val selectedMetal: StateFlow<MetalType> =
        savedStateHandle.getStateFlow(SELECTED_METAL_KEY, savedStateHandle.metalsRoute().metal)

    private val flags = MutableStateFlow(ScreenFlags(addSheet = newAddSheet()))

    private val refreshTicks = MutableStateFlow(0)

    private val chartPeriod = MutableStateFlow(HistoryPeriod.ALL)

    private val historyRetries = MutableStateFlow(0)

    // The day rates and history were asked for: a new one asks again, so a screen kept in memory
    // overnight does not stop at yesterday.
    private val day = MutableStateFlow(LocalDate.now(clock))

    private val history = MutableStateFlow<HistoryState>(HistoryState.Loading)

    private var openPriceDialogAfterRefresh = false

    private val eventChannel = Channel<GoldEvent>(Channel.BUFFERED)
    val events: Flow<GoldEvent> = eventChannel.receiveAsFlow()

    private val portfolio: StateFlow<Portfolio?> = observePortfolio(selectedMetal)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val chart: StateFlow<ChartUiState> =
        combine(history, portfolio.map { it?.toChartInputs() }.distinctUntilChanged()) { history, inputs ->
            history to inputs
        }
            .mapLatest { (history, inputs) -> chartState(history, inputs) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, ChartUiState.Loading)

    val state: StateFlow<GoldDiggerState> =
        combine(selectedMetal, portfolio, flags, chartPeriod, chart) { metal, portfolio, flags, period, chart ->
            GoldDiggerState(
                selectedMetal = portfolio?.metal ?: metal,
                purchases = portfolio?.purchases.orEmpty(),
                summary = portfolio?.summary?.toUi() ?: GoldSummaryUi(),
                bankRate = portfolio?.quotes?.bankBuyback,
                nbrbRate = portfolio?.quotes?.nbrb,
                addSheet = flags.addSheet,
                isPriceDialogOpen = flags.isPriceDialogOpen,
                isPriceLoading = flags.isPriceLoading,
                isGraphView = flags.isGraphView,
                pendingUndo = flags.pendingUndo,
                importPrompt = flags.importPreview?.let {
                    ImportPrompt(total = it.total, newCount = it.newCount, balances = it.currencyBalances)
                },
                chartPeriod = period,
                chart = chart,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, GoldDiggerState(selectedMetal = selectedMetal.value))

    init {
        viewModelScope.launch {
            combine(selectedMetal, refreshTicks, day) { metal, _, _ -> metal }
                .collectLatest(::refreshPrice)
        }

        viewModelScope.launch {
            combine(
                selectedMetal,
                flags.map { it.isGraphView },
                portfolio,
                chartPeriod,
                combine(historyRetries, day, ::Pair),
            ) { metal, isGraphView, portfolio, period, (retries, day) ->
                when {
                    !isGraphView -> HistoryRequest.Hidden
                    portfolio?.metal != metal -> HistoryRequest.Waiting
                    else -> HistoryRequest.Load(
                        metal = metal,
                        period = period,
                        firstPurchaseDate = portfolio.purchases
                            .takeIf { period == HistoryPeriod.ALL }
                            ?.minOfOrNull { it.date },
                        attempt = retries,
                        day = day,
                    )
                }
            }
                .filter { it != HistoryRequest.Hidden }
                .distinctUntilChanged()
                .collectLatest(::loadHistory)
        }
    }

    fun onAction(action: GoldAction) {
        when (action) {
            GoldAction.OpenAddSheet -> openAddSheet()
            GoldAction.CloseAddSheet -> closeAddSheet()
            is GoldAction.OnWeightChanged -> updateAddSheet { it.copy(weight = action.weight) }
            is GoldAction.OnPriceChanged -> updateAddSheet { it.copy(price = action.price) }
            GoldAction.OpenDatePicker -> updateAddSheet { it.copy(isDatePickerOpen = true) }
            GoldAction.CloseDatePicker -> updateAddSheet { it.copy(isDatePickerOpen = false) }
            is GoldAction.OnDateSelected -> selectDate(action.timestamp)
            GoldAction.SavePurchase -> savePurchase()

            GoldAction.OpenPriceDialog -> flags.update { it.copy(isPriceDialogOpen = true) }
            GoldAction.ClosePriceDialog -> flags.update { it.copy(isPriceDialogOpen = false) }
            is GoldAction.SaveBankPrice -> saveBankPrice(action.text)

            is GoldAction.DeletePurchase -> delete(action.purchase)
            is GoldAction.UndoDelete -> restore(action.purchase)
            is GoldAction.DismissUndo -> dismissUndo(action.purchase)
            is GoldAction.EditPurchase -> openEditSheet(action.purchase)

            GoldAction.ScreenShown -> refreshDay()

            GoldAction.RefreshPrices -> {
                openPriceDialogAfterRefresh = true
                refreshTicks.update { it + 1 }
            }

            is GoldAction.SelectMetal -> {
                if (action.metal == selectedMetal.value) return
                savedStateHandle[SELECTED_METAL_KEY] = action.metal
            }

            is GoldAction.ChangeViewMode -> flags.update { it.copy(isGraphView = action.isGraphView) }
            is GoldAction.SelectPeriod -> chartPeriod.value = action.period
            GoldAction.RetryHistory -> historyRetries.update { it + 1 }

            is GoldAction.ExportBackup -> export(BackupLocation(action.target))
            is GoldAction.ImportBackup -> previewImport(BackupLocation(action.source))
            GoldAction.ConfirmImport -> confirmImport()
            GoldAction.DismissImport -> flags.update { it.copy(importPreview = null) }
        }
    }

    private suspend fun refreshPrice(metal: MetalType) {
        flags.update { it.copy(isPriceLoading = true) }
        val outcome = refreshMarketRate(metal).onFailure { showError(it) }
        val openDialog = openPriceDialogAfterRefresh && outcome is Outcome.Success
        openPriceDialogAfterRefresh = false
        flags.update {
            it.copy(isPriceLoading = false, isPriceDialogOpen = it.isPriceDialogOpen || openDialog)
        }
    }

    private suspend fun loadHistory(request: HistoryRequest) {
        history.value = HistoryState.Loading
        if (request !is HistoryRequest.Load) return
        history.value = when (val outcome = getPriceHistory(request.metal, request.period, request.firstPurchaseDate)) {
            is Outcome.Success -> HistoryState.Loaded(request.metal, outcome.value)
            is Outcome.Failure -> HistoryState.Failed(outcome.error)
        }
    }

    private suspend fun chartState(history: HistoryState, inputs: ChartInputs?): ChartUiState = when (history) {
        HistoryState.Loading -> ChartUiState.Loading
        is HistoryState.Failed -> ChartUiState.Error(history.error)
        is HistoryState.Loaded -> when {
            inputs == null || inputs.metal != history.metal -> ChartUiState.Loading
            history.history.points.isEmpty() -> ChartUiState.Empty
            else -> withContext(chartDispatcher) {
                ChartUiState.Ready(chartModelBuilder.build(history.history, inputs.purchases, inputs.averagePrice))
            }
        }
    }

    private fun Portfolio.toChartInputs() = ChartInputs(metal, purchases, summary.averagePrice)

    private fun openAddSheet() {
        updateAddSheet { sheet ->
            val untouched = sheet.weight.isEmpty() && sheet.price.isEmpty()
            val date = if (untouched) LocalDate.now(clock) else sheet.date
            sheet.copy(isSheetVisible = true, date = date)
        }
    }

    // An unsaved new purchase is put aside while another one is edited and comes back afterwards.
    private fun openEditSheet(purchase: Purchase) {
        flags.update {
            it.copy(
                draft = if (it.addSheet.isEditing) it.draft else it.addSheet.copy(isSheetVisible = false),
                addSheet = AddGoldState(
                    weight = rateInputText(purchase.weightGrams),
                    price = rateInputText(purchase.pricePerGram),
                    date = purchase.date,
                    isSheetVisible = true,
                    editing = purchase,
                ),
            )
        }
    }

    private fun closeAddSheet() {
        if (flags.value.addSheet.isEditing) {
            flags.update(::finishEditing)
        } else {
            updateAddSheet { it.copy(isSheetVisible = false) }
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
        refreshDay()

        updateAddSheet { it.copy(isSaving = true) }
        viewModelScope.launch {
            val editing = sheet.editing
            val outcome = if (editing != null) {
                updatePurchase(editing.copy(weightGrams = weight, pricePerGram = price, date = sheet.date))
            } else {
                addPurchase(metal, weight, price, sheet.date)
            }
            outcome
                .onSuccess {
                    flags.update { if (editing != null) finishEditing(it) else it.copy(addSheet = newAddSheet()) }
                }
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

    private fun delete(purchase: Purchase) {
        viewModelScope.launch {
            deletePurchase(purchase)
                .onSuccess { flags.update { it.copy(pendingUndo = purchase) } }
                .onFailure { showError(it) }
        }
    }

    private fun dismissUndo(purchase: Purchase) {
        flags.update { if (it.pendingUndo == purchase) it.copy(pendingUndo = null) else it }
    }

    private fun restore(purchase: Purchase) {
        dismissUndo(purchase)
        viewModelScope.launch {
            restorePurchase(purchase).onFailure { showError(it) }
        }
    }

    private fun export(target: BackupLocation) {
        viewModelScope.launch {
            exportBackup(target)
                .onSuccess { eventChannel.send(GoldEvent.BackupExported(it)) }
                .onFailure { showError(it) }
        }
    }

    private fun previewImport(source: BackupLocation) {
        viewModelScope.launch {
            prepareImport(source)
                .onSuccess { preview ->
                    if (preview.newCount == 0 && preview.currencyBalances.isEmpty()) {
                        eventChannel.send(GoldEvent.NothingToImport(preview.total))
                    } else {
                        flags.update { it.copy(importPreview = preview) }
                    }
                }
                .onFailure { showError(it) }
        }
    }

    private fun confirmImport() {
        val preview = flags.value.importPreview ?: return
        flags.update { it.copy(importPreview = null) }
        viewModelScope.launch {
            importBackup(preview)
                .onSuccess { eventChannel.send(GoldEvent.BackupImported(it.addedPurchases, it.balances)) }
                .onFailure { showError(it) }
        }
    }

    private suspend fun showError(error: DomainError) {
        currentCoroutineContext().ensureActive()
        eventChannel.send(GoldEvent.ShowError(error))
    }

    private fun updateAddSheet(transform: (AddGoldState) -> AddGoldState) {
        flags.update { it.copy(addSheet = transform(it.addSheet)) }
    }

    private fun refreshDay() {
        day.value = LocalDate.now(clock)
    }

    private fun newAddSheet() = AddGoldState(date = LocalDate.now(clock))

    private fun finishEditing(flags: ScreenFlags) = flags.copy(addSheet = flags.draft ?: newAddSheet(), draft = null)

    private companion object {
        const val SELECTED_METAL_KEY = "selected_metal"
    }

    private data class ScreenFlags(
        val addSheet: AddGoldState,
        val draft: AddGoldState? = null,
        val isPriceDialogOpen: Boolean = false,
        val isPriceLoading: Boolean = false,
        val isGraphView: Boolean = false,
        val pendingUndo: Purchase? = null,
        val importPreview: ImportPreview? = null,
    )

    private sealed interface HistoryRequest {
        data object Hidden : HistoryRequest
        data object Waiting : HistoryRequest
        data class Load(
            val metal: MetalType,
            val period: HistoryPeriod,
            val firstPurchaseDate: LocalDate?,
            val attempt: Int,
            val day: LocalDate,
        ) : HistoryRequest
    }

    private data class ChartInputs(
        val metal: MetalType,
        val purchases: List<Purchase>,
        val averagePrice: BigDecimal?,
    )

    private sealed interface HistoryState {
        data object Loading : HistoryState
        data class Failed(val error: DomainError) : HistoryState
        data class Loaded(val metal: MetalType, val history: PriceHistory) : HistoryState
    }
}
