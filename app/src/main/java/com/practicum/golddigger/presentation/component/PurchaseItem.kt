package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.theme.ui.outlineGradient
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun PurchaseItem(
    purchase: Purchase,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {

    val locale = LocalConfiguration.current.locales[0]
    val formats = rememberNumberFormats()
    val weight = purchase.weightGrams
    val pricePerGram = purchase.pricePerGram

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineGradient())
    ) {
        Row(
            modifier = Modifier
                .padding(vertical = 8.dp, horizontal = 16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = remember(purchase.date, locale) {
                        purchase.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.weight_grams, formats.weight(weight)),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                CurrencyText(
                    amount = formats.money(pricePerGram),
                    currency = stringResource(R.string.currency_per_gram),
                    amountStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    currencyStyle = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                CurrencyText(
                    amount = formats.money(weight * pricePerGram),
                    currency = CURRENCY_BYN,
                    amountStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    currencyStyle = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}