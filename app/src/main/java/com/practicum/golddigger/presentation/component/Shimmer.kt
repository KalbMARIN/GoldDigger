package com.practicum.golddigger.presentation.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

private const val SHIMMER_MILLIS = 1100

/**
 * A placeholder of the size of what is loading, with a light sweeping across it. It holds the
 * place, so the layout keeps its size while the value comes. Sized by [modifier]; drawn in [color]
 * faintly, to sit on any surface.
 */
@Composable
fun ShimmerBlock(
    color: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val sweep = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SHIMMER_MILLIS, easing = LinearEasing)),
        label = "sweep",
    )
    val base = color.copy(alpha = 0.10f)
    val light = color.copy(alpha = 0.24f)
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                // Read here, so each frame only redraws the block and recomposes nothing.
                val start = -size.width + 2 * size.width * sweep.value
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(base, light, base),
                        start = Offset(start, 0f),
                        end = Offset(start + size.width, 0f),
                    ),
                )
            },
    )
}
