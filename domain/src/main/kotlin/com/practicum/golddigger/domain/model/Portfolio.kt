package com.practicum.golddigger.domain.model

import com.practicum.golddigger.domain.portfolio.PortfolioSummary

data class Portfolio(
    val metal: MetalType,
    val purchases: List<Purchase>,
    val quotes: RateQuotes,
    val summary: PortfolioSummary,
)
