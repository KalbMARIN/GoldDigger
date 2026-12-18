package com.practicum.golddigger.presentation.model

import androidx.annotation.StringRes
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.CurrencyCode

@StringRes
fun CurrencyCode.labelRes(): Int = when (this) {
    CurrencyCode.USD -> R.string.currency_usd
    CurrencyCode.EUR -> R.string.currency_eur
    CurrencyCode.CNY -> R.string.currency_cny
}
