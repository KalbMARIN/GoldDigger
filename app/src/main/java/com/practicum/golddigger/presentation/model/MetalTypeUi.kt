package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.domain.model.MetalType

val MetalType.label: String
    get() = when (this) {
        MetalType.GOLD -> "Gold"
        MetalType.SILVER -> "Silver"
        MetalType.PLATINUM -> "Platinum"
    }

internal val MetalType.id: Int
    get() = ordinal
