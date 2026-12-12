package com.practicum.golddigger.domain.backup

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Returns the incoming purchases that are not stored yet. Purchases match on metal, weight, price
 * and date; identical ones are counted one by one, so two equal bars bought on the same day stay two.
 */
fun newPurchases(existing: List<Purchase>, incoming: List<Purchase>): List<Purchase> {
    val stored = existing.groupingBy { it.key() }.eachCount().toMutableMap()
    return incoming.filter { purchase ->
        val key = purchase.key()
        val left = stored[key] ?: 0
        if (left > 0) stored[key] = left - 1
        left == 0
    }.map { it.copy(id = 0) }
}

private data class PurchaseKey(
    val metal: MetalType,
    val weight: BigDecimal,
    val price: BigDecimal,
    val date: LocalDate,
)

private fun Purchase.key() = PurchaseKey(metal, weightGrams.stripTrailingZeros(), pricePerGram.stripTrailingZeros(), date)
