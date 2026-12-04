package com.practicum.golddigger.data.mapper

import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PurchaseMapperTest {

    private val march1UtcMillis = 1_709_251_200_000L

    @Test
    fun `entity maps to domain with exact decimals`() {
        val entity = GoldPurchaseEntity(
            id = 7,
            weight = 0.1,
            priceAtBuy = 199.99,
            date = march1UtcMillis,
            note = "coin",
            metalType = MetalType.SILVER,
        )

        val purchase = entity.toDomain()

        assertEquals(
            Purchase(
                id = 7,
                metal = MetalType.SILVER,
                weightGrams = BigDecimal("0.1"),
                pricePerGram = BigDecimal("199.99"),
                date = LocalDate.of(2024, 3, 1),
                note = "coin",
            ),
            purchase,
        )
    }

    @Test
    fun `domain maps to utc midnight millis`() {
        val purchase = Purchase(
            id = 3,
            metal = MetalType.PLATINUM,
            weightGrams = BigDecimal("2.5"),
            pricePerGram = BigDecimal("100.25"),
            date = LocalDate.of(2024, 3, 1),
            note = "bar",
        )

        assertEquals(
            GoldPurchaseEntity(
                id = 3,
                weight = 2.5,
                priceAtBuy = 100.25,
                date = march1UtcMillis,
                note = "bar",
                metalType = MetalType.PLATINUM,
            ),
            purchase.toEntity(),
        )
    }
}
