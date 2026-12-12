package com.practicum.golddigger.presentation.component

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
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
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.GoldSummaryUi
import com.practicum.golddigger.presentation.model.ProfitTrend
import com.practicum.golddigger.presentation.theme.ui.GoldDiggerTheme
import com.practicum.golddigger.presentation.theme.ui.outlineGradient

private val BarWidth = 110.dp
private val TextStart = 124.dp
private val ShadeStart = 88.dp
private val ShadeWidth = 52.dp
private val BarCorner = 15.dp
private val MenuEndOverhang = 16.dp
private const val LARGE_FONT_SCALE = 1.3f
private const val SHIMMER_SWEEP_MILLIS = 3500
private const val SHIMMER_PAUSE_MILLIS = 6000

@Composable
fun SummaryCard(
    summary: GoldSummaryUi,
    selectedMetal: MetalType,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineGradient()),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        val showBar = LocalDensity.current.fontScale < LARGE_FONT_SCALE
        Box {
            if (showBar) Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = ShadeStart)
                        .width(ShadeWidth)
                        .background(
                            Brush.horizontalGradient(
                                listOf(MaterialTheme.colorScheme.scrim.copy(alpha = 0.9f), Color.Transparent),
                            ),
                        ),
                )
                MetalBar(
                    metal = selectedMetal,
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(BarWidth)
                        .padding(vertical = 1.dp)
                        .padding(start = 1.dp),
                )
            }
            SummaryValues(
                summary = summary,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                modifier = Modifier.padding(top = 12.dp, bottom = 16.dp, start = if (showBar) TextStart else 16.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun MetalBar(metal: MetalType, modifier: Modifier = Modifier) {
    val image = when (metal) {
        MetalType.GOLD -> R.drawable.gold_bar
        MetalType.SILVER -> R.drawable.silver_bar
        MetalType.PLATINUM -> R.drawable.platinum_bar
    }
    val shimmerColor = MaterialTheme.colorScheme.onSurface
    val transition = rememberInfiniteTransition(label = "Shimmer")
    val cycle = SHIMMER_SWEEP_MILLIS + SHIMMER_PAUSE_MILLIS
    val shimmerX by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = cycle
                (-5f) at 0 using FastOutSlowInEasing
                5f at SHIMMER_SWEEP_MILLIS using FastOutSlowInEasing
                5f at cycle using FastOutSlowInEasing
            },
            repeatMode = RepeatMode.Restart,
            initialStartOffset = StartOffset(SHIMMER_PAUSE_MILLIS),
        ),
        label = "ShimmerX",
    )

    Image(
        painter = painterResource(id = image),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
            .clip(RoundedCornerShape(BarCorner))
            .drawWithContent {
                drawContent()
                val x = size.width * shimmerX
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            shimmerColor.copy(alpha = 0f),
                            shimmerColor.copy(alpha = 0.4f),
                            shimmerColor.copy(alpha = 0f),
                        ),
                        start = Offset(x, 0f),
                        end = Offset(x + 80.dp.toPx(), size.height),
                    ),
                )
            },
    )
}

@Composable
private fun SummaryValues(
    summary: GoldSummaryUi,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formats = rememberNumberFormats()
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.purchased_grams),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            // The menu button reaches into the card's end padding so its icon lines up with the edge.
            Row(
                modifier = Modifier.offset(x = MenuEndOverhang),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
                    Text(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        text = formats.weight(summary.totalWeight),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                BackupMenu(
                    onExport = onExportBackup,
                    onImport = onImportBackup,
                    modifier = Modifier.withoutLayoutHeight(),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = buildAnnotatedString {
                withStyle(MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp).toSpanStyle()) {
                    append(summary.currentWorth?.let(formats::money) ?: NO_VALUE)
                }
                if (summary.currentWorth != null) {
                    append(" ")
                    withStyle(MaterialTheme.typography.labelMedium.toSpanStyle()) { append(CURRENCY_BYN) }
                }
            },
            color = colors.primary,
        )

        Spacer(modifier = Modifier.height(4.dp))

        val profitColor = when (summary.trend) {
            ProfitTrend.GAIN -> GoldDiggerTheme.colors.gain
            ProfitTrend.LOSS -> GoldDiggerTheme.colors.loss
            ProfitTrend.NEUTRAL -> colors.onSurfaceVariant
        }
        val profit = summary.profit
        Text(
            text = buildAnnotatedString {
                if (profit == null) {
                    append(NO_VALUE)
                } else {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(formats.signedMoney(profit)) }
                    append(" ")
                    withStyle(MaterialTheme.typography.labelSmall.toSpanStyle()) { append(CURRENCY_BYN) }
                    summary.profitPercent?.let { percent ->
                        append(" (${formats.signedPercent(percent)})")
                    }
                }
            },
            color = profitColor,
            style = MaterialTheme.typography.bodyMedium,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), thickness = 1.dp, color = colors.outline)

        val spent = stringResource(R.string.spent_byn)
        val spentValue = formats.money(summary.totalInvested)
        val average = stringResource(R.string.average_price_byn_per_gram)
        val averageValue = summary.averagePrice?.let(formats::money) ?: NO_VALUE
        if (LocalDensity.current.fontScale < LARGE_FONT_SCALE) {
            Row(modifier = Modifier.fillMaxWidth()) {
                SummaryStat(label = spent, value = spentValue, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                SummaryStat(label = average, value = averageValue, modifier = Modifier.weight(1f), alignment = Alignment.End)
            }
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryStat(label = spent, value = spentValue)
                SummaryStat(label = average, value = averageValue)
            }
        }
    }
}

@Composable
private fun SummaryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start,
) {
    val labelStyle = MaterialTheme.typography.labelSmall
    val valueStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = labelStyle,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = labelStyle.fontSize),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurface,
            style = valueStyle,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = valueStyle.fontSize),
        )
    }
}

/**
 * Keeps the full 48 dp touch target but takes no height in the row, so the button does not push
 * the rest of the card down; it stays centred on the row it sits in.
 */
private fun Modifier.withoutLayoutHeight() = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
}
