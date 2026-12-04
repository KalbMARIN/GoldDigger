package com.practicum.golddigger.domain.usecase

import app.cash.turbine.test
import com.practicum.golddigger.domain.fake.FakeBankRateRepository
import com.practicum.golddigger.domain.fake.FakeMarketRateRepository
import com.practicum.golddigger.domain.fake.FakePurchaseRepository
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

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

        useCase()(MetalType.GOLD).test {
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
        useCase()(MetalType.GOLD).test {
            assertEquals(BigDecimal.ZERO, awaitItem().summary.totalWeight)
            purchases.purchases.value = listOf(purchase(MetalType.GOLD, 5, 100, id = 1))
            assertEquals(BigDecimal(5), awaitItem().summary.totalWeight)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `empty portfolio has zero weight and no average`() = runTest {
        useCase()(MetalType.GOLD).test {
            val summary = awaitItem().summary
            assertEquals(BigDecimal.ZERO, summary.totalWeight)
            assertNull(summary.averagePrice)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
