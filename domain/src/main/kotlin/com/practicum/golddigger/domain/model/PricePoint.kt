package com.practicum.golddigger.domain.model

import java.math.BigDecimal
import java.time.LocalDate

data class PricePoint(
    val date: LocalDate,
    val pricePerGram: BigDecimal,
)
