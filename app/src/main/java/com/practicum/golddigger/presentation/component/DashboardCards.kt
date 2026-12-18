package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.portfolio.SavingsTotal
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.NumberFormats
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.CurrencyRowUi
import com.practicum.golddigger.presentation.model.MetalPriceUi
import com.practicum.golddigger.presentation.model.MetalRowUi
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.TotalUi
import com.practicum.golddigger.presentation.model.TrendUi
import com.practicum.golddigger.presentation.model.labelRes
import com.practicum.golddigger.presentation.theme.ui.GoldDiggerTheme
import com.practicum.golddigger.presentation.theme.ui.gradientBorder
import java.math.BigDecimal
import java.math.RoundingMode

private val CardShape = RoundedCornerShape(16.dp)
private val TrendWidth = 64.dp
private val TrendHeight = 28.dp
private const val DESCRIPTION_SEPARATOR = ", "
private const val WEIGHT_DECIMALS = 3

@Composable
fun TotalHeader(total: TotalUi, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val formats = rememberNumberFormats()
    Column(modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }) {
        Text(
            text = stringResource(R.string.dashboard_total_title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurfaceVariant,
        )
        Box(modifier = Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
            when (total) {
                TotalUi.Loading -> CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = colors.primary,
                    strokeWidth = 2.dp,
                )

                is TotalUi.Ready -> Text(
                    text = moneyText(total.total.amount, formats, MaterialTheme.typography.headlineMedium.toSpanStyle()),
                    color = colors.primary,
                )
            }
        }
        if (total is TotalUi.Ready) {
            missingText(total.total)?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun missingText(total: SavingsTotal): String? {
    val names = total.missingMetals.map { stringResource(it.labelRes()) } +
        total.missingCurrencies.map { stringResource(it.labelRes()) }
    return when {
        total.amount == null -> stringResource(R.string.dashboard_total_unknown)
        names.isNotEmpty() -> stringResource(R.string.dashboard_total_excluding, names.joinToString(DESCRIPTION_SEPARATOR))
        else -> null
    }
}

@Composable
fun AddFirstPurchaseCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    PromptCard(
        title = stringResource(R.string.dashboard_add_first_purchase),
        hint = stringResource(R.string.dashboard_add_first_purchase_hint),
        onOpen = onOpen,
        modifier = modifier,
    )
}

@Composable
fun AddCurrencyCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    PromptCard(
        title = stringResource(R.string.dashboard_add_currency),
        hint = stringResource(R.string.dashboard_add_currency_hint),
        onOpen = onOpen,
        modifier = modifier,
    )
}

@Composable
private fun PromptCard(title: String, hint: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.surfaceVariant)
            .gradientBorder(CardShape, colors)
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 48.dp)
            .padding(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Title of a group of rows with the period of all their trends. */
@Composable
fun SectionHeader(
    title: String,
    period: HistoryPeriod,
    onSelectPeriod: (HistoryPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        PeriodSelector(selected = period, onSelect = onSelectPeriod)
    }
}

/** Rows of assets in one card. */
@Composable
fun AssetList(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.surfaceVariant)
            .gradientBorder(CardShape, colors),
    ) {
        content()
    }
}

@Composable
fun MetalRow(row: MetalRowUi, divided: Boolean, onOpen: () -> Unit, onRetry: () -> Unit) {
    val formats = rememberNumberFormats()
    val name = stringResource(row.metal.labelRes())
    val worth = row.summary.currentWorth
    AssetRow(
        name = name,
        holding = stringResource(R.string.weight_grams, formats.weight(row.summary.totalWeight)),
        worth = worth,
        worthLoading = worth == null && row.price is MetalPriceUi.Loading,
        trend = row.trend,
        hasError = row.hasError,
        divided = divided,
        description = listOfNotNull(
            name,
            gramsDescription(row.summary.totalWeight, formats),
            worthDescription(worth, loading = row.price is MetalPriceUi.Loading, formats),
            trendDescription(row.trend, formats),
        ).joinToString(DESCRIPTION_SEPARATOR),
        onOpen = onOpen,
        onRetry = onRetry,
    )
}

@Composable
fun CurrencyRow(row: CurrencyRowUi, divided: Boolean, onOpen: () -> Unit, onRetry: () -> Unit) {
    val formats = rememberNumberFormats()
    val name = stringResource(row.currency.labelRes())
    val balance = "${formats.money(row.balance)} ${row.currency.name}"
    AssetRow(
        name = name,
        holding = balance,
        worth = row.worth,
        worthLoading = row.rate is RateUiState.Loading,
        trend = row.trend,
        hasError = row.hasError,
        divided = divided,
        description = listOfNotNull(
            name,
            balance,
            worthDescription(row.worth, loading = row.rate is RateUiState.Loading, formats),
            trendDescription(row.trend, formats),
        ).joinToString(DESCRIPTION_SEPARATOR),
        onOpen = onOpen,
        onRetry = onRetry,
    )
}

/**
 * One asset: what it is and how much of it there is, how its price moved over the period, and its
 * value, under a line when it is [divided] from the row above. The whole row opens the asset's
 * screen and is read out as one [description]; Retry, shown when something failed to load, is a
 * separate target.
 */
