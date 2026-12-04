package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.domain.portfolio.Holding
import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.portfolio.RateSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class SummaryMapperTest {

    private val tenGramsAt200 = listOf(Holding(BigDecimal("10"), BigDecimal("200")))

    @Test
    fun `rate above average is a gain`() {
        val ui = PortfolioCalculator.summarize(tenGramsAt200, BigDecimal("250"), null).toUi()

        assertEquals(ProfitTrend.GAIN, ui.trend)
        assertEquals(RateSource.BANK_BUYBACK, ui.rateSource)
        assertEquals(0, BigDecimal("2500").compareTo(ui.currentWorth))
    }

    @Test
    fun `rate below average is a loss`() {
        val ui = PortfolioCalculator.summarize(tenGramsAt200, null, BigDecimal("150")).toUi()

        assertEquals(ProfitTrend.LOSS, ui.trend)
        assertEquals(RateSource.NBRB, ui.rateSource)
    }

    @Test
    fun `empty portfolio is neutral even with rate`() {
        val ui = PortfolioCalculator.summarize(emptyList(), BigDecimal("250"), null).toUi()

        assertEquals(ProfitTrend.NEUTRAL, ui.trend)
        assertNull(ui.profit)
        assertNull(ui.profitPercent)
    }

    @Test
    fun `missing rate is neutral without worth and profit`() {
        val ui = PortfolioCalculator.summarize(tenGramsAt200, null, null).toUi()

        assertEquals(ProfitTrend.NEUTRAL, ui.trend)
        assertNull(ui.currentWorth)
        assertNull(ui.profit)
        assertNull(ui.rateSource)
        assertEquals(0, BigDecimal("200").compareTo(ui.averagePrice))
    }
}
