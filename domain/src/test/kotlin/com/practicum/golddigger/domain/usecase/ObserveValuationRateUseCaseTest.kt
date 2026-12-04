package com.practicum.golddigger.domain.usecase

import app.cash.turbine.test
import com.practicum.golddigger.domain.fake.FakeBankRateRepository
import com.practicum.golddigger.domain.fake.FakeMarketRateRepository
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.RateQuotes
import com.practicum.golddigger.domain.portfolio.RateSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ObserveValuationRateUseCaseTest {

    private val bank = FakeBankRateRepository()
    private val market = FakeMarketRateRepository()
    private val useCase = ObserveValuationRateUseCaseImpl(bank, market)

    @Test
    fun `bank rate wins over nbrb`() = runTest {
        bank.rates.value = mapOf(MetalType.GOLD to BigDecimal(250))
        market.rates.value = mapOf(MetalType.GOLD to BigDecimal(240))

        useCase(MetalType.GOLD).test {
            val quotes = awaitItem()
            assertEquals(RateQuotes(BigDecimal(250), BigDecimal(240)), quotes)
            val valuation = checkNotNull(quotes.valuation)
            assertEquals(RateSource.BANK_BUYBACK, valuation.source)
            assertEquals(BigDecimal(250), valuation.pricePerGram)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `nbrb used when bank rate absent`() = runTest {
        market.rates.value = mapOf(MetalType.GOLD to BigDecimal(240))

        useCase(MetalType.GOLD).test {
            val valuation = checkNotNull(awaitItem().valuation)
            assertEquals(RateSource.NBRB, valuation.source)
            assertEquals(BigDecimal(240), valuation.pricePerGram)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `quotes follow repository updates`() = runTest {
        useCase(MetalType.GOLD).test {
            assertEquals(RateQuotes(null, null), awaitItem())
            bank.rates.value = mapOf(MetalType.GOLD to BigDecimal(260))
            assertEquals(RateQuotes(BigDecimal(260), null), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
