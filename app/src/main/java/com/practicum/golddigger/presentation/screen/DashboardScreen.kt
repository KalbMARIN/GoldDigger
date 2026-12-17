package com.practicum.golddigger.presentation.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.component.AddFirstPurchaseCard
import com.practicum.golddigger.presentation.component.CurrencySummaryCard
import com.practicum.golddigger.presentation.component.MetalSummaryCard
import com.practicum.golddigger.presentation.component.TotalHeader
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalCardsUi
import com.practicum.golddigger.presentation.viewmodel.DashboardViewModel

@Composable
fun DashboardRoute(
    viewModel: DashboardViewModel,
    onOpenMetal: (MetalType) -> Unit,
    onOpenCurrency: (CurrencyCode) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Fires on return from another screen and from the background.
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(DashboardAction.ScreenShown)
        onStopOrDispose { }
    }
    DashboardScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpenMetal = onOpenMetal,
        onOpenCurrency = onOpenCurrency,
    )
}

/** Start screen: the total of all savings and one card per asset, each opening its own screen. */
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onAction: (DashboardAction) -> Unit,
    onOpenMetal: (MetalType) -> Unit,
    onOpenCurrency: (CurrencyCode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TotalHeader(
            total = state.total,
            period = state.period,
            onSelectPeriod = { onAction(DashboardAction.SelectPeriod(it)) },
        )
        when (val metals = state.metals) {
            MetalCardsUi.Loading -> Unit
            MetalCardsUi.NoPurchases -> AddFirstPurchaseCard(onOpen = { onOpenMetal(MetalType.GOLD) })
            is MetalCardsUi.Cards -> metals.cards.forEach { card ->
                MetalSummaryCard(
                    card = card,
                    onOpen = { onOpenMetal(card.metal) },
                    onRetry = { onAction(DashboardAction.RetryMetal(card.metal)) },
                )
            }
        }
        state.currencies.forEach { card ->
            CurrencySummaryCard(
                card = card,
                onOpen = { onOpenCurrency(card.currency) },
                onRetry = { onAction(DashboardAction.RetryCurrency(card.currency)) },
            )
        }
    }
}
