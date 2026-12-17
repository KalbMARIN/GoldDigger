package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.rememberDateFormats
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.CurrencyUiState
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.theme.ui.gradientBorder
import java.math.BigDecimal

@Composable
fun CurrencyCard(
    state: CurrencyUiState,
    onEditBalance: () -> Unit,
    onRetryRate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val formats = rememberNumberFormats()
    val code = state.selected.name
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, shape)
            .gradientBorder(shape, colors)
            .padding(vertical = 8.dp),
    ) {
        BalanceRow(
            balance = state.balance?.let { "${formats.money(it)} $code" },
            onClick = onEditBalance,
        )
        HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
        ValueRow(
            label = stringResource(R.string.currency_worth_label),
            value = state.worth?.let(formats::money) ?: NO_VALUE,
            unit = if (state.worth != null) CURRENCY_BYN else "",
            color = if (state.worth != null) colors.onSurface else colors.onSurfaceVariant,
        )
        RateRows(state = state, onRetryRate = onRetryRate)
    }
}

@Composable
private fun BalanceRow(balance: String?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    LabeledRow(
        label = stringResource(R.string.currency_balance_label),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                onClickLabel = stringResource(R.string.currency_balance_edit),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Text(
            text = balance ?: stringResource(R.string.currency_balance_add),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.primary,
        )
    }
}

@Composable
private fun RateRows(state: CurrencyUiState, onRetryRate: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val formats = rememberNumberFormats()
    val dates = rememberDateFormats()
    when (val rate = state.rate) {
        RateUiState.Loading -> LabeledRow(label = stringResource(R.string.currency_rate_label_plain)) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.primary, strokeWidth = 2.dp)
        }

        is RateUiState.Error -> LabeledRow(label = stringResource(rate.error.messageRes())) {
            TextButton(onClick = onRetryRate) {
                Text(stringResource(R.string.chart_retry), color = colors.primary)
            }
        }

        is RateUiState.Ready -> {
            ValueRow(
                label = stringResource(R.string.currency_rate_label, dates.long(rate.rate.date)),
                value = formats.rate(rate.rate.perUnit),
                unit = CURRENCY_BYN,
                color = colors.onSurface,
            )
            Text(
                text = deviationText(state.deviation),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** "1.2% above the average for the period", or "—" when unknown. */
@Composable
fun deviationText(deviation: BigDecimal?): String {
    val formats = rememberNumberFormats()
    val shown = deviation?.let { formats.percent(it.abs()) }
    return when {
        deviation == null || shown == null -> NO_VALUE
        shown == formats.percent(BigDecimal.ZERO) -> stringResource(R.string.currency_deviation_equal)
        deviation.signum() > 0 -> stringResource(R.string.currency_deviation_above, shown)
        else -> stringResource(R.string.currency_deviation_below, shown)
    }
}

@Composable
private fun ValueRow(label: String, value: String, unit: String, color: Color) {
    LabeledRow(label = label, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        CurrencyText(
            amount = value,
            currency = unit,
            amountStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            currencyStyle = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun LabeledRow(
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp),
        )
        value()
    }
}
