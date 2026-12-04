package com.practicum.golddigger.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbPriceResponse
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.component.AddGoldSheet
import com.practicum.golddigger.presentation.component.DeleteConfirmationDialog
import com.practicum.golddigger.presentation.component.EmptyState
import com.practicum.golddigger.presentation.component.MetalSelector
import com.practicum.golddigger.presentation.component.PriceCard
import com.practicum.golddigger.presentation.component.PriceGraph
import com.practicum.golddigger.presentation.component.PriceSheet
import com.practicum.golddigger.presentation.component.PurchaseItem
import com.practicum.golddigger.presentation.component.PurchasesHeader
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.screen.SummaryCard
import com.practicum.golddigger.presentation.theme.ui.GoldDiggerTheme
import com.practicum.golddigger.presentation.viewmodel.GoldViewModel
import dagger.hilt.android.AndroidEntryPoint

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
                val purchases by viewModel.allPurchases.collectAsStateWithLifecycle()
                val currentMetalPurchases =
                    purchases.filter { it.metalType == uiState.selectedMetal.name }


                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,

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
                            marketHistory = uiState.marketHistory,
                            selectedMetal = uiState.selectedMetal,
                            currentMetalPurchases = currentMetalPurchases,
                            onAction = viewModel::onAction
                        )
                    }

                    // Наша шторка
                    AddGoldSheet(
                        state = uiState.addSheet,
                        onAction = { action -> viewModel.onAction(action) }
                    )

                    PriceSheet(
                        state = uiState,
                        onAction = { viewModel.onAction(it) }
                    )

                    DeleteConfirmationDialog(state = uiState, onAction = viewModel::onAction)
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
    marketHistory: List<NbRbPriceResponse>,
    selectedMetal: MetalType,
    currentMetalPurchases: List<GoldPurchaseEntity>,
    onAction: (GoldAction) -> Unit
) {
    if (isGraphView) {
        PriceGraph(
            marketHistory = marketHistory,
            userPurchases = currentMetalPurchases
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
                        onLongClick = { onAction(GoldAction.DeletePurchase(purchase)) }
                    )
                }
            }
        }
    }
}


