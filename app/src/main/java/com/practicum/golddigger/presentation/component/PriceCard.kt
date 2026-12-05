package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.theme.ui.outlineGradient
import java.math.BigDecimal

@Composable
fun PriceCard(
    state: GoldDiggerState,
    onAction: (GoldAction) -> Unit,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineGradient()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topInset + 4.dp, bottom = 4.dp, start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                RateRow(
                    label = stringResource(R.string.nbrb_rate_label),
                    rate = state.nbrbRate,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                RateRow(
                    label = stringResource(R.string.bank_buyback_rate),
                    rate = state.bankRate,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(
                            onClickLabel = stringResource(R.string.edit_bank_buyback_rate),
                            role = Role.Button,
                            onClick = { onAction(GoldAction.OpenPriceDialog) },
                        ),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))
            VerticalDivider(modifier = Modifier.height(48.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outline)

            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (state.isPriceLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    IconButton(onClick = { onAction(GoldAction.RefreshPrices) }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.refresh_rates),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RateRow(
    label: String,
    rate: BigDecimal?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val formats = rememberNumberFormats()
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(end = 8.dp),
            )
            CurrencyText(
                amount = rate?.let(formats::money) ?: NO_VALUE,
                currency = CURRENCY_BYN,
                amountStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                currencyStyle = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}
