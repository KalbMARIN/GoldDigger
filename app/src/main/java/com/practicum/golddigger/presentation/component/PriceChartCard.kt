package com.practicum.golddigger.presentation.component

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.messageRes

private val ChartHeight = 230.dp

@Composable
fun PriceChartCard(
    state: ChartUiState,
    period: HistoryPeriod,
    onAction: (GoldAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val formats = rememberNumberFormats()
    val borderBrush = Brush.linearGradient(
        colors = listOf(colors.outlineVariant, colors.outline),
        start = Offset.Zero,
        end = Offset.Infinite,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(colors.surfaceVariant, RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, borderBrush), RoundedCornerShape(16.dp))
            .padding(top = 12.dp, bottom = 12.dp, start = 12.dp, end = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val hidden = (state as? ChartUiState.Ready)?.model?.hiddenPurchaseCount ?: 0
            Text(
                text = if (hidden > 0) pluralStringResource(R.plurals.chart_hidden_purchases, hidden, hidden) else "",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurface,
                maxLines = 2,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp, end = 8.dp),
            )
            PeriodSelector(
                selected = period,
                onSelect = { onAction(GoldAction.SelectPeriod(it)) },
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                ChartUiState.Loading -> CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = colors.primary,
                    strokeWidth = 3.dp,
                )

                ChartUiState.Empty -> ChartMessage(stringResource(R.string.chart_empty))

                is ChartUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ChartMessage(stringResource(state.error.messageRes()))
                    TextButton(onClick = { onAction(GoldAction.RetryHistory) }) {
                        Text(stringResource(R.string.chart_retry), color = colors.primary)
                    }
                }

                is ChartUiState.Ready -> PriceGraph(
                    model = state.model,
                    averageLabel = state.model.averageValue?.let { average ->
                        stringResource(R.string.chart_average_price, formats.money(BigDecimal.valueOf(average)))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun ChartMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun PeriodSelector(
    selected: HistoryPeriod,
    onSelect: (HistoryPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HistoryPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.surfaceTint else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(period) })
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(period.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@StringRes
private fun HistoryPeriod.labelRes(): Int = when (this) {
    HistoryPeriod.MONTH -> R.string.chart_period_month
    HistoryPeriod.HALF_YEAR -> R.string.chart_period_half_year
    HistoryPeriod.YEAR -> R.string.chart_period_year
    HistoryPeriod.ALL -> R.string.chart_period_all
}
