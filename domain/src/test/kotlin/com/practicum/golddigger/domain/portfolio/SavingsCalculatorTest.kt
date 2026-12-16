package com.practicum.golddigger.domain.portfolio

import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.model.RateQuotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class SavingsCalculatorTest {

    private fun portfolio(metal: MetalType, weight: String, price: String, rate: String?): Portfolio {
        val purchases = listOf(
            Purchase(metal = metal, weightGrams = BigDecimal(weight), pricePerGram = BigDecimal(price), date = LocalDate.of(2026, 1, 1)),
        )
        val quotes = RateQuotes(bankBuyback = null, nbrb = rate?.let(::BigDecimal))
        val summary = PortfolioCalculator.summarize(
            purchases.map { Holding(it.weightGrams, it.pricePerGram) },
            bankBuyback = null,
            nbrb = quotes.nbrb,
        )
        return Portfolio(metal, purchases, quotes, summary)
    }

    private fun currency(code: CurrencyCode, balance: String?, rate: String?) =
        CurrencyHolding(code, balance?.let(::BigDecimal), rate?.let(::BigDecimal))

    @Test
    fun `currency worth is balance times rate`() {
        assertEquals(BigDecimal("1519.2500"), currency(CurrencyCode.USD, "500", "3.0385").worth)
    }

    @Test
    fun `currency without balance or rate has no worth`() {
        assertNull(currency(CurrencyCode.USD, null, "3.0385").worth)
        assertNull(currency(CurrencyCode.USD, "500", null).worth)
    }

    @Test
    fun `total adds metals and currencies`() {
        val total = SavingsCalculator.total(
            metals = listOf(portfolio(MetalType.GOLD, "60", "410", rate = "363.79")),
            currencies = listOf(
                currency(CurrencyCode.USD, "500", "3.0385"),
                currency(CurrencyCode.EUR, "100", "3.5"),
            ),
        )

        assertEquals(0, BigDecimal("23696.65").compareTo(total.amount))
        assertFalse(total.isPartial)
        assertEquals(emptyList<MetalType>(), total.missingMetals)
        assertEquals(emptyList<CurrencyCode>(), total.missingCurrencies)
    }

    @Test
    fun `a metal without a rate is left out and named`() {
        val total = SavingsCalculator.total(
            metals = listOf(
                portfolio(MetalType.GOLD, "1", "400", rate = "380"),
                portfolio(MetalType.SILVER, "100", "3", rate = null),
            ),
            currencies = emptyList(),
        )

        assertEquals(0, BigDecimal("380").compareTo(total.amount))
        assertTrue(total.isPartial)
        assertEquals(listOf(MetalType.SILVER), total.missingMetals)
    }

    @Test
    fun `a currency balance without a rate is left out and named`() {
        val total = SavingsCalculator.total(
            metals = listOf(portfolio(MetalType.GOLD, "1", "400", rate = "380")),
            currencies = listOf(currency(CurrencyCode.USD, "500", null)),
        )

        assertEquals(0, BigDecimal("380").compareTo(total.amount))
        assertTrue(total.isPartial)
        assertEquals(listOf(CurrencyCode.USD), total.missingCurrencies)
    }

    @Test
    fun `a currency without balance is neither counted nor missing`() {
        val total = SavingsCalculator.total(
            metals = emptyList(),
            currencies = listOf(currency(CurrencyCode.USD, "500", "3"), currency(CurrencyCode.EUR, null, null)),
        )

        assertEquals(0, BigDecimal("1500").compareTo(total.amount))
        assertFalse(total.isPartial)
    }

    @Test
    fun `nothing known gives no amount rather than zero`() {
        val total = SavingsCalculator.total(
            metals = listOf(portfolio(MetalType.GOLD, "1", "400", rate = null)),
            currencies = listOf(currency(CurrencyCode.EUR, "10", null)),
        )

        assertNull(total.amount)
        assertFalse(total.isPartial)
        assertEquals(listOf(MetalType.GOLD), total.missingMetals)
        assertEquals(listOf(CurrencyCode.EUR), total.missingCurrencies)
    }

    @Test
    fun `no savings at all is zero and complete`() {
        val total = SavingsCalculator.total(
            metals = emptyList(),
            currencies = listOf(currency(CurrencyCode.USD, null, "3.0385")),
        )

        assertEquals(BigDecimal.ZERO, total.amount)
        assertFalse(total.isPartial)
    }
}
