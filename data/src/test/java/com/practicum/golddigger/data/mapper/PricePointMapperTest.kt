package com.practicum.golddigger.data.mapper

import com.practicum.golddigger.data.remote.NbRbPriceResponse
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale

class PricePointMapperTest {

    private lateinit var defaultLocale: Locale

    @Before
    fun rememberLocale() {
        defaultLocale = Locale.getDefault()
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun `api date is iso regardless of locale`() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))

        assertEquals("2024-03-01", LocalDate.of(2024, 3, 1).toApiString())
    }

    @Test
    fun `metal types map to nbrb ids`() {
        assertEquals(0, MetalType.GOLD.nbrbId)
        assertEquals(1, MetalType.SILVER.nbrbId)
        assertEquals(2, MetalType.PLATINUM.nbrbId)
    }

    @Test
    fun `other metal and broken entries are skipped`() {
        val response = listOf(
            NbRbPriceResponse("2026-12-01T00:00:00", 0, 100.5),
            NbRbPriceResponse("2026-12-01T00:00:00", 1, 2.0),
            NbRbPriceResponse(null, 0, 3.0),
            NbRbPriceResponse("2026-12-02T00:00:00", 0, null),
            NbRbPriceResponse("2026-12-03T00:00:00", null, 4.0),
            NbRbPriceResponse("garbage", 0, 5.0),
        )

        assertEquals(
            listOf(PricePoint(LocalDate.of(2026, 12, 1), BigDecimal.valueOf(100.5))),
            response.toPricePoints(MetalType.GOLD),
        )
    }

    @Test
    fun `date taken from iso timestamp`() {
        val response = listOf(NbRbPriceResponse("2026-12-04T13:45:10", 2, 7.25))

        assertEquals(
            listOf(PricePoint(LocalDate.of(2026, 12, 4), BigDecimal.valueOf(7.25))),
            response.toPricePoints(MetalType.PLATINUM),
        )
    }

    @Test
    fun `points are sorted by date`() {
        val response = listOf(
            NbRbPriceResponse("2026-12-03T00:00:00", 0, 3.0),
            NbRbPriceResponse("2026-12-01T00:00:00", 0, 1.0),
        )

        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3)),
            response.toPricePoints(MetalType.GOLD).map { it.date },
        )
    }
}
