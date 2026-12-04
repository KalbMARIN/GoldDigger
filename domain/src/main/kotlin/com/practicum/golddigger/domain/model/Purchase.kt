package com.practicum.golddigger.domain.model

import java.math.BigDecimal
import java.time.LocalDate

data class Purchase(
    val id: Int = 0,
    val metal: MetalType,
    val weightGrams: BigDecimal,
    val pricePerGram: BigDecimal,
    val date: LocalDate,
    val note: String = "",
)
