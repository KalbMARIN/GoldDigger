package com.practicum.golddigger.domain.model

import java.time.LocalDate

data class PriceHistory(
    val from: LocalDate,
    val to: LocalDate,
    val points: List<PricePoint>,
)
