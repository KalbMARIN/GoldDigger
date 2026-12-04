package com.practicum.golddigger.presentation.model

import java.math.BigDecimal

fun rateInputText(value: Double): String =
    if (value == 0.0) "" else BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
