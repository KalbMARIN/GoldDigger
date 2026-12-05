package com.practicum.golddigger.presentation.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.practicum.golddigger.presentation.chart.ChartModel
import com.practicum.golddigger.presentation.chart.XTickUnit
import com.practicum.golddigger.presentation.theme.ui.GoldDiggerTheme
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val APPEAR_DURATION_MILLIS = 800

@Composable
fun PriceGraph(
    model: ChartModel,
    averageLabel: String?,
    modifier: Modifier = Modifier,
    lineColor: Color = GoldDiggerTheme.colors.chartLine,
) {
    val colors = MaterialTheme.colorScheme
    val gridColor = colors.outline
    val markerColor = colors.primary
    val markerRimColor = colors.background
    val labelStyle = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp)
    val averageColor = colors.primary
    val averageStyle = TextStyle(color = averageColor, fontSize = 11.sp)

    val locale = LocalConfiguration.current.locales[0]
    val yLabels = remember(model, locale) { yLabels(model, locale) }
    val xLabels = remember(model, locale) { xLabels(model, locale) }
    val textMeasurer = rememberTextMeasurer()

    val progress = remember { Animatable(0f) }
    LaunchedEffect(progress) {
        progress.animateTo(1f, tween(APPEAR_DURATION_MILLIS, easing = LinearOutSlowInEasing))
    }

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                val yTexts = yLabels.map { textMeasurer.measure(it, labelStyle) }
                val xTexts = xLabels.map { textMeasurer.measure(it, labelStyle) }
                val labelGap = 6.dp.toPx()
                val lineHeight = (yTexts + xTexts).maxOfOrNull { it.size.height }?.toFloat() ?: 0f

                val rimRadius = 6.dp.toPx()
                val dotRadius = 4.dp.toPx()
                val gutter = (yTexts.maxOfOrNull { it.size.width } ?: 0) + labelGap
                val left = gutter + rimRadius
                val right = size.width - rimRadius
                val top = lineHeight / 2
                val bottom = size.height - lineHeight - labelGap
                val plotWidth = right - left
                val plotHeight = bottom - top

                fun px(x: Float) = left + x * plotWidth
                fun py(y: Float) = bottom - y * plotHeight

                val line = Path()
                val fill = Path()
                model.xs.indices.forEach { i ->
                    val x = px(model.xs[i])
                    val y = py(model.ys[i])
                    if (i == 0) {
                        line.moveTo(x, y)
                        fill.moveTo(x, bottom)
                        fill.lineTo(x, y)
                    } else {
                        line.lineTo(x, y)
                        fill.lineTo(x, y)
                    }
                }
                if (model.xs.isNotEmpty()) {
                    fill.lineTo(px(model.xs.last()), bottom)
                    fill.close()
                }

                val fillBrush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                    startY = top,
                    endY = bottom,
                )
                val lineStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                val gridStroke = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())),
                )
                val markerX = FloatArray(model.markers.size) { px(model.markers[it].x) }
                val markerY = FloatArray(model.markers.size) { py(model.markers[it].y) }
                val yLabelTop = FloatArray(yTexts.size) {
                    (py(model.yTicks[it].y) - yTexts[it].size.height / 2f)
                        .coerceIn(0f, size.height - yTexts[it].size.height)
                }
                val xLabelLeft = FloatArray(xTexts.size) {
                    (px(model.xTicks[it].x) - xTexts[it].size.width / 2f)
                        .coerceIn(left, size.width - xTexts[it].size.width)
                }
                val xLabelTop = bottom + labelGap
                val averageText = averageLabel?.let { textMeasurer.measure(it, averageStyle) }
                val averageLineY = model.averageY?.let(::py) ?: 0f
                val averageStroke = Stroke(
                    width = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 4.dp.toPx())),
                )
                val averageLine = Path().apply {
                    moveTo(left, averageLineY)
                    lineTo(right, averageLineY)
                }
                val averageTextLeft = right - (averageText?.size?.width ?: 0)
                val averageTextTop = averageText?.let {
                    val above = averageLineY - it.size.height - 2.dp.toPx()
                    if (above >= top) above else averageLineY + 2.dp.toPx()
                } ?: 0f
                val grid = Path().apply {
                    model.xTicks.forEach { tick ->
                        moveTo(px(tick.x), top)
                        lineTo(px(tick.x), bottom)
                    }
                    moveTo(left, bottom)
                    lineTo(right, bottom)
                }
                val yLabelLeft = FloatArray(yTexts.size) { gutter - labelGap - yTexts[it].size.width }

                onDrawBehind {
                    drawPath(grid, gridColor, style = gridStroke)

                    for (i in yTexts.indices) {
                        drawText(yTexts[i], topLeft = Offset(yLabelLeft[i], yLabelTop[i]))
                    }
                    for (i in xTexts.indices) {
                        drawText(xTexts[i], topLeft = Offset(xLabelLeft[i], xLabelTop))
                    }

                    val p = progress.value
                    withTransform({ scale(scaleX = 1f, scaleY = p, pivot = Offset(0f, bottom)) }) {
                        drawPath(fill, fillBrush)
                        drawPath(line, lineColor, style = lineStroke)
                    }

                    if (model.averageY != null) {
                        drawPath(averageLine, averageColor, alpha = p, style = averageStroke)
                        if (averageText != null) {
                            drawText(averageText, topLeft = Offset(averageTextLeft, averageTextTop), alpha = p)
                        }
                    }

                    for (i in markerX.indices) {
                        val center = Offset(markerX[i], bottom - (bottom - markerY[i]) * p)
                        drawCircle(markerRimColor, rimRadius, center, alpha = p)
                        drawCircle(markerColor, dotRadius, center, alpha = p)
                    }
                }
            },
    )
}

private fun yLabels(model: ChartModel, locale: Locale): List<String> {
    val format = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        minimumFractionDigits = model.yFractionDigits
        maximumFractionDigits = model.yFractionDigits
    }
    return model.yTicks.map { format.format(it.value) }
}

private fun xLabels(model: ChartModel, locale: Locale): List<String> {
    val day = DateTimeFormatter.ofPattern("d MMM", locale)
    val month = DateTimeFormatter.ofPattern("LLL", locale)
    val year = DateTimeFormatter.ofPattern("yyyy", locale)
    return model.xTicks.map { tick ->
        when {
            tick.unit == XTickUnit.DAY -> day.format(tick.date)
            tick.unit == XTickUnit.MONTH && tick.date.monthValue != 1 -> month.format(tick.date)
            else -> year.format(tick.date)
        }
    }
}
