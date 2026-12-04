package com.practicum.golddigger.presentation.model

import java.math.BigDecimal

fun rateInputText(value: BigDecimal?): String =
    value?.stripTrailingZeros()?.toPlainString().orEmpty()
