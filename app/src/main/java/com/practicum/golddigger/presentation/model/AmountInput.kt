package com.practicum.golddigger.presentation.model

import java.math.BigDecimal

sealed interface AmountInput {
    data object Empty : AmountInput
    data object Invalid : AmountInput
    data class Valid(val value: BigDecimal) : AmountInput
}

val AmountInput.isError: Boolean
    get() = this == AmountInput.Invalid

val AmountInput.valueOrNull: BigDecimal?
    get() = (this as? AmountInput.Valid)?.value

private val amountPattern = Regex("""\d+[.,]?\d*|[.,]\d+""")

fun parseAmountInput(text: String): AmountInput {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return AmountInput.Empty
    if (!amountPattern.matches(trimmed)) return AmountInput.Invalid

    val value = BigDecimal(trimmed.replace(',', '.'))
    val asDouble = value.toDouble()
    return if (asDouble.isFinite() && asDouble > 0.0) AmountInput.Valid(value) else AmountInput.Invalid
}
