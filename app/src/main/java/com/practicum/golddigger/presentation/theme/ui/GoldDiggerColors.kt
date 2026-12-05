package com.practicum.golddigger.presentation.theme.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GoldDiggerColors(
    val gain: Color,
    val loss: Color,
    val chartLine: Color,
)

val DarkGoldDiggerColors = GoldDiggerColors(
    gain = ProfitGreen,
    loss = LossRed,
    chartLine = ChartLine,
)

val LocalGoldDiggerColors = staticCompositionLocalOf { DarkGoldDiggerColors }
