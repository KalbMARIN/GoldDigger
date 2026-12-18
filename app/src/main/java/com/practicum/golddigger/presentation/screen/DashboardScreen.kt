package com.practicum.golddigger.presentation.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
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
import com.practicum.golddigger.presentation.component.CurrencySummaryCard
import com.practicum.golddigger.presentation.component.MetalSummaryCard
import com.practicum.golddigger.presentation.component.SectionHeader
import com.practicum.golddigger.presentation.component.TotalHeader
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.DashboardAction
import com.practicum.golddigger.presentation.model.DashboardUiState
import com.practicum.golddigger.presentation.model.MetalsUi
import com.practicum.golddigger.presentation.viewmodel.DashboardViewModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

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
 * Start screen: the total of all savings, then the metals and the currencies the user holds, one
 * card at a time with the next one peeking at the edge. A tap opens the asset's screen.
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
            is MetalsUi.Ready -> {
                SectionHeader(
                    title = stringResource(R.string.metals_title),
                    period = metals.period,
                    onSelectPeriod = { onAction(DashboardAction.SelectMetalPeriod(it)) },
                    modifier = Modifier.padding(top = 8.dp),
                )
                CardPager(
                    items = metals.cards,
                    selectedIndex = metals.selectedIndex,
                    key = { it.metal },
                    onSettle = { onAction(DashboardAction.SelectMetal(it.metal)) },
                ) { card ->
                    MetalSummaryCard(
                        card = card,
                        onOpen = { onOpenMetal(card.metal) },
                        onRetry = { onAction(DashboardAction.RetryMetal(card.metal)) },
                    )
                }
            }
        }
        when (val currencies = state.currencies) {
            CurrenciesUi.Loading -> Unit
            CurrenciesUi.NoBalances -> AddCurrencyCard(onOpen = { onOpenCurrency(CurrencyCode.USD) })
            is CurrenciesUi.Ready -> {
                SectionHeader(
                    title = stringResource(R.string.currencies_title),
                    period = currencies.period,
                    onSelectPeriod = { onAction(DashboardAction.SelectCurrencyPeriod(it)) },
                    modifier = Modifier.padding(top = 8.dp),
                )
                CardPager(
                    items = currencies.cards,
                    selectedIndex = currencies.selectedIndex,
                    key = { it.currency },
                    onSettle = { onAction(DashboardAction.SelectCurrency(it.currency)) },
                ) { card ->
                    CurrencySummaryCard(
                        card = card,
                        onOpen = { onOpenCurrency(card.currency) },
                        onRetry = { onAction(DashboardAction.RetryCurrency(card.currency)) },
                    )
                }
            }
        }
    }
}

/**
 * Cards swiped one at a time, the next one peeking at the edge. The page follows [selectedIndex],
 * and a swipe reports the card it stopped on through [onSettle].
 */
@Composable
private fun <T> CardPager(
    items: List<T>,
    selectedIndex: Int,
    key: (T) -> Any,
    onSettle: (T) -> Unit,
    card: @Composable (T) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = selectedIndex) { items.size }
    val currentItems by rememberUpdatedState(items)
    val currentOnSettle by rememberUpdatedState(onSettle)
    // When the card in view disappears, the view moves to the one the state falls back to.
    LaunchedEffect(selectedIndex, items.size) {
        if (pagerState.currentPage != selectedIndex) pagerState.scrollToPage(selectedIndex)
    }
    // Only a finished scroll reports a choice; pages shifting after a card disappears do not.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }
            .drop(1)
            .filter { !it }
            .collect { currentItems.getOrNull(pagerState.settledPage)?.let(currentOnSettle) }
    }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(end = if (items.size > 1) PeekWidth else 0.dp),
        pageSpacing = 12.dp,
        verticalAlignment = Alignment.Top,
        key = { key(items[it]) },
    ) { page ->
        card(items[page])
    }
}

private val PeekWidth = 36.dp
