package com.practicum.golddigger.data.mapper

import com.practicum.golddigger.data.remote.NbRbCurrencyRateResponse
import com.practicum.golddigger.data.remote.NbRbRateDynamicsResponse
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.PricePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class CurrencyRateMapperTest {

    private fun response(
        abbreviation: String? = "USD",
        scale: Int? = 1,
        rate: Double? = 3.0385,
        date: String? = "2026-12-16T00:00:00",
        id: Int? = 431,
    ) = NbRbCurrencyRateResponse(id = id, date = date, abbreviation = abbreviation, scale = scale, officialRate = rate)

    @Test
    fun `rate for one unit keeps the official digits`() {
        assertEquals(
            NbRbCurrencyQuote(431, 1, CurrencyRate(LocalDate.of(2026, 12, 16), BigDecimal("3.0385"))),
            response().toQuote(CurrencyCode.USD),
        )
    }

    @Test
    fun `rate is divided by the scale`() {
        val quote = response(scale = 100, rate = 3.5).toQuote(CurrencyCode.USD)

        assertEquals(0, BigDecimal("0.035").compareTo(quote?.rate?.perUnit))
    }

    // NBRB quotes the yuan for 10 of them, as it did on 18 Dec 2026: 4.5408 BYN.
    @Test
    fun `yuan quoted for ten is turned into the rate of one`() {
        val quote = response(abbreviation = "CNY", scale = 10, rate = 4.5408).toQuote(CurrencyCode.CNY)

        assertEquals(0, BigDecimal("0.45408").compareTo(quote?.rate?.perUnit))
    }

    @Test
    fun `another currency is not accepted`() {
        assertNull(response(abbreviation = "EUR").toQuote(CurrencyCode.USD))
    }

    @Test
    fun `zero or missing scale is not accepted`() {
        assertNull(response(scale = 0).toQuote(CurrencyCode.USD))
        assertNull(response(scale = null).toQuote(CurrencyCode.USD))
    }

    @Test
    fun `missing or non positive rate is not accepted`() {
        assertNull(response(rate = null).toQuote(CurrencyCode.USD))
        assertNull(response(rate = 0.0).toQuote(CurrencyCode.USD))
    }

    @Test
    fun `missing id or broken date is not accepted`() {
        assertNull(response(id = null).toQuote(CurrencyCode.USD))
        assertNull(response(date = "16.12.2026").toQuote(CurrencyCode.USD))
    }

    @Test
    fun `dynamics are per unit, sorted, and only of the requested id`() {
        val rows = listOf(
            NbRbRateDynamicsResponse(id = 431, date = "2026-12-15T00:00:00", officialRate = 304.0),
            NbRbRateDynamicsResponse(id = 145, date = "2026-12-14T00:00:00", officialRate = 999.0),
            NbRbRateDynamicsResponse(id = 431, date = "2026-12-14T00:00:00", officialRate = 302.5),
            NbRbRateDynamicsResponse(id = 431, date = "2026-12-13T00:00:00", officialRate = null),
            NbRbRateDynamicsResponse(id = 431, date = null, officialRate = 300.0),
        )

        val points = rows.toPricePoints(id = 431, scale = 100)

        assertEquals(listOf(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15)), points.map { it.date })
        assertEquals(0, BigDecimal("3.025").compareTo(points[0].pricePerGram))
        assertEquals(0, BigDecimal("3.04").compareTo(points[1].pricePerGram))
    }

    @Test
    fun `dynamics with scale one keep the official digits`() {
        val rows = listOf(NbRbRateDynamicsResponse(id = 431, date = "2026-12-16T00:00:00", officialRate = 3.0385))

        assertEquals(
            listOf(PricePoint(LocalDate.of(2026, 12, 16), BigDecimal("3.0385"))),
            rows.toPricePoints(id = 431, scale = 1),
        )
    }
}
