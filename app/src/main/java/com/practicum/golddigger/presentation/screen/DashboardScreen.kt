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
import com.practicum.golddigger.presentation.component.AddCurrencyCard
import com.practicum.golddigger.presentation.component.AddFirstPurchaseCard
import com.practicum.golddigger.presentation.component.CurrenciesCard
import com.practicum.golddigger.presentation.component.MetalsCard
import com.practicum.golddigger.presentation.component.TotalHeader
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.MetalsUi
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

/**
 * Start screen: the total of all savings, then a metals card and a currencies card, each showing
 * one held asset at a time and opening its screen.
 */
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
        TotalHeader(total = state.total)
        when (val metals = state.metals) {
            MetalsUi.Loading -> Unit
            MetalsUi.NoPurchases -> AddFirstPurchaseCard(onOpen = { onOpenMetal(MetalType.GOLD) })
            is MetalsUi.Ready -> MetalsCard(
                metals = metals,
                onSelectMetal = { onAction(DashboardAction.SelectMetal(it)) },
                onSelectPeriod = { onAction(DashboardAction.SelectMetalPeriod(it)) },
                onOpen = { onOpenMetal(metals.card.metal) },
                onRetry = { onAction(DashboardAction.RetryMetal) },
            )
        }
        when (val currencies = state.currencies) {
            CurrenciesUi.Loading -> Unit
            CurrenciesUi.NoBalances -> AddCurrencyCard(onOpen = { onOpenCurrency(CurrencyCode.USD) })
            is CurrenciesUi.Ready -> CurrenciesCard(
                currencies = currencies,
                onSelectCurrency = { onAction(DashboardAction.SelectCurrency(it)) },
                onSelectPeriod = { onAction(DashboardAction.SelectCurrencyPeriod(it)) },
                onOpen = { onOpenCurrency(currencies.card.currency) },
                onRetry = { onAction(DashboardAction.RetryCurrency) },
            )
        }
    }
}
