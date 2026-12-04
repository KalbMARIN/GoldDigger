package com.practicum.golddigger.domain.model

enum class MetalType(
    val id: Int,
    val label: String
) {
    GOLD(0, "Gold"),
    SILVER(1, "Silver"),
    PLATINUM(2, "Platinum")
}