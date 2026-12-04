package com.practicum.golddigger.data.mapper

import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.domain.model.Purchase
import java.math.BigDecimal

fun GoldPurchaseEntity.toDomain(): Purchase = Purchase(
    id = id,
    metal = metalType,
    weightGrams = BigDecimal.valueOf(weight),
    pricePerGram = BigDecimal.valueOf(priceAtBuy),
    date = purchaseMillisToLocalDate(date),
    note = note,
)

fun Purchase.toEntity(): GoldPurchaseEntity = GoldPurchaseEntity(
    id = id,
    weight = weightGrams.toDouble(),
    priceAtBuy = pricePerGram.toDouble(),
    date = date.toUtcMillis(),
    note = note,
    metalType = metal,
)
