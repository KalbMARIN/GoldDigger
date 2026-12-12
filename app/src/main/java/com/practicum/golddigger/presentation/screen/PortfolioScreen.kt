package com.practicum.golddigger.presentation.screen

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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.component.AddGoldSheet
import com.practicum.golddigger.presentation.component.EmptyState
import com.practicum.golddigger.presentation.component.MetalSelector
import com.practicum.golddigger.presentation.component.OverlappingCards
import com.practicum.golddigger.presentation.component.PriceCard
import com.practicum.golddigger.presentation.component.PriceChartCard
import com.practicum.golddigger.presentation.component.PriceSheet
import com.practicum.golddigger.presentation.component.PurchaseItem
import com.practicum.golddigger.presentation.component.PurchasesHeader
import com.practicum.golddigger.presentation.component.SummaryCard
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.model.GoldEvent
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.viewmodel.GoldViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val CardsOverlap = 28.dp

@Composable
fun PortfolioRoute(viewModel: GoldViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
                    is GoldEvent.BackupImported ->
                        resources.getQuantityString(R.plurals.backup_imported, event.count, event.count)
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

    PortfolioScreen(state = state, onAction = viewModel::onAction, snackbarHostState = snackbarHostState)
}

private class SnackbarSlot {
    var job: Job? = null
}

@Composable
fun PortfolioScreen(
    state: GoldDiggerState,
    onAction: (GoldAction) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.background),
            )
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
                        metal = state.selectedMetal,
                        period = state.chartPeriod,
                        onAction = onAction,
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
    }
}
