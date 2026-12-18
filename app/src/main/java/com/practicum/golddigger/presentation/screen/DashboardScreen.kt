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
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.component.AddCurrencyCard
import com.practicum.golddigger.presentation.component.AddFirstPurchaseCard
import com.practicum.golddigger.presentation.component.AssetList
import com.practicum.golddigger.presentation.component.CurrencyRow
import com.practicum.golddigger.presentation.component.MetalRow
import com.practicum.golddigger.presentation.component.SavingsCard
import com.practicum.golddigger.presentation.component.SectionHeader
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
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
 * Start screen: the total of all savings, then a row for every metal and currency the user holds,
 * with how its price moved over one period. A tap on a row opens the asset's screen.
 */
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onAction: (DashboardAction) -> Unit,
    onOpenMetal: (MetalType) -> Unit,
    onOpenCurrency: (CurrencyCode) -> Unit,
) {
    val metals = state.metals as? MetalsUi.Ready
    val currencies = state.currencies as? CurrenciesUi.Ready
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SavingsCard(total = state.total)
        if (metals != null || currencies != null) {
            SectionHeader(
                title = stringResource(R.string.dashboard_assets),
                period = state.period,
                onSelectPeriod = { onAction(DashboardAction.SelectPeriod(it)) },
            )
            AssetList {
                val metalRows = metals?.rows.orEmpty()
                metalRows.forEachIndexed { index, row ->
                    key(row.metal) {
                        MetalRow(
                            row = row,
                            divided = index > 0,
                            onOpen = { onOpenMetal(row.metal) },
                            onRetry = { onAction(DashboardAction.RetryMetal(row.metal)) },
                        )
                    }
                }
                currencies?.rows.orEmpty().forEachIndexed { index, row ->
                    key(row.currency) {
                        CurrencyRow(
                            row = row,
                            divided = metalRows.isNotEmpty() || index > 0,
                            onOpen = { onOpenCurrency(row.currency) },
                            onRetry = { onAction(DashboardAction.RetryCurrency(row.currency)) },
                        )
                    }
                }
            }
        }
        if (state.metals == MetalsUi.NoPurchases) {
            AddFirstPurchaseCard(onOpen = { onOpenMetal(MetalType.GOLD) })
        }
        if (state.currencies == CurrenciesUi.NoBalances) {
            AddCurrencyCard(onOpen = { onOpenCurrency(CurrencyCode.USD) })
        }
    }
}
