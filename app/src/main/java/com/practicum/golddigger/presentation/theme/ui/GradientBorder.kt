package com.practicum.golddigger.presentation.theme.ui

import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

fun ColorScheme.outlineGradient(): Brush = Brush.linearGradient(
    colors = listOf(outlineVariant, outline),
    start = Offset.Zero,
    end = Offset.Infinite,
)

fun Modifier.gradientBorder(shape: Shape, colors: ColorScheme): Modifier =
    border(width = 1.dp, brush = colors.outlineGradient(), shape = shape)
