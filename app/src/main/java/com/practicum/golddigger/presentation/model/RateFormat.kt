package com.practicum.golddigger.presentation.model

import java.math.BigDecimal
import java.util.Locale

fun formatRate(value: Double): String = String.format(Locale.getDefault(), "%.2f", value)

fun rateInputText(value: Double): String =
    if (value == 0.0) "" else BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
