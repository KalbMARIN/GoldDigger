package com.practicum.golddigger.domain.portfolio

import java.math.BigDecimal
import java.math.MathContext

data class Holding(
    val weightGrams: BigDecimal,
    val pricePerGram: BigDecimal,
)

enum class RateSource { BANK_BUYBACK, NBRB }

data class ValuationRate(
    val pricePerGram: BigDecimal,
    val source: RateSource,
)

data class Valuation(
    val rate: ValuationRate,
    val currentWorth: BigDecimal,
    val profit: BigDecimal,
    val profitPercent: BigDecimal?,
)

data class PortfolioSummary(
    val totalWeight: BigDecimal,
    val totalInvested: BigDecimal,
    val averagePrice: BigDecimal?,
    val valuation: Valuation?,
)

object PortfolioCalculator {

    private val mathContext = MathContext.DECIMAL64
    private val hundred = BigDecimal(100)

    fun selectRate(bankBuyback: BigDecimal?, nbrb: BigDecimal?): ValuationRate? = when {
        bankBuyback.isPositive() -> ValuationRate(bankBuyback!!, RateSource.BANK_BUYBACK)
        nbrb.isPositive() -> ValuationRate(nbrb!!, RateSource.NBRB)
        else -> null
    }

    fun summarize(
        holdings: List<Holding>,
        bankBuyback: BigDecimal?,
        nbrb: BigDecimal?,
    ): PortfolioSummary {
        val totalWeight = holdings.fold(BigDecimal.ZERO) { sum, it -> sum + it.weightGrams }
        val totalInvested = holdings.fold(BigDecimal.ZERO) { sum, it ->
            sum + it.weightGrams * it.pricePerGram
        }
        val averagePrice = if (totalWeight.signum() > 0) {
            totalInvested.divide(totalWeight, mathContext)
        } else {
            null
        }
        val valuation = selectRate(bankBuyback, nbrb)?.let { rate ->
            val currentWorth = totalWeight * rate.pricePerGram
            val profit = currentWorth - totalInvested
            val profitPercent = if (totalInvested.signum() > 0) {
                profit.multiply(hundred).divide(totalInvested, mathContext)
            } else {
                null
            }
            Valuation(rate, currentWorth, profit, profitPercent)
        }
        return PortfolioSummary(totalWeight, totalInvested, averagePrice, valuation)
    }

    private fun BigDecimal?.isPositive(): Boolean = this != null && signum() > 0
}
