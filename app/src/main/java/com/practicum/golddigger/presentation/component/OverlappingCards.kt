package com.practicum.golddigger.presentation.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp

@Composable
fun OverlappingCards(
    overlap: Dp,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(front, back), modifier = modifier) { (frontMeasurables, backMeasurables), constraints ->
        val childConstraints = constraints.copy(minHeight = 0)
        val frontPlaceable = frontMeasurables.first().measure(childConstraints)
        val backPlaceable = backMeasurables.first().measure(childConstraints)
        val backTop = frontPlaceable.height - overlap.roundToPx().coerceAtMost(frontPlaceable.height)
        val width = maxOf(frontPlaceable.width, backPlaceable.width).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = maxOf(frontPlaceable.height, backTop + backPlaceable.height)
        layout(width, height) {
            backPlaceable.place(0, backTop)
            frontPlaceable.place(0, 0)
        }
    }
}
