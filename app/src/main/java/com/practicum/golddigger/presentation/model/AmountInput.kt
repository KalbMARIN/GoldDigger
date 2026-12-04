package com.practicum.golddigger.presentation.model

fun String.toPositiveAmountOrNull(): Double? =
    trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
