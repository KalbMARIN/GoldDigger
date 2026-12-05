package com.practicum.golddigger.domain.usecase

import app.cash.turbine.test
import com.practicum.golddigger.domain.fake.FakeBankRateRepository
import com.practicum.golddigger.domain.fake.FakeMarketRateRepository
import com.practicum.golddigger.domain.fake.FakePurchaseRepository
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ObservePortfolioUseCaseTest {

    private val purchases = FakePurchaseRepository()
    private val bank = FakeBankRateRepository()
    private val market = FakeMarketRateRepository()
    private fun TestScope.useCase() = ObservePortfolioUseCaseImpl(
        purchases,
        ObserveValuationRateUseCaseImpl(bank, market),
        UnconfinedTestDispatcher(testScheduler),
    )

    private fun purchase(metal: MetalType, weight: Int, price: Int, id: Int = 0) = Purchase(
        id = id,
        metal = metal,
        weightGrams = BigDecimal(weight),
        pricePerGram = BigDecimal(price),
        date = LocalDate.parse("2026-06-10"),
    )

    @Test
    fun `only purchases of the metal are summarized`() = runTest {
        val gold = purchase(MetalType.GOLD, 10, 200, id = 1)
        purchases.purchases.value = listOf(gold, purchase(MetalType.SILVER, 100, 3, id = 2))
        bank.rates.value = mapOf(MetalType.GOLD to BigDecimal(250))

        useCase()(flowOf(MetalType.GOLD)).test {
            val portfolio = awaitItem()
            assertEquals(MetalType.GOLD, portfolio.metal)
            assertEquals(listOf(gold), portfolio.purchases)
            assertEquals(BigDecimal(10), portfolio.summary.totalWeight)
            assertEquals(BigDecimal(2500), portfolio.summary.valuation?.currentWorth)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `portfolio updates when purchase added`() = runTest {
        useCase()(flowOf(MetalType.GOLD)).test {
            assertEquals(BigDecimal.ZERO, awaitItem().summary.totalWeight)
            purchases.purchases.value = listOf(purchase(MetalType.GOLD, 5, 100, id = 1))
            assertEquals(BigDecimal(5), awaitItem().summary.totalWeight)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `metal switch reuses the purchases subscription`() = runTest {
        val gold = purchase(MetalType.GOLD, 10, 200, id = 1)
        val silver = purchase(MetalType.SILVER, 100, 3, id = 2)
        purchases.purchases.value = listOf(gold, silver)
        purchases.loadDelayMillis = 50
        bank.rates.value = mapOf(MetalType.GOLD to BigDecimal(250), MetalType.SILVER to BigDecimal(4))
        val metal = MutableStateFlow(MetalType.GOLD)

        useCase()(metal).test {
            assertEquals(listOf(gold), awaitItem().purchases)
            val switchedAt = currentTime

            metal.value = MetalType.SILVER
            val silverPortfolio = awaitItem()
            metal.value = MetalType.GOLD
            val goldPortfolio = awaitItem()

            assertEquals(MetalType.SILVER, silverPortfolio.metal)
            assertEquals(listOf(silver), silverPortfolio.purchases)
            assertEquals(BigDecimal(4), silverPortfolio.quotes.bankBuyback)
            assertEquals(MetalType.GOLD, goldPortfolio.metal)
            assertEquals(listOf(gold), goldPortfolio.purchases)
            assertEquals(BigDecimal(250), goldPortfolio.quotes.bankBuyback)
            assertEquals(switchedAt, currentTime)
            assertEquals(1, purchases.subscriptions)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `quotes of previous metal never reach the new metal`() = runTest {
        bank.rates.value = mapOf(MetalType.GOLD to BigDecimal(250))
        val metal = MutableStateFlow(MetalType.GOLD)

        useCase()(metal).test {
            awaitItem()
            metal.value = MetalType.SILVER
            assertEquals(MetalType.SILVER to null, awaitItem().let { it.metal to it.quotes.bankBuyback })

            bank.rates.value = mapOf(MetalType.GOLD to BigDecimal(260), MetalType.SILVER to BigDecimal(5))
            assertEquals(MetalType.SILVER to BigDecimal(5), awaitItem().let { it.metal to it.quotes.bankBuyback })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `empty portfolio has zero weight and no average`() = runTest {
        useCase()(flowOf(MetalType.GOLD)).test {
            val summary = awaitItem().summary
            assertEquals(BigDecimal.ZERO, summary.totalWeight)
            assertNull(summary.averagePrice)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
