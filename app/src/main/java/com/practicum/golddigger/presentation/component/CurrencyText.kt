package com.practicum.golddigger.presentation.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

@Composable
fun CurrencyText(
    amount: String,
    currency: String,
    amountStyle: TextStyle,
    currencyStyle: TextStyle,
    color: Color
) {
    Text(
        text = buildAnnotatedString {
            withStyle(style = amountStyle.toSpanStyle().copy(color = color)) {
                append(amount)
            }
            if (currency.isNotEmpty()) {
                append(" ")
                withStyle(style = currencyStyle.toSpanStyle().copy(color = color)) {
                    append(currency)
                }
            }
        }
    )
}
