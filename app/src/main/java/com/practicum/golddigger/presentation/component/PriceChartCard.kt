package com.practicum.golddigger.presentation.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.presentation.chart.ChartModel
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.NumberFormats
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.theme.ui.gradientBorder
import java.math.BigDecimal

private val ChartHeight = 230.dp

@Composable
fun PriceChartCard(
    state: ChartUiState,
    period: HistoryPeriod,
    assetName: String,
    @StringRes descriptionRes: Int,
    onSelectPeriod: (HistoryPeriod) -> Unit,
    onRetry: () -> Unit,
    /** Colour of the asset whose prices the chart shows. */
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val formats = rememberNumberFormats()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(colors.surfaceVariant, RoundedCornerShape(16.dp))
            .gradientBorder(RoundedCornerShape(16.dp), colors)
            .padding(top = 12.dp, bottom = 12.dp, start = 12.dp, end = 16.dp),
    ) {
        PeriodSelector(
            selected = period,
            onSelect = onSelectPeriod,
            modifier = Modifier.align(Alignment.End),
        )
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
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.chart_retry), color = colors.primary)
                    }
                }

                is ChartUiState.Ready -> {
                    val description = chartDescription(descriptionRes, state.model, assetName, period, formats)
                    PriceGraph(
                        model = state.model,
                        averageLabel = state.model.averageValue?.let { formats.money(BigDecimal.valueOf(it)) },
                        lineColor = lineColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = description },
                    )
                }
            }
        }
        val hidden = (state as? ChartUiState.Ready)?.model?.hiddenPurchaseCount ?: 0
        if (hidden > 0) {
            Text(
                text = pluralStringResource(R.plurals.chart_hidden_purchases, hidden, hidden),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 8.dp),
            )
        }
    }
}

@Composable
@ReadOnlyComposable
private fun chartDescription(
    @StringRes descriptionRes: Int,
    model: ChartModel,
    assetName: String,
    period: HistoryPeriod,
    formats: NumberFormats,
): String = stringResource(
    descriptionRes,
    assetName,
    stringResource(period.descriptionRes()),
    model.lowPrice?.let(formats::money) ?: NO_VALUE,
    model.highPrice?.let(formats::money) ?: NO_VALUE,
    model.lastPrice?.let(formats::money) ?: NO_VALUE,
)

@Composable
private fun ChartMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** 1M / 6M / 1Y / All tabs, shared by the charts and the dashboard. */
@Composable
fun PeriodSelector(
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
            val description = stringResource(period.descriptionRes())
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(period) })
                    .semantics { contentDescription = description }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(period.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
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

@StringRes
private fun HistoryPeriod.descriptionRes(): Int = when (this) {
    HistoryPeriod.MONTH -> R.string.chart_period_month_description
    HistoryPeriod.HALF_YEAR -> R.string.chart_period_half_year_description
    HistoryPeriod.YEAR -> R.string.chart_period_year_description
    HistoryPeriod.ALL -> R.string.chart_period_all_description
}
