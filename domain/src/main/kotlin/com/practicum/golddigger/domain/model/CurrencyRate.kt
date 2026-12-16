package com.practicum.golddigger.domain.model

import java.math.BigDecimal
import java.time.LocalDate

/** Official NBRB rate on [date]: BYN for one unit of the currency. */
data class CurrencyRate(
    val date: LocalDate,
    val perUnit: BigDecimal,
)
