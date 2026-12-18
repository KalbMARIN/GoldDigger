package com.practicum.golddigger.presentation.theme.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GoldDiggerColors(
    val gain: Color,
    val loss: Color,
    /** Line of each asset's charts, the same on every screen. */
    val goldChart: Color,
    val silverChart: Color,
    val platinumChart: Color,
    val usdChart: Color,
    val eurChart: Color,
    val cnyChart: Color,
)

val DarkGoldDiggerColors = GoldDiggerColors(
    gain = ProfitGreen,
    loss = LossRed,
    goldChart = GoldChart,
    silverChart = SilverChart,
    platinumChart = PlatinumChart,
    usdChart = UsdChart,
    eurChart = EurChart,
    cnyChart = CnyChart,
)

val LocalGoldDiggerColors = staticCompositionLocalOf { DarkGoldDiggerColors }
