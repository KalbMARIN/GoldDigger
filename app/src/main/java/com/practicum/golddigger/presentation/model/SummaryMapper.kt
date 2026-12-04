package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.domain.portfolio.PortfolioSummary

fun PortfolioSummary.toUi(): GoldSummaryUi {
    val valuation = valuation
    val trend = when {
        totalWeight.signum() == 0 || valuation == null -> ProfitTrend.NEUTRAL
        valuation.profit.signum() > 0 -> ProfitTrend.GAIN
        valuation.profit.signum() < 0 -> ProfitTrend.LOSS
        else -> ProfitTrend.NEUTRAL
    }
    return GoldSummaryUi(
        totalWeight = totalWeight,
        totalInvested = totalInvested,
        averagePrice = averagePrice,
        currentWorth = valuation?.currentWorth,
        profit = valuation?.profit,
        profitPercent = valuation?.profitPercent,
        rateSource = valuation?.rate?.source,
        trend = trend,
    )
}
