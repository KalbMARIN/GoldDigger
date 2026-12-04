package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.theme.ui.Gray300
import com.practicum.golddigger.presentation.theme.ui.Gray500
import java.math.BigDecimal

@Composable
fun PriceCard(
    state: GoldDiggerState,
    onAction: (GoldAction) -> Unit
) {
    val formats = rememberNumberFormats()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp),
        shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),

        border = BorderStroke(1.dp, Brush.linearGradient(listOf(Gray500, Gray300)))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(56.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Text(
                            text = stringResource(R.string.nbrb_rate_label),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelSmall
                        )

                        CurrencyText(
                            amount = state.nbrbPrice?.let { formats.money(BigDecimal.valueOf(it)) } ?: NO_VALUE,
                            currency = CURRENCY_BYN,
                            amountStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            currencyStyle = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAction(GoldAction.OpenPriceDialog) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.bank_buyback_rate),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelSmall
                        )
                        CurrencyText(
                            amount = state.bankPrice
                                .takeIf { it > 0.0 }
                                ?.let { formats.money(BigDecimal.valueOf(it)) }
                                ?: NO_VALUE,
                            currency = CURRENCY_BYN,
                            amountStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            currencyStyle = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                VerticalDivider(
                    modifier = Modifier
                        .height(48.dp),

                    thickness = 1.dp,
                    color = Gray500
                )

                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isPriceLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(onClick = { onAction(GoldAction.RefreshPrices) }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_refresh),
                                contentDescription = "Refresh",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
