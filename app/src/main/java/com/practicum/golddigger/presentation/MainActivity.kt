package com.practicum.golddigger.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.presentation.component.AddGoldSheet
import com.practicum.golddigger.presentation.component.EmptyState
import com.practicum.golddigger.presentation.component.MetalSelector
import com.practicum.golddigger.presentation.component.PriceCard
import com.practicum.golddigger.presentation.component.PriceChartCard
import com.practicum.golddigger.presentation.component.PriceSheet
import com.practicum.golddigger.presentation.component.PurchaseItem
import com.practicum.golddigger.presentation.component.PurchasesHeader
import com.practicum.golddigger.presentation.component.SummaryCard
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.model.GoldEvent
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.theme.ui.GoldDiggerTheme
import com.practicum.golddigger.presentation.viewmodel.GoldViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            GoldDiggerTheme {
                val viewModel: GoldViewModel = hiltViewModel()
                val uiState by viewModel.state.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val resources = LocalResources.current
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(viewModel, lifecycleOwner, resources) {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        var shownSnackbar: Job? = null
                        viewModel.events.collect { event ->
                            when (event) {
                                is GoldEvent.ShowError -> {
                                    val message = resources.getString(event.error.messageRes())
                                    shownSnackbar?.cancel()
                                    shownSnackbar = launch { snackbarHostState.showSnackbar(message) }
                                }

                                is GoldEvent.PurchaseDeleted -> {
                                    shownSnackbar?.cancel()
                                    shownSnackbar = launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = resources.getString(R.string.purchase_deleted),
                                            actionLabel = resources.getString(R.string.undo),
                                            duration = SnackbarDuration.Long,
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.onAction(GoldAction.UndoDelete(event.purchase))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {

                        PortfolioHeaderSection(
                            uiState = uiState,
                            onAction = viewModel::onAction
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        PortfolioContentSection(
                            isGraphView = uiState.isGraphView,
                            chart = uiState.chart,
                            chartPeriod = uiState.chartPeriod,
                            selectedMetal = uiState.selectedMetal,
                            currentMetalPurchases = uiState.purchases,
                            onAction = viewModel::onAction
                        )
                    }

                    AddGoldSheet(
                        state = uiState.addSheet,
                        onAction = { action -> viewModel.onAction(action) }
                    )

                    PriceSheet(
                        state = uiState,
                        onAction = { viewModel.onAction(it) }
                    )
                }
            }
        }
    }
}

@Composable
fun PortfolioHeaderSection(
    uiState: GoldDiggerState,
    onAction: (GoldAction) -> Unit
) {
    Column {
        Spacer(modifier = Modifier.height(16.dp))

        MetalSelector(
            selectedMetal = uiState.selectedMetal,
            onMetalSelected = { metal -> onAction(GoldAction.SelectMetal(metal)) }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(top = 160.dp)
            ) {
                PriceCard(
                    state = uiState,
                    onAction = onAction
                )
            }
            SummaryCard(
                summary = uiState.summary,
                selectedMetal = uiState.selectedMetal
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        PurchasesHeader(
            isGraphView = uiState.isGraphView,
            onViewChange = { isGraph -> onAction(GoldAction.ChangeViewMode(isGraph)) },
            onAddClick = { onAction(GoldAction.OpenAddSheet) }
        )
    }
}

@Composable
fun PortfolioContentSection(
    isGraphView: Boolean,
    chart: ChartUiState,
    chartPeriod: HistoryPeriod,
    selectedMetal: MetalType,
    currentMetalPurchases: List<Purchase>,
    onAction: (GoldAction) -> Unit
) {
    if (isGraphView) {
        PriceChartCard(
            state = chart,
            period = chartPeriod,
            onAction = onAction,
        )
    } else {
        if (currentMetalPurchases.isEmpty()) {
            EmptyState(selectedMetal = selectedMetal)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp)
            ) {
                items(currentMetalPurchases, key = { it.id }) { purchase ->
                    PurchaseItem(
                        purchase = purchase,
                        onClick = { onAction(GoldAction.EditPurchase(purchase)) },
                        onLongClick = { onAction(GoldAction.DeletePurchase(purchase)) }
                    )
                }
            }
        }
    }
}

