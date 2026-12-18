package com.practicum.golddigger.presentation.screen

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.presentation.component.AddButton
import com.practicum.golddigger.presentation.component.BackTopBar
import com.practicum.golddigger.presentation.component.BalanceSheet
import com.practicum.golddigger.presentation.component.CurrencyCard
import com.practicum.golddigger.presentation.component.PriceChartCard
import com.practicum.golddigger.presentation.component.TabSelector
import com.practicum.golddigger.presentation.model.BalanceSheetMode
import com.practicum.golddigger.presentation.model.CurrencyAction
import com.practicum.golddigger.presentation.model.CurrencyEvent
import com.practicum.golddigger.presentation.model.CurrencyUiState
import com.practicum.golddigger.presentation.model.labelRes
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.theme.ui.chartColor
import com.practicum.golddigger.presentation.viewmodel.CurrencyViewModel

@Composable
fun CurrencyRoute(viewModel: CurrencyViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Fires on return from another screen and from the background; a new day asks for fresh rates.
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(CurrencyAction.ScreenShown)
        onStopOrDispose { }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner, resources) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is CurrencyEvent.ShowError -> snackbarHostState.showSnackbar(resources.getString(event.error.messageRes()))
                }
            }
        }
    }

    CurrencyScreen(
        state = state,
        onAction = viewModel::onAction,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
    )
}

@Composable
fun CurrencyScreen(
    state: CurrencyUiState,
    onAction: (CurrencyAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { BackTopBar(title = stringResource(R.string.currencies_title), onBack = onBack) },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection),
                end = innerPadding.calculateEndPadding(layoutDirection),
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
            ),
        ) {
            item(key = "currencies", contentType = "selector") {
                TabSelector(
                    options = CurrencyCode.entries,
                    selected = state.selected,
                    label = { stringResource(it.labelRes()) },
                    onSelect = { onAction(CurrencyAction.SelectCurrency(it)) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item(key = "amount", contentType = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 16.dp, top = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.currency_amount_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    AddButton(onClick = { onAction(CurrencyAction.OpenAddSheet) })
                }
            }
            item(key = "card", contentType = "card") {
                CurrencyCard(
                    state = state,
                    onEditBalance = { onAction(CurrencyAction.OpenBalanceSheet) },
                    onAddBalance = { onAction(CurrencyAction.OpenAddSheet) },
                    onRetryRate = { onAction(CurrencyAction.RetryRate) },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
                )
            }
            item(key = "chart", contentType = "chart") {
                PriceChartCard(
                    state = state.chart,
                    period = state.period,
                    assetName = stringResource(state.selected.labelRes()),
                    descriptionRes = R.string.chart_currency_description,
                    onSelectPeriod = { onAction(CurrencyAction.SelectPeriod(it)) },
                    onRetry = { onAction(CurrencyAction.RetryHistory) },
                    lineColor = state.selected.chartColor(),
                )
            }
        }

        if (state.isBalanceSheetOpen) {
            BalanceSheet(
                currency = state.selected,
                balance = state.balance,
                mode = state.balanceSheet ?: BalanceSheetMode.EDIT,
                onSave = { onAction(CurrencyAction.SaveBalance(it)) },
                onDismiss = { onAction(CurrencyAction.CloseBalanceSheet) },
            )
        }
    }
}
