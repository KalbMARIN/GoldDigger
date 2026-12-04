package com.practicum.golddigger.presentation.screen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.withSave
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.component.CurrencyText
import com.practicum.golddigger.domain.portfolio.RateSource
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.GoldSummaryUi
import com.practicum.golddigger.presentation.model.ProfitTrend
import com.practicum.golddigger.presentation.theme.ui.Gray300
import com.practicum.golddigger.presentation.theme.ui.Gray500


@Composable
fun SummaryCard(
    summary: GoldSummaryUi,
    selectedMetal: MetalType
) {
    val formats = rememberNumberFormats()

    val barImage = when (selectedMetal) {
        MetalType.GOLD -> R.drawable.gold_bar
        MetalType.SILVER -> R.drawable.silver_bar
        MetalType.PLATINUM -> R.drawable.platinum_bar
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(Gray500, Gray300),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
    Box(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface // Глубокий темный
            ),
            border = BorderStroke(1.dp, borderBrush),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Row(
                modifier = Modifier.height(190.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(124.dp)
                ) {

                    val infiniteTransition = rememberInfiniteTransition(label = "ShimmerTransition")
                    // Общее время цикла = 4.5 секунды (полет) + 6 секунд (пауза) = 10.5 секунд
                    val totalCycleDuration = 3500 + 6000
                    val shimmerX by infiniteTransition.animateFloat(
                        initialValue = -5f,
                        targetValue = 5f,
                        animationSpec = infiniteRepeatable(
                            // Блик пролетает за 1.5 секунды, а потом ждет 3 секунды перед новым стартом
                            animation = keyframes {
                                durationMillis = totalCycleDuration

                                (-5f) at 0 using FastOutSlowInEasing
                                5f at 3500 using FastOutSlowInEasing

                                5f at totalCycleDuration using FastOutSlowInEasing
                            },
                            repeatMode = RepeatMode.Restart,
                            initialStartOffset = StartOffset(6000)
                        ),
                        label = "ShimmerX"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(140.dp) // Делаем область тени пошире для о-о-очень мягкого перехода
                            .padding(start = 88.dp) // Сдвигаем начало тени к правому краю слитка
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.9f), // У самого слитка — темно
                                        Color.Transparent          // В сторону текста — тает
                                    )
                                )
                            )
                    )

                    Image(
                        painter = painterResource(id = barImage),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxHeight() // Занимает ровно 115dp по ширине
                            .width(110.dp)
                            .align(Alignment.CenterStart)
                            .padding(start = 1.dp, bottom = 1.dp, top = 1.dp) // Чтобы не перекрывать рамку карточки

                            .clip(
                                RoundedCornerShape(
                                    topStart = 15.dp,
                                    bottomStart = 15.dp
                                )

                            )
                            .drawWithContent {
                                val clipPath = Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            left = 0f,
                                            top = 0f,
                                            right = size.width,
                                            bottom = size.height,
                                            // Скругляем только левый топ и левый боттом на 15dp
                                            topLeftCornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                                            bottomLeftCornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                                            topRightCornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                                            bottomRightCornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx())
                                        )
                                    )
                                }

                                drawContext.canvas.withSave {
                                    drawContext.canvas.clipPath(clipPath)

                                    drawContent() // Рисуем слиток внутри маски

                                    // Математика твоего блика (оставляем без изменений)
                                    val width = size.width
                                    val height = size.height
                                    val xPosition = width * shimmerX
                                    val shimmerWidth = 20.dp.toPx()
                                    val angleOffset = (60.dp).toPx()

                                    val shimmerBrush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.0f),
                                            Color.White.copy(alpha = 0.4f),
                                            Color.White.copy(alpha = 0.0f)
                                        ),
                                        start = Offset(xPosition, 0f),
                                        end = Offset(xPosition + shimmerWidth + angleOffset, height)
                                    )

                                    drawRect(brush = shimmerBrush)
                                }
                            },
                        contentScale = ContentScale.FillBounds
                    )
                }


                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 12.dp, bottom = 16.dp, start = 4.dp, end = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.purchased_grams),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant, // Твой BackgroundDark (1A1A1D)
                            shape = RoundedCornerShape(16.dp), // Небольшое скругление
                            modifier = Modifier
                                .wrapContentSize()

                        ) {
                            Text(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                text = formats.weight(summary.totalWeight),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.Bottom) {
                        CurrencyText(
                            amount = summary.currentWorth?.let(formats::money) ?: NO_VALUE,
                            currency = if (summary.currentWorth != null) CURRENCY_BYN else "",
                            amountStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            currencyStyle = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (summary.rateSource == RateSource.NBRB) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.valued_by_nbrb),
                                color = Gray500,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }


                    Spacer(modifier = Modifier.height(4.dp))

                    val profitColor = when (summary.trend) {
                        ProfitTrend.GAIN -> MaterialTheme.colorScheme.secondary
                        ProfitTrend.LOSS -> MaterialTheme.colorScheme.tertiary
                        ProfitTrend.NEUTRAL -> Gray500
                    }

                    val profit = summary.profit
                    Text(
                        text = buildAnnotatedString {
                            if (profit == null) {
                                append(NO_VALUE)
                            } else {
                                withStyle(style = SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                    append(formats.signedMoney(profit))
                                }
                                append(" ")
                                withStyle(style = MaterialTheme.typography.labelSmall.toSpanStyle()) {
                                    append(CURRENCY_BYN)
                                }
                                summary.profitPercent?.let { percent ->
                                    append(" ")
                                    withStyle(style = MaterialTheme.typography.bodyMedium.toSpanStyle().copy(fontWeight = FontWeight.Normal)) {
                                        append("(${formats.signedPercent(percent)})")
                                    }
                                }
                            }
                        },
                        color = profitColor,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.surfaceTint // Темный разделитель
                    )

                    Row(modifier = Modifier.fillMaxWidth()) {
                        SummaryStat(
                            label = stringResource(R.string.spent_byn),
                            value = formats.money(summary.totalInvested),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStat(
                            label = stringResource(R.string.average_price_byn_per_gram),
                            value = summary.averagePrice?.let(formats::money) ?: NO_VALUE,
                            modifier = Modifier.weight(1f),
                            alignment = Alignment.End
                        )
                    }

                }
            }
        }
    }
}


@Composable
private fun SummaryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelSmall
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
        )
    }
}


@Composable
fun InfoColumn(label: String, value: String) {
    Column {
        Text(text = label, color = Color.Gray, style = MaterialTheme.typography.labelSmall)
        Text(text = value, color = Color.White, style = MaterialTheme.typography.bodyLarge)
    }
}