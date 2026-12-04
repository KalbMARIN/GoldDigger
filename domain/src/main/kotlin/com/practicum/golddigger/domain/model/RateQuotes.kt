package com.practicum.golddigger.domain.model

import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.portfolio.ValuationRate
import java.math.BigDecimal

data class RateQuotes(
    val bankBuyback: BigDecimal?,
    val nbrb: BigDecimal?,
) {
    val valuation: ValuationRate? get() = PortfolioCalculator.selectRate(bankBuyback, nbrb)
}
