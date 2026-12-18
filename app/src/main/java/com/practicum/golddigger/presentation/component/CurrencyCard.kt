package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.practicum.golddigger.presentation.format.NumberFormats
import com.practicum.golddigger.presentation.format.rememberDateFormats
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.CurrencyUiState
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.theme.ui.gradientBorder
import java.math.BigDecimal
import java.math.RoundingMode

private val TileShape = RoundedCornerShape(16.dp)

/**
 * The currency held: the total on top, which opens the amount to edit, and under it the NBRB rate
 * with the average of the period on the left and what the total would bring if sold on the right.
 */
@Composable
fun CurrencyCard(
    state: CurrencyUiState,
    onEditBalance: () -> Unit,
    onRetryRate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TotalTile(state, onEditBalance)
        // Both halves take the height of the taller one, so they line up as one row.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RateTile(state, onRetryRate, Modifier.weight(1f).fillMaxHeight())
            SaleTile(state, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun TotalTile(state: CurrencyUiState, onEditBalance: () -> Unit) {
    val formats = rememberNumberFormats()
    val balance = state.balance
    Tile(
        label = stringResource(R.string.currency_balance_label),
        modifier = Modifier
            .fillMaxWidth()
            .clip(TileShape)
            .clickable(onClickLabel = stringResource(R.string.currency_balance_edit), role = Role.Button, onClick = onEditBalance),
    ) {
        if (balance == null) {
            Text(
                text = stringResource(R.string.currency_balance_add),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            CurrencyText(
                amount = formats.money(balance),
                currency = state.selected.name,
                amountStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                currencyStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun RateTile(state: CurrencyUiState, onRetryRate: () -> Unit, modifier: Modifier) {
    val formats = rememberNumberFormats()
    val dates = rememberDateFormats()
    val colors = MaterialTheme.colorScheme
    Tile(label = stringResource(R.string.currency_rate_label_plain), modifier = modifier) {
        when (val rate = state.rate) {
            RateUiState.Loading -> ShimmerBlock(colors.onSurface, Modifier.size(width = 96.dp, height = 24.dp))
            is RateUiState.Error -> {
                Caption(stringResource(rate.error.messageRes()))
                TextButton(onClick = onRetryRate) {
                    Text(stringResource(R.string.chart_retry), color = colors.primary)
                }
            }
            is RateUiState.Ready -> {
                Value(formats.rate(rate.rate.perUnit), CURRENCY_BYN)
                Caption(stringResource(R.string.currency_rate_date, dates.dayMonth(rate.rate.date)))
            }
        }
        // The average comes with the chart's history, so it shows even while the rate of today fails.
        state.average?.let { average ->
            // One text, so the tile measures its wrapped height. The average keeps its word by a
            // no-break space, and on a narrow screen only the gap moves to the next line.
            val averageText = stringResource(R.string.currency_average, formats.rate(average)).replace(' ', '\u00A0')
            Caption(listOfNotNull(averageText, state.deviation?.let { signedPercent(it, formats) }).joinToString("  "))
        }
    }
}

@Composable
private fun SaleTile(state: CurrencyUiState, modifier: Modifier) {
    val formats = rememberNumberFormats()
    Tile(label = stringResource(R.string.currency_sale_title), modifier = modifier) {
        val worth = state.worth
        if (worth != null) {
            Value(formats.money(worth), CURRENCY_BYN)
        } else {
            Value(NO_VALUE, "", MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Caption(stringResource(R.string.currency_sale_caption))
    }
}

/** A rounded tile read out as one item: a small [label] over its content. */
@Composable
private fun Tile(label: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .background(colors.surfaceVariant, TileShape)
            .gradientBorder(TileShape, colors)
            .semantics(mergeDescendants = true) {}
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        content()
    }
}

@Composable
private fun Value(amount: String, unit: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    CurrencyText(
        amount = amount,
        currency = unit,
        amountStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        currencyStyle = MaterialTheme.typography.labelSmall,
        color = color,
    )
}

@Composable
private fun Caption(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// "+1.2%" or "-3.0%"; a gap that rounds to zero has no sign.
private fun signedPercent(value: BigDecimal, formats: NumberFormats): String =
    if (value.setScale(1, RoundingMode.HALF_UP).signum() == 0) formats.percent(BigDecimal.ZERO) else formats.signedPercent(value)
