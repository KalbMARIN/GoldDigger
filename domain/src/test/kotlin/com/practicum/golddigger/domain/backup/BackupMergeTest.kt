package com.practicum.golddigger.domain.backup

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BackupMergeTest {

    private fun purchase(
        weight: String = "10",
        price: String = "245.5",
        day: Int = 1,
        metal: MetalType = MetalType.GOLD,
        id: Int = 0,
        note: String = "",
    ) = Purchase(
        id = id,
        metal = metal,
        weightGrams = BigDecimal(weight),
        pricePerGram = BigDecimal(price),
        date = LocalDate.of(2026, 3, day),
        note = note,
    )

    @Test
    fun `empty database takes every incoming purchase in file order`() {
        val incoming = listOf(purchase(day = 2), purchase(day = 1))

        assertEquals(incoming, newPurchases(existing = emptyList(), incoming = incoming))
    }

    @Test
    fun `importing the same purchases again adds nothing`() {
        val stored = listOf(purchase(day = 1, id = 7), purchase(day = 2, id = 8))
        val incoming = listOf(purchase(day = 1), purchase(day = 2))

        assertEquals(emptyList<Purchase>(), newPurchases(stored, incoming))
    }

    @Test
    fun `numbers that differ only in scale are the same purchase`() {
        val stored = listOf(purchase(weight = "2.5", price = "100", id = 1))
        val incoming = listOf(purchase(weight = "2.50", price = "100.00"))

        assertEquals(emptyList<Purchase>(), newPurchases(stored, incoming))
    }

    @Test
    fun `identical bars are counted one by one`() {
        val stored = listOf(purchase(id = 1))
        val incoming = listOf(purchase(), purchase(), purchase(day = 3))

        assertEquals(listOf(purchase(), purchase(day = 3)), newPurchases(stored, incoming))
    }

    @Test
    fun `a different note does not make a purchase new`() {
        val stored = listOf(purchase(id = 1, note = "old"))

        assertEquals(emptyList<Purchase>(), newPurchases(stored, listOf(purchase(note = "new"))))
    }

    @Test
    fun `a different metal date weight or price makes a purchase new`() {
        val stored = listOf(purchase(id = 1))
        val incoming = listOf(
            purchase(metal = MetalType.SILVER),
            purchase(day = 2),
            purchase(weight = "10.1"),
            purchase(price = "245.6"),
        )

        assertEquals(incoming, newPurchases(stored, incoming))
    }

    @Test
    fun `new purchases get no id so the database assigns one`() {
        val result = newPurchases(emptyList(), listOf(purchase(id = 42)))

        assertEquals(listOf(0), result.map { it.id })
    }
}
