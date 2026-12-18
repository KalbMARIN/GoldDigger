package com.practicum.golddigger.presentation.theme.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType

/** Colour of this metal's charts, so it is told apart at a glance on every screen. */
@Composable
@ReadOnlyComposable
fun MetalType.chartColor(): Color = when (this) {
    MetalType.GOLD -> GoldDiggerTheme.colors.goldChart
    MetalType.SILVER -> GoldDiggerTheme.colors.silverChart
    MetalType.PLATINUM -> GoldDiggerTheme.colors.platinumChart
}

/** Colour of this currency's charts, so it is told apart at a glance on every screen. */
@Composable
@ReadOnlyComposable
fun CurrencyCode.chartColor(): Color = when (this) {
    CurrencyCode.USD -> GoldDiggerTheme.colors.usdChart
    CurrencyCode.EUR -> GoldDiggerTheme.colors.eurChart
    CurrencyCode.CNY -> GoldDiggerTheme.colors.cnyChart
}
