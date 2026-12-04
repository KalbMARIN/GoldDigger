package com.practicum.golddigger.domain.model

data class GoldAsset(
    val id: Int = 0,
    val date: Long,
    val amountGrams: Double,
    val buyPrice: Double,
    val totalCost: Double
)
