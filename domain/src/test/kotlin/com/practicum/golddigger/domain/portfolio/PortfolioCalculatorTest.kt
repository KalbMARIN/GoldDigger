package com.practicum.golddigger.domain.portfolio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class PortfolioCalculatorTest {

    @Test
    fun `empty portfolio has zero totals and no average`() {
        val summary = PortfolioCalculator.summarize(emptyList(), bankBuyback = null, nbrb = null)

        assertAmount("0", summary.totalWeight)
        assertAmount("0", summary.totalInvested)
        assertNull(summary.averagePrice)
        assertNull(summary.valuation)
    }

    @Test
    fun `no rate gives no valuation`() {
        val summary = PortfolioCalculator.summarize(
            listOf(holding("10", "200")),
            bankBuyback = null,
            nbrb = null,
        )

        assertNull(summary.valuation)
        assertAmount("2000", summary.totalInvested)
    }

    @Test
    fun `nbrb rate used when bank rate missing`() {
        val summary = PortfolioCalculator.summarize(
            listOf(holding("10", "200")),
            bankBuyback = null,
            nbrb = BigDecimal("210"),
        )

        val valuation = checkNotNull(summary.valuation)
        assertEquals(RateSource.NBRB, valuation.rate.source)
        assertAmount("2100", valuation.currentWorth)
    }

    @Test
    fun `zero bank rate falls back to nbrb`() {
        val rate = PortfolioCalculator.selectRate(bankBuyback = BigDecimal.ZERO, nbrb = BigDecimal("210"))

        assertEquals(RateSource.NBRB, rate?.source)
        assertAmount("210", rate!!.pricePerGram)
    }

    @Test
    fun `zero nbrb rate counts as missing`() {
        assertNull(PortfolioCalculator.selectRate(bankBuyback = null, nbrb = BigDecimal.ZERO))
    }

    @Test
    fun `bank rate wins over nbrb`() {
        val summary = PortfolioCalculator.summarize(
            listOf(holding("10", "200")),
            bankBuyback = BigDecimal("250"),
            nbrb = BigDecimal("210"),
        )

        val valuation = checkNotNull(summary.valuation)
        assertEquals(RateSource.BANK_BUYBACK, valuation.rate.source)
        assertAmount("2500", valuation.currentWorth)
    }

    @Test
    fun `average price is weighted by weight`() {
        val summary = PortfolioCalculator.summarize(
            listOf(holding("100", "300"), holding("1", "400")),
            bankBuyback = null,
            nbrb = null,
        )

        assertAmount("300.99", summary.averagePrice!!.setScale(2, RoundingMode.HALF_UP))
    }

    @Test
    fun `profit when rate above average`() {
        val summary = PortfolioCalculator.summarize(
            listOf(holding("10", "200")),
            bankBuyback = BigDecimal("250"),
            nbrb = null,
        )

        val valuation = checkNotNull(summary.valuation)
        assertAmount("500", valuation.profit)
        assertAmount("25", valuation.profitPercent!!)
    }

    @Test
    fun `loss when rate below average`() {
        val summary = PortfolioCalculator.summarize(
            listOf(holding("10", "200")),
            bankBuyback = BigDecimal("150"),
            nbrb = null,
        )

        val valuation = checkNotNull(summary.valuation)
        assertAmount("-500", valuation.profit)
        assertAmount("-25", valuation.profitPercent!!)
    }

    @Test
    fun `empty portfolio with rate has no profit percent`() {
        val summary = PortfolioCalculator.summarize(emptyList(), bankBuyback = BigDecimal("250"), nbrb = null)

        val valuation = checkNotNull(summary.valuation)
        assertAmount("0", valuation.currentWorth)
        assertNull(valuation.profitPercent)
    }

    @Test
    fun `many holdings sum exactly`() {
        val holdings = List(1000) { holding("0.1", "0.1") }

        val summary = PortfolioCalculator.summarize(holdings, bankBuyback = null, nbrb = null)

        assertAmount("100", summary.totalWeight)
        assertAmount("10", summary.totalInvested)
        assertAmount("0.1", summary.averagePrice!!)
    }

    private fun holding(weight: String, price: String) = Holding(BigDecimal(weight), BigDecimal(price))

    private fun assertAmount(expected: String, actual: BigDecimal) {
        assertEquals("expected $expected but was ${actual.toPlainString()}", 0, BigDecimal(expected).compareTo(actual))
    }
}