@Composable
private fun AssetRow(
    name: String,
    holding: String,
    worth: BigDecimal?,
    worthLoading: Boolean,
    trend: TrendUi,
    hasError: Boolean,
    divided: Boolean,
    description: String,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val formats = rememberNumberFormats()
    if (divided) HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.dashboard_open), role = Role.Button, onClick = onOpen)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = if (hasError) 4.dp else 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = holding,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TrendLine(trend)
            Column(modifier = Modifier.widthIn(min = 88.dp), horizontalAlignment = Alignment.End) {
                Box(modifier = Modifier.heightIn(min = 20.dp), contentAlignment = Alignment.CenterEnd) {
                    if (worthLoading) {
                        SmallProgress()
                    } else {
                        Text(text = moneyText(worth, formats), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                    }
                }
                Text(
                    text = changeText(trend, formats),
                    style = MaterialTheme.typography.bodySmall,
                    color = changeColor(trend),
                )
            }
        }
        if (hasError) {
            IconButton(onClick = onRetry) {
                Icon(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = stringResource(R.string.dashboard_retry, name),
                    tint = colors.primary,
                )
            }
        }
    }
}

/** The price over the period as a line, coloured by where it ended against where it started. */
@Composable
private fun TrendLine(trend: TrendUi) {
    Box(modifier = Modifier.size(TrendWidth, TrendHeight), contentAlignment = Alignment.Center) {
        when (trend) {
            TrendUi.Loading -> SmallProgress()
            TrendUi.Empty, is TrendUi.Error -> Text(
                text = NO_VALUE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is TrendUi.Ready -> Sparkline(trend.points, changeColor(trend))
        }
    }
}

@Composable
private fun Sparkline(points: List<BigDecimal>, color: Color) {
    Canvas(modifier = Modifier.size(TrendWidth, TrendHeight)) {
        if (points.size < 2) return@Canvas
        val values = points.map { it.toFloat() }
        val min = values.min()
        val span = (values.max() - min).takeIf { it > 0f } ?: 1f
        val stroke = 1.5.dp.toPx()
        val usable = size.height - stroke
        val path = Path()
        values.forEachIndexed { index, value ->
            val point = Offset(
                x = size.width * index / (values.size - 1),
                // A flat period draws a line through the middle.
                y = if (values.max() == min) size.height / 2 else stroke / 2 + usable * (1f - (value - min) / span),
            )
            if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun changeText(trend: TrendUi, formats: NumberFormats): String {
    val change = (trend as? TrendUi.Ready)?.change ?: return NO_VALUE
    // A change that rounds to zero is shown without a sign rather than as "-0.0%".
    return if (isRoundedZero(change)) formats.percent(BigDecimal.ZERO) else formats.signedPercent(change)
}

@Composable
private fun changeColor(trend: TrendUi): Color {
    val change = (trend as? TrendUi.Ready)?.change
    return when {
        change == null || isRoundedZero(change) -> MaterialTheme.colorScheme.onSurfaceVariant
        change.signum() > 0 -> GoldDiggerTheme.colors.gain
        else -> GoldDiggerTheme.colors.loss
    }
}

// The sign and colour follow the number shown, which is rounded to one decimal.
private fun isRoundedZero(value: BigDecimal): Boolean = value.setScale(1, RoundingMode.HALF_UP).signum() == 0

@Composable
private fun SmallProgress() {
    CircularProgressIndicator(
        modifier = Modifier.size(16.dp),
        color = MaterialTheme.colorScheme.primary,
        strokeWidth = 2.dp,
    )
}

@Composable
private fun moneyText(
    amount: BigDecimal?,
    formats: NumberFormats,
    amountStyle: SpanStyle = SpanStyle(fontWeight = FontWeight.Bold),
): AnnotatedString = buildAnnotatedString {
    if (amount == null) {
        append(NO_VALUE)
        return@buildAnnotatedString
    }
    withStyle(amountStyle.merge(SpanStyle(fontWeight = FontWeight.Bold))) { append(formats.money(amount)) }
    append(" ")
    withStyle(MaterialTheme.typography.labelSmall.toSpanStyle()) { append(CURRENCY_BYN) }
}

@Composable
@ReadOnlyComposable
private fun worthDescription(worth: BigDecimal?, loading: Boolean, formats: NumberFormats): String = when {
    worth != null -> "${formats.money(worth)} $CURRENCY_BYN"
    loading -> stringResource(R.string.dashboard_a11y_loading)
    else -> stringResource(R.string.dashboard_a11y_no_price)
}

// "up 2.9% over the period"
@Composable
@ReadOnlyComposable
private fun trendDescription(trend: TrendUi, formats: NumberFormats): String? {
    val change = (trend as? TrendUi.Ready)?.change ?: return null
    val shown = formats.percent(change.abs())
    return when {
        isRoundedZero(change) -> stringResource(R.string.dashboard_a11y_unchanged)
        change.signum() > 0 -> stringResource(R.string.dashboard_a11y_up, shown)
        else -> stringResource(R.string.dashboard_a11y_down, shown)
    }
}

@Composable
@ReadOnlyComposable
private fun gramsDescription(weight: BigDecimal, formats: NumberFormats): String {
    val text = formats.weight(weight)
    // The plural form follows the number read out, which is rounded to three decimals.
    val shown = weight.setScale(WEIGHT_DECIMALS, RoundingMode.HALF_UP).stripTrailingZeros()
    val whole = shown.scale() <= 0
    return if (whole && shown < BigDecimal(Int.MAX_VALUE)) {
        pluralStringResource(R.plurals.dashboard_a11y_grams, shown.toInt(), text)
    } else {
        stringResource(R.string.dashboard_a11y_grams_fraction, text)
    }
}
