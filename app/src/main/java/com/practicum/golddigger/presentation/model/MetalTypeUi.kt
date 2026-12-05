package com.practicum.golddigger.presentation.model

import androidx.annotation.StringRes
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.MetalType

@StringRes
fun MetalType.labelRes(): Int = when (this) {
    MetalType.GOLD -> R.string.metal_gold
    MetalType.SILVER -> R.string.metal_silver
    MetalType.PLATINUM -> R.string.metal_platinum
}

@StringRes
fun MetalType.emptyHintRes(): Int = when (this) {
    MetalType.GOLD -> R.string.empty_vault_hint_gold
    MetalType.SILVER -> R.string.empty_vault_hint_silver
    MetalType.PLATINUM -> R.string.empty_vault_hint_platinum
}
