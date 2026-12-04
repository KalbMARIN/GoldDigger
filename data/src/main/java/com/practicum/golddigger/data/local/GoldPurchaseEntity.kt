package com.practicum.golddigger.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.practicum.golddigger.domain.model.MetalType

@Entity(tableName = "gold_purchases")
data class GoldPurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val weight: Double,
    val priceAtBuy: Double,
    val date: Long,
    val note: String = "",
    val metalType: String = MetalType.GOLD.name
)
