package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.portfolio.SavingsTotal
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.NumberFormats
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.TotalChangeUi
import com.practicum.golddigger.presentation.model.TotalUi
import com.practicum.golddigger.presentation.model.labelRes
import java.math.BigDecimal
import java.math.RoundingMode

private val CardShape = RoundedCornerShape(24.dp)

// A gold card with dark text: the brand colour from light to deep, so the total stands out on
// the dark screen and its dark text stays readable on every part of it.
private val CardBrush = Brush.linearGradient(listOf(Color(0xFFFFE9A6), Color(0xFFFFCD20), Color(0xFFE3A500)))
private val OnCard = Color(0xFF1B1A17)
private val OnCardSecondary = Color(0xFF4A4231)
private val ChipBackground = Color(0x1F000000)
private val BarsWidth = 96.dp
private val BarsHeight = 36.dp
private val ChipHeight = 28.dp
private const val SEPARATOR = ", "

/**
 * Total of all savings: the sum in BYN, the assets it leaves out, and how the prices moved the
 * value of what is held over the period, as two chips and a row of bars. Read out as one heading.
 */
@Composable
fun SavingsCard(total: TotalUi, modifier: Modifier = Modifier) {
    val formats = rememberNumberFormats()
    val ready = total as? TotalUi.Ready
    val change = ready?.change as? TotalChangeUi.Ready
    val missing = ready?.let { missingText(it.total) }
    val description = listOfNotNull(
        stringResource(R.string.dashboard_total_title),
        if (ready == null) {
            stringResource(R.string.dashboard_a11y_loading)
        } else {
            ready.total.amount?.let { "${formats.money(it)} $CURRENCY_BYN" }
        },
        missing,
        change?.let { changeDescription(it, formats) },
    ).joinToString(SEPARATOR)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CardBrush)
            .clearAndSetSemantics {
                contentDescription = description
                heading()
            }
            .padding(20.dp),
    ) {
        // Title with the currency of the sum across from it.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.dashboard_total_title),
                style = MaterialTheme.typography.titleMedium,
                color = OnCard,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = CURRENCY_BYN,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = OnCard,
            )
        }
        // The sum with the change in percent across from it.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (ready == null) {
                    ShimmerBlock(OnCard, Modifier.size(width = 180.dp, height = 40.dp), RoundedCornerShape(10.dp))
                } else {
                    Text(
                        text = amountText(ready.total.amount, formats),
                        color = OnCard,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        // A long sum shrinks rather than pushing the percent off the card.
                        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 40.sp),
                    )
                }
            }
            when (val shown = ready?.change) {
                is TotalChangeUi.Ready -> Chip(
                    text = signedPercentText(shown.percent, formats),
                    modifier = Modifier.padding(start = 8.dp),
                )
                TotalChangeUi.Loading, null -> ShimmerBlock(
                    color = OnCard,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(width = 72.dp, height = ChipHeight),
                )
                TotalChangeUi.Unavailable -> Unit
            }
        }
        if (missing != null) {
            Text(text = missing, style = MaterialTheme.typography.bodySmall, color = OnCardSecondary)
        }
        // The change in BYN at the bottom left, the value over the period at the bottom right. The
        // row keeps its height while they load or are missing, so the card never jumps in size.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(BarsHeight),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when (val shown = ready?.change) {
                    is TotalChangeUi.Ready -> Chip("${formats.signedMoney(shown.amount)} $CURRENCY_BYN")
                    TotalChangeUi.Loading, null -> ShimmerBlock(OnCard, Modifier.size(width = 120.dp, height = ChipHeight))
                    TotalChangeUi.Unavailable -> Unit
                }
            }
            when (val shown = ready?.change) {
                is TotalChangeUi.Ready -> Bars(shown.bars)
                TotalChangeUi.Loading, null -> ShimmerBlock(OnCard, Modifier.size(BarsWidth, BarsHeight), RoundedCornerShape(6.dp))
                TotalChangeUi.Unavailable -> Unit
            }
        }
    }
}

// "+2.7%" or "-2.7%", as in the asset rows; a change that rounds to zero has no sign.
private fun signedPercentText(percent: BigDecimal, formats: NumberFormats): String =
    if (percent.setScale(1, RoundingMode.HALF_UP).signum() == 0) {
        formats.percent(BigDecimal.ZERO)
    } else {
        formats.signedPercent(percent)
    }

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = OnCard,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(ChipBackground)
            .height(ChipHeight)
            .wrapContentHeight()
            .padding(horizontal = 10.dp),
    )
}

/** Value of the savings over the period, one bar a day or a few, the last one in full colour. */
@Composable
private fun Bars(values: List<BigDecimal>) {
    Canvas(modifier = Modifier.size(BarsWidth, BarsHeight)) {
        if (values.isEmpty()) return@Canvas
        val numbers = values.map { it.toFloat() }
        val min = numbers.min()
        val span = (numbers.max() - min).takeIf { it > 0f }
        val gap = 2.dp.toPx()
        val width = ((size.width - gap * (numbers.size - 1)) / numbers.size).coerceAtLeast(1f)
        val lowest = size.height * 0.2f
        numbers.forEachIndexed { index, value ->
            // The lowest day still shows as a short bar; a flat period shows bars of one height.
            val height = if (span == null) size.height * 0.6f else lowest + (size.height - lowest) * (value - min) / span
            drawRoundRect(
                color = OnCard.copy(alpha = if (index == numbers.lastIndex) 1f else 0.45f),
                topLeft = Offset(index * (width + gap), size.height - height),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}

// "28,371.72" with the kopecks smaller, as on a banking card; the size is set by the text.
private fun amountText(amount: BigDecimal?, formats: NumberFormats) = buildAnnotatedString {
    if (amount == null) {
        append(NO_VALUE)
        return@buildAnnotatedString
    }
    val text = formats.money(amount.setScale(2, RoundingMode.HALF_UP))
    // The money format always ends in a separator and two digits.
    append(text.dropLast(3))
    withStyle(SpanStyle(fontSize = 0.6.em, fontWeight = FontWeight.Normal, color = OnCardSecondary)) { append(text.takeLast(3)) }
}

@Composable
@ReadOnlyComposable
private fun missingText(total: SavingsTotal): String? {
    val names = total.missingMetals.map { stringResource(it.labelRes()) } +
        total.missingCurrencies.map { stringResource(it.labelRes()) }
    return when {
        total.amount == null -> stringResource(R.string.dashboard_total_unknown)
        names.isNotEmpty() -> stringResource(R.string.dashboard_total_excluding, names.joinToString(SEPARATOR))
        else -> null
    }
}

// "up 4.6% over the period, +1,250.40 BYN"
@Composable
@ReadOnlyComposable
private fun changeDescription(change: TotalChangeUi.Ready, formats: NumberFormats): String {
    val percent = formats.percent(change.percent.abs())
    val trend = if (change.amount.signum() >= 0) {
        stringResource(R.string.dashboard_a11y_up, percent)
    } else {
        stringResource(R.string.dashboard_a11y_down, percent)
    }
    return "$trend$SEPARATOR${formats.signedMoney(change.amount)} $CURRENCY_BYN"
}
