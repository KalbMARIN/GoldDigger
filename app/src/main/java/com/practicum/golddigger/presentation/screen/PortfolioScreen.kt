package com.practicum.golddigger.presentation.screen

import android.content.res.Resources
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.usecase.BalanceImport
import com.practicum.golddigger.presentation.component.AddGoldSheet
import com.practicum.golddigger.presentation.component.BackTopBar
import com.practicum.golddigger.presentation.component.EmptyState
import com.practicum.golddigger.presentation.component.ImportBackupDialog
import com.practicum.golddigger.presentation.component.MetalSelector
import com.practicum.golddigger.presentation.component.OverlappingCards
import com.practicum.golddigger.presentation.component.PriceCard
import com.practicum.golddigger.presentation.component.PriceChartCard
import com.practicum.golddigger.presentation.component.PriceSheet
import com.practicum.golddigger.presentation.component.PurchaseItem
import com.practicum.golddigger.presentation.component.PurchasesHeader
import com.practicum.golddigger.presentation.component.SummaryCard
import com.practicum.golddigger.presentation.format.backupFileName
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.model.GoldEvent
import com.practicum.golddigger.presentation.model.labelRes
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.theme.ui.chartColor
import com.practicum.golddigger.presentation.viewmodel.GoldViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

private val CardsOverlap = 28.dp
private const val BACKUP_MIME_TYPE = "application/json"

// File managers often report a .json file in Downloads as plain text or a generic binary.
private val BACKUP_PICKER_TYPES = arrayOf(BACKUP_MIME_TYPE, "text/plain", "application/octet-stream")

@Composable
fun PortfolioRoute(viewModel: GoldViewModel, onBack: (() -> Unit)?) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Fires on return from another screen and from the background; a new day asks for fresh rates.
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(GoldAction.ScreenShown)
        onStopOrDispose { }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val messageSnackbar = remember { SnackbarSlot() }

    LaunchedEffect(viewModel, lifecycleOwner, resources) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                val message = when (event) {
                    is GoldEvent.ShowError -> resources.getString(event.error.messageRes())
                    is GoldEvent.BackupExported ->
                        resources.getQuantityString(R.plurals.backup_exported, event.count, event.count)
                    is GoldEvent.BackupImported -> importMessage(resources, event)
                    is GoldEvent.NothingToImport ->
                        resources.getQuantityString(R.plurals.backup_nothing_new, event.total, event.total)
                }
                messageSnackbar.job?.cancel()
                messageSnackbar.job = launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }

    val pendingUndo = state.pendingUndo
    LaunchedEffect(pendingUndo, resources) {
        if (pendingUndo == null) return@LaunchedEffect
        messageSnackbar.job?.cancel()
        val result = snackbarHostState.showSnackbar(
            message = resources.getString(R.string.purchase_deleted),
            actionLabel = resources.getString(R.string.undo),
            duration = SnackbarDuration.Long,
        )
        val action = when (result) {
            SnackbarResult.ActionPerformed -> GoldAction.UndoDelete(pendingUndo)
            SnackbarResult.Dismissed -> GoldAction.DismissUndo(pendingUndo)
        }
        viewModel.onAction(action)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
        if (uri != null) viewModel.onAction(GoldAction.ExportBackup(uri.toString()))
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onAction(GoldAction.ImportBackup(uri.toString()))
    }

    PortfolioScreen(
        state = state,
        onAction = viewModel::onAction,
        snackbarHostState = snackbarHostState,
        onExportBackup = { exportLauncher.launch(backupFileName(LocalDate.now())) },
        onImportBackup = { importLauncher.launch(BACKUP_PICKER_TYPES) },
        onBack = onBack,
    )
}

private class SnackbarSlot {
    var job: Job? = null
}

private fun importMessage(resources: Resources, event: GoldEvent.BackupImported): String {
    val purchases = resources.getQuantityString(R.plurals.backup_imported, event.count, event.count)
    val balances = when (event.balances) {
        BalanceImport.NOT_IN_FILE -> return purchases
        BalanceImport.RESTORED -> resources.getString(R.string.backup_balances_restored)
        BalanceImport.FAILED -> resources.getString(R.string.backup_balances_failed)
    }
    return if (event.count == 0) balances else resources.getString(R.string.backup_import_two_parts, purchases, balances)
}

@Composable
fun PortfolioScreen(
    state: GoldDiggerState,
    onAction: (GoldAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (onBack != null) {
                BackTopBar(title = stringResource(R.string.metals_title), onBack = onBack)
            } else {
                StatusBarSpacer()
            }
        },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection),
                end = innerPadding.calculateEndPadding(layoutDirection),
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
            ),
        ) {
            item(key = "metals", contentType = "metals") {
                MetalSelector(
                    selectedMetal = state.selectedMetal,
                    onMetalSelected = { onAction(GoldAction.SelectMetal(it)) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item(key = "cards", contentType = "cards") {
                OverlappingCards(
                    overlap = CardsOverlap,
                    front = {
                        SummaryCard(
                            summary = state.summary,
                            selectedMetal = state.selectedMetal,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    },
                    back = {
                        PriceCard(
                            state = state,
                            onAction = onAction,
                            topInset = CardsOverlap,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    },
                    modifier = Modifier.padding(top = 20.dp),
                )
            }
            item(key = "header", contentType = "header") {
                PurchasesHeader(
                    isGraphView = state.isGraphView,
                    onViewChange = { onAction(GoldAction.ChangeViewMode(it)) },
                    onAddClick = { onAction(GoldAction.OpenAddSheet) },
                    modifier = Modifier.padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                )
            }
            when {
                state.isGraphView -> item(key = "chart", contentType = "chart") {
                    PriceChartCard(
                        state = state.chart,
                        period = state.chartPeriod,
                        assetName = stringResource(state.selectedMetal.labelRes()),
                        descriptionRes = R.string.chart_description,
                        onSelectPeriod = { onAction(GoldAction.SelectPeriod(it)) },
                        onRetry = { onAction(GoldAction.RetryHistory) },
                        lineColor = state.selectedMetal.chartColor(),
                    )
                }

                state.purchases.isEmpty() -> item(key = "empty", contentType = "empty") {
                    EmptyState(selectedMetal = state.selectedMetal)
                }

                else -> items(state.purchases, key = { it.id }, contentType = { "purchase" }) { purchase ->
                    PurchaseItem(
                        purchase = purchase,
                        onClick = { onAction(GoldAction.EditPurchase(purchase)) },
                        onDelete = { onAction(GoldAction.DeletePurchase(purchase)) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        AddGoldSheet(state = state.addSheet, onAction = onAction)
        PriceSheet(state = state, onAction = onAction)
        state.importPrompt?.let { prompt ->
            ImportBackupDialog(
                prompt = prompt,
                onConfirm = { onAction(GoldAction.ConfirmImport) },
                onDismiss = { onAction(GoldAction.DismissImport) },
            )
        }
    }
}

@Composable
private fun StatusBarSpacer() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(MaterialTheme.colorScheme.background),
    )
}
