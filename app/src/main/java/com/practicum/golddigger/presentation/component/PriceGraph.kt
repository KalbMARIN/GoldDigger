package com.practicum.golddigger.presentation.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.presentation.format.toUtcMillis
import com.practicum.golddigger.presentation.theme.ui.Gray300
import com.practicum.golddigger.presentation.theme.ui.Gray500
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun PriceGraph(
    priceHistory: List<PricePoint>,
    purchases: List<Purchase>,
    modifier: Modifier = Modifier
) {
    val marketHistory = remember(priceHistory) { priceHistory.map(PricePoint::toGraphPoint) }
    val userPurchases = remember(purchases) { purchases.map(Purchase::toGraphPurchase) }

    if (marketHistory.isEmpty()) return

    val borderBrush = Brush.linearGradient(
        colors = listOf(Gray500, Gray300),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val animationProgress = remember { Animatable(0f) }

    var isAnimationInitialized by remember { mutableStateOf(false) }


    LaunchedEffect(marketHistory) {
        if (marketHistory.isNotEmpty()) {
            isAnimationInitialized = false
            animationProgress.snapTo(0f)
            isAnimationInitialized = true
            animationProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 800,
                    easing = LinearOutSlowInEasing
                )
            )
        }
    }

    if (!isAnimationInitialized || marketHistory.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, borderBrush), RoundedCornerShape(16.dp))
            .padding(top = 20.dp, bottom = 12.dp, start = 12.dp, end = 20.dp)
    ) {


        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
        ) {

            val totalWidth = size.width
            val totalHeight = size.height


            val paddingLeft = 32.dp.toPx()
            val paddingBottom = 32.dp.toPx()

            val graphWidth = totalWidth - paddingLeft
            val graphHeight = totalHeight - paddingBottom

            val marketMax = marketHistory.maxOfOrNull { it.value } ?: 0.0
            val marketMin = marketHistory.minOfOrNull { it.value } ?: 0.0

            val userMax = userPurchases.maxOfOrNull { it.priceAtBuy } ?: 0.0
            val userMin = userPurchases.minOfOrNull { it.priceAtBuy } ?: 0.0

            val absoluteMax = maxOf(marketMax, userMax) * 1.05
            val absoluteMin = if (userMin > 0.0) minOf(marketMin, userMin) else marketMin

            val priceRange = if (absoluteMax == absoluteMin) 1.0 else absoluteMax - absoluteMin


            val stepYCount = 5
            val priceStep = priceRange / stepYCount

            val textPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.GRAY
                textSize = 11.dp.toPx()
                textAlign = android.graphics.Paint.Align.RIGHT
                isAntiAlias = true
            }

            for (i in 0..stepYCount) {
                val priceValue = absoluteMin + (i * priceStep)
                val y = graphHeight - (i * (graphHeight / stepYCount))

                drawContext.canvas.nativeCanvas.drawText(
                    String.format("%.0f", priceValue),
                    paddingLeft - 12.dp.toPx(),
                    y + 4.dp.toPx(),
                    textPaint
                )
            }

            val dashOnPx = 3.dp.toPx()
            val dashOffPx = 2.dp.toPx()

            val verticalGridPaint = android.graphics.Paint().apply {
                color = "#3D3D42".toColorInt()
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 1.dp.toPx()
                pathEffect = android.graphics.DashPathEffect(
                    floatArrayOf(dashOnPx, dashOffPx),
                    0f
                )
            }

            val stepX = graphWidth / (marketHistory.size - 1)
            val verticalLinesCount = 6
            val gridStepX = graphWidth / verticalLinesCount

            for (i in 0..verticalLinesCount) {

                val x = paddingLeft + (i * gridStepX)

                val verticalPath = android.graphics.Path().apply {
                    moveTo(x, 0f)
                    lineTo(x, graphHeight)
                }
                drawContext.canvas.nativeCanvas.drawPath(verticalPath, verticalGridPaint)
            }

            val horizontalPath = android.graphics.Path().apply {
                moveTo(paddingLeft, graphHeight)
                lineTo(size.width, graphHeight)
            }

            drawContext.canvas.nativeCanvas.drawPath(horizontalPath, verticalGridPaint)

            val linePath = Path()
            val fillPath = Path()

            marketHistory.forEachIndexed { index, point ->
                val x = paddingLeft + (index * stepX)
                val normalizedY = (point.value - absoluteMin) / priceRange
                val y = graphHeight - (normalizedY * graphHeight).toFloat()

                val animatedY = graphHeight - (graphHeight - y) * animationProgress.value

                if (index == 0) {
                    linePath.moveTo(x, animatedY)

                    fillPath.moveTo(x, graphHeight)
                    fillPath.lineTo(x, animatedY)
                } else {
                    linePath.lineTo(x, animatedY)
                    fillPath.lineTo(x, animatedY)
                }


                if (index == marketHistory.size - 1) {
                    fillPath.lineTo(x, graphHeight)
                    fillPath.close()
                }
            }

            val neonGradient = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF00FF66).copy(alpha = 0.25f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = graphHeight
            )
            drawPath(path = fillPath, brush = neonGradient)

            drawPath(
                path = linePath,
                color = Color(0xFF00FF66),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val apiDateFormat =
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            userPurchases.forEach { purchase ->
                val purchaseDateStr = dateFormatter.format(purchase.date)
                var matchingIndex =
                    marketHistory.indexOfFirst { it.date.startsWith(purchaseDateStr) }

                if (matchingIndex == -1) {
                    val purchaseTime = purchase.date

                    matchingIndex = marketHistory.mapIndexed { idx, point ->
                        try {
                            val marketTime = apiDateFormat.parse(point.date.take(10))?.time ?: 0L
                            idx to Math.abs(marketTime - purchaseTime)
                        } catch (e: Exception) {
                            idx to Long.MAX_VALUE
                        }
                    }
                        .filter { it.second < 48 * 60 * 60 * 1000L }
                        .minByOrNull { it.second }?.first ?: -1
                }

                if (matchingIndex != -1) {
                    val circleX = paddingLeft + (matchingIndex * stepX)
                    val normalizedPurchaseY = (purchase.priceAtBuy - absoluteMin) / priceRange
                    val circleY = graphHeight - (normalizedPurchaseY * graphHeight).toFloat()

                    val animatedCircleY =
                        graphHeight - (graphHeight - circleY) * animationProgress.value


                    drawCircle(
                        color = Color(0xFF0F0F10),
                        radius = 6.dp.toPx(),
                        center = Offset(circleX, animatedCircleY),
                        alpha = animationProgress.value
                    )

                    drawCircle(
                        color = Color(0xFFFFCD20),
                        radius = 4.dp.toPx(),
                        center = Offset(circleX, animatedCircleY),
                        alpha = animationProgress.value,
                    )
                }
            }

            textPaint.textAlign = android.graphics.Paint.Align.CENTER


            if (marketHistory.isNotEmpty()) {
                val apiDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val monthFormat = SimpleDateFormat("MM", Locale.getDefault())
                val yearFormat = SimpleDateFormat("yyyy", Locale.getDefault())

                val startDateParsed =
                    apiDateFormat.parse(marketHistory.first().date.take(10)) ?: java.util.Date()
                val endDateParsed =
                    apiDateFormat.parse(marketHistory.last().date.take(10)) ?: java.util.Date()

                val diffDays =
                    ((endDateParsed.time - startDateParsed.time) / (1000 * 60 * 60 * 24)).toInt()

                if (diffDays <= 45) {
                    val shortDateFormat = SimpleDateFormat("dd.MM", Locale.getDefault())
                    val dateIndices = listOf(0, marketHistory.size / 2, marketHistory.size - 1)

                    dateIndices.forEach { index ->
                        marketHistory.getOrNull(index)?.let { point ->
                            val parsed =
                                apiDateFormat.parse(point.date.take(10)) ?: java.util.Date()
                            val text = shortDateFormat.format(parsed)
                            val x = paddingLeft + (index * stepX)

                            textPaint.textAlign = when (index) {
                                0 -> android.graphics.Paint.Align.LEFT
                                marketHistory.size - 1 -> android.graphics.Paint.Align.RIGHT
                                else -> android.graphics.Paint.Align.CENTER
                            }
                            drawContext.canvas.nativeCanvas.drawText(
                                text,
                                x,
                                totalHeight - 4.dp.toPx(),
                                textPaint
                            )
                        }
                    }
                } else {
                    var lastMonthStr = ""
                    var lastYearStr = ""

                    val minPointsBetweenLabels =
                        15
                    var pointsSinceLastLabel = minPointsBetweenLabels

                    marketHistory.forEachIndexed { index, point ->
                        pointsSinceLastLabel++
                        try {
                            val currentDate =
                                apiDateFormat.parse(point.date.take(10)) ?: return@forEachIndexed
                            val currentMonthStr = monthFormat.format(currentDate)
                            val currentYearStr = yearFormat.format(currentDate)

                            val x = paddingLeft + (index * stepX)

                            if (currentMonthStr != lastMonthStr && index > 3 && index < marketHistory.size - 3) {
                                if (pointsSinceLastLabel >= minPointsBetweenLabels) {
                                    textPaint.textAlign = android.graphics.Paint.Align.CENTER

                                    drawContext.canvas.nativeCanvas.drawText(
                                        currentMonthStr,
                                        x,
                                        graphHeight + 16.dp.toPx(),
                                        textPaint
                                    )
                                    pointsSinceLastLabel = 0
                                }
                                lastMonthStr = currentMonthStr
                            }

                            if (currentYearStr != lastYearStr || index == 0) {
                                textPaint.textAlign =
                                    if (index == 0) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.CENTER

                                drawContext.canvas.nativeCanvas.drawText(
                                    currentYearStr,
                                    x,
                                    graphHeight + 32.dp.toPx(),
                                    textPaint
                                )
                                lastYearStr = currentYearStr
                            }

                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }
        }
    }
}

private data class GraphPoint(val date: String, val value: Double)

private data class GraphPurchase(val date: Long, val priceAtBuy: Double)

private fun PricePoint.toGraphPoint() = GraphPoint(date = date.toString(), value = pricePerGram.toDouble())

private fun Purchase.toGraphPurchase() = GraphPurchase(date = date.toUtcMillis(), priceAtBuy = pricePerGram.toDouble())
