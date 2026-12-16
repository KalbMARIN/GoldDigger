package com.practicum.golddigger.domain.usecase

import app.cash.turbine.test
import com.practicum.golddigger.domain.fake.FakeBankRateRepository
import com.practicum.golddigger.domain.fake.FakeMarketRateRepository
import com.practicum.golddigger.domain.fake.FakePurchaseRepository
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.model.RateQuotes
import com.practicum.golddigger.domain.portfolio.Holding
import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.portfolio.RateSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveHoldingsUseCaseTest {

    private val purchases = FakePurchaseRepository()
    private val bank = FakeBankRateRepository()
    private val market = FakeMarketRateRepository()
    private fun TestScope.useCase() = ObserveHoldingsUseCaseImpl(
        purchases,
        ObserveValuationRateUseCaseImpl(bank, market),
        UnconfinedTestDispatcher(testScheduler),
    )

    private fun purchase(metal: MetalType, weight: String, price: String, id: Int) = Purchase(
        id = id,
        metal = metal,
        weightGrams = BigDecimal(weight),
        pricePerGram = BigDecimal(price),
        date = LocalDate.parse("2026-06-10"),
    )

    @Test
    fun `only metals with purchases are listed in metal order`() = runTest {
        purchases.purchases.value = listOf(
            purchase(MetalType.PLATINUM, "2", "150", id = 1),
            purchase(MetalType.GOLD, "10", "400", id = 2),
        )

        useCase()().test {
            assertEquals(listOf(MetalType.GOLD, MetalType.PLATINUM), awaitItem().map { it.metal })
        }
    }

    @Test
    fun `each holding has the same numbers as the metals screen`() = runTest {
        val gold = listOf(purchase(MetalType.GOLD, "10", "400", id = 1), purchase(MetalType.GOLD, "50", "413.17", id = 2))
        purchases.purchases.value = gold + purchase(MetalType.SILVER, "100", "3", id = 3)
        bank.rates.value = mapOf(MetalType.GOLD to BigDecimal("363.79"))
        market.rates.value = mapOf(MetalType.GOLD to BigDecimal("380"), MetalType.SILVER to BigDecimal("4"))

        useCase()().test {
            val holding = awaitItem().first()
            val expected = Portfolio(
                metal = MetalType.GOLD,
                purchases = gold,
                quotes = RateQuotes(bankBuyback = BigDecimal("363.79"), nbrb = BigDecimal("380")),
                summary = PortfolioCalculator.summarize(
                    gold.map { Holding(it.weightGrams, it.pricePerGram) },
                    BigDecimal("363.79"),
                    BigDecimal("380"),
                ),
            )
            assertEquals(expected, holding)
            assertEquals(RateSource.BANK_BUYBACK, holding.summary.valuation?.rate?.source)
        }
    }

    @Test
    fun `no purchases means no holdings`() = runTest {
        useCase()().test {
            assertEquals(emptyList<Portfolio>(), awaitItem())
        }
    }

    @Test
    fun `a new rate updates the holding`() = runTest {
        purchases.purchases.value = listOf(purchase(MetalType.SILVER, "100", "3", id = 1))

        useCase()().test {
            assertEquals(null, awaitItem().single().summary.valuation)
            market.rates.value = mapOf(MetalType.SILVER to BigDecimal("4"))
            assertEquals(BigDecimal("400"), awaitItem().single().summary.valuation?.currentWorth)
        }
    }
}
