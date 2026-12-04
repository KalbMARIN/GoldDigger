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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.format.purchaseMillisToLocalDate
import com.practicum.golddigger.presentation.theme.ui.Gray300
import com.practicum.golddigger.presentation.theme.ui.Gray500
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

@Composable
fun PurchaseItem(
    purchase: GoldPurchaseEntity,
    onLongClick: () -> Unit
) {

    val locale = LocalConfiguration.current.locales[0]
    val formats = rememberNumberFormats()
    val weight = BigDecimal.valueOf(purchase.weight)
    val pricePerGram = BigDecimal.valueOf(purchase.priceAtBuy)

    val borderBrush = Brush.linearGradient(
        colors = listOf(Gray500, Gray300),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)
            .combinedClickable(
                onClick = { /* Можно добавить открытие деталей, если захочешь */ },
                onLongClick = onLongClick
            ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderBrush)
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
                        purchaseMillisToLocalDate(purchase.date)
                            .format(DateTimeFormatter.ofPattern("dd MMMM yyyy", locale))
                    },
                    color = MaterialTheme.colorScheme.onSurface, // Твой TextSecondary
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${formats.weight(weight)} g",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                CurrencyText(
                    amount = formats.money(pricePerGram),
                    currency = "$CURRENCY_BYN/g",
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}