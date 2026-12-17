package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.portfolio.RateSource
import com.practicum.golddigger.domain.portfolio.SavingsTotal
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.presentation.format.CURRENCY_BYN
import com.practicum.golddigger.presentation.format.NO_VALUE
import com.practicum.golddigger.presentation.format.NumberFormats
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.ChartUiState
import com.practicum.golddigger.presentation.model.CurrenciesUi
import com.practicum.golddigger.presentation.model.CurrencyCardUi
import com.practicum.golddigger.presentation.model.GoldSummaryUi
import com.practicum.golddigger.presentation.model.MetalCardUi
import com.practicum.golddigger.presentation.model.MetalPriceUi
import com.practicum.golddigger.presentation.model.MetalsUi
import com.practicum.golddigger.presentation.model.ProfitTrend
import com.practicum.golddigger.presentation.model.RateUiState
import com.practicum.golddigger.presentation.model.TotalUi
import com.practicum.golddigger.presentation.model.labelRes
import com.practicum.golddigger.presentation.model.messageRes
import com.practicum.golddigger.presentation.theme.ui.GoldDiggerTheme
import com.practicum.golddigger.presentation.theme.ui.gradientBorder
import java.math.BigDecimal
import java.math.RoundingMode

private val CompactChartHeight = 120.dp
private val CardShape = RoundedCornerShape(16.dp)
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
fun MetalsCard(
    metals: MetalsUi.Ready,
    onSelectMetal: (MetalType) -> Unit,
    onSelectPeriod: (HistoryPeriod) -> Unit,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = metals.card
    val formats = rememberNumberFormats()
    val name = stringResource(card.metal.labelRes())
    val summary = card.summary
    val description = metalDescription(name, card, formats)
    DashboardCard(
        description = description,
        error = (card.price as? MetalPriceUi.Error)?.error ?: (card.chart as? ChartUiState.Error)?.error,
        onOpen = onOpen,
        onRetry = onRetry,
        modifier = modifier,
        header = {
            CardHeader(
                options = metals.options,
                selected = card.metal,
                label = { stringResource(it.labelRes()) },
                onSelect = onSelectMetal,
                period = metals.period,
                onSelectPeriod = onSelectPeriod,
            )
        },
    ) {
        CompactChart(card.chart)
        ValueRow(label = stringResource(R.string.dashboard_price)) {
            when (val price = card.price) {
                MetalPriceUi.Loading -> SmallProgress()
                is MetalPriceUi.Error -> ValueText(AnnotatedString(NO_VALUE))
                is MetalPriceUi.Ready -> ValueText(
                    buildAnnotatedString {
                        append(valueWithUnit(formats.money(price.rate.pricePerGram), stringResource(R.string.currency_per_gram)))
                        withStyle(MaterialTheme.typography.labelSmall.toSpanStyle()) {
                            append(" (${stringResource(price.rate.source.labelRes())})")
                        }
                    },
                )
            }
        }
        ValueRow(label = stringResource(R.string.currency_balance_label)) {
            ValueText(
                buildAnnotatedString {
                    append(valueWithUnit(stringResource(R.string.weight_grams, formats.weight(summary.totalWeight)), ""))
                    append(" ≈ ")
                    append(moneyText(summary.currentWorth, formats))
                },
            )
        }
        ValueRow(label = stringResource(R.string.dashboard_result)) {
            ValueText(profitText(summary, formats), color = profitColor(summary.trend))
        }
        ValueRow(label = stringResource(R.string.dashboard_break_even)) {
            ValueText(
                summary.averagePrice?.let { valueWithUnit(formats.money(it), stringResource(R.string.currency_per_gram)) }
                    ?: AnnotatedString(NO_VALUE),
            )
        }
    }
}

@Composable
fun CurrenciesCard(
    currencies: CurrenciesUi.Ready,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onSelectPeriod: (HistoryPeriod) -> Unit,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = currencies.card
    val formats = rememberNumberFormats()
    val name = stringResource(card.currency.labelRes())
    val deviation = deviationText(card.deviation)
    val description = currencyDescription(name, card, deviation, formats)
    DashboardCard(
        description = description,
        error = (card.rate as? RateUiState.Error)?.error ?: (card.chart as? ChartUiState.Error)?.error,
        onOpen = onOpen,
        onRetry = onRetry,
        modifier = modifier,
        header = {
            CardHeader(
                options = currencies.options,
                selected = card.currency,
                label = { stringResource(it.labelRes()) },
                onSelect = onSelectCurrency,
                period = currencies.period,
                onSelectPeriod = onSelectPeriod,
            )
        },
    ) {
        CompactChart(card.chart)
        ValueRow(label = stringResource(R.string.currency_rate_label_plain)) {
            when (val rate = card.rate) {
                RateUiState.Loading -> SmallProgress()
                is RateUiState.Error -> ValueText(AnnotatedString(NO_VALUE))
                is RateUiState.Ready -> ValueText(valueWithUnit(formats.rate(rate.rate.perUnit), CURRENCY_BYN))
            }
        }
        ValueRow(label = stringResource(R.string.currency_balance_label)) {
            ValueText(
                buildAnnotatedString {
                    append(valueWithUnit(formats.money(card.balance), card.currency.name))
                    append(" ≈ ")
                    append(moneyText(card.worth, formats))
                },
            )
        }
        Text(
            text = deviation,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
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

/**
 * Whole card opens the screen of the asset shown. Its content is read out as one [description];
 * the [header] with its selectors and Retry stay separate targets.
 */
@Composable
private fun DashboardCard(
    description: String,
    error: DomainError?,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.surfaceVariant)
            .gradientBorder(CardShape, colors)
            .clickable(onClickLabel = stringResource(R.string.dashboard_open), role = Role.Button, onClick = onOpen)
            .padding(top = 12.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
    ) {
        header()
        Column(modifier = Modifier.clearAndSetSemantics { contentDescription = description }) {
            content()
        }
        if (error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(error.messageRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.chart_retry), color = colors.primary)
                }
            }
        }
    }
}

/**
 * Picker of the asset shown, or its name when there is only one, then the period of the chart.
 * The name is not read out on its own: the card's description starts with it.
 */
@Composable
private fun <T> CardHeader(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    period: HistoryPeriod,
    onSelectPeriod: (HistoryPeriod) -> Unit,
) {
    if (options.size > 1) {
        TabSelector(
            options = options,
            selected = selected,
            label = label,
            onSelect = onSelect,
            actionLabel = { stringResource(R.string.dashboard_show, label(it)) },
        )
    } else {
        Text(
            text = label(selected),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        PeriodSelector(selected = period, onSelect = onSelectPeriod)
    }
}

@Composable
private fun CompactChart(state: ChartUiState) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(CompactChartHeight),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            ChartUiState.Loading -> CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = colors.primary,
                strokeWidth = 3.dp,
            )

            ChartUiState.Empty -> ChartNote(stringResource(R.string.chart_empty))
            is ChartUiState.Error -> ChartNote(stringResource(R.string.dashboard_chart_unavailable))
            is ChartUiState.Ready -> PriceGraph(
                model = state.model,
                averageLabel = null,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ChartNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ValueRow(label: String, value: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp),
        )
        Spacer(Modifier.weight(1f))
        value()
    }
}

@Composable
private fun ValueText(text: AnnotatedString, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        textAlign = TextAlign.End,
    )
}

@Composable
private fun SmallProgress() {
    CircularProgressIndicator(
        modifier = Modifier.size(16.dp),
        color = MaterialTheme.colorScheme.primary,
        strokeWidth = 2.dp,
    )
}

@Composable
private fun valueWithUnit(value: String, unit: String): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(value) }
    if (unit.isNotEmpty()) {
        append(" ")
        withStyle(MaterialTheme.typography.labelSmall.toSpanStyle()) { append(unit) }
    }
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
private fun profitText(summary: GoldSummaryUi, formats: NumberFormats): AnnotatedString {
    val profit = summary.profit ?: return AnnotatedString(NO_VALUE)
    return buildAnnotatedString {
        append(valueWithUnit(formats.signedMoney(profit), CURRENCY_BYN))
        summary.profitPercent?.let { append(" (${formats.signedPercent(it)})") }
    }
}

@Composable
private fun profitColor(trend: ProfitTrend): Color = when (trend) {
    ProfitTrend.GAIN -> GoldDiggerTheme.colors.gain
    ProfitTrend.LOSS -> GoldDiggerTheme.colors.loss
    ProfitTrend.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun RateSource.labelRes(): Int = when (this) {
    RateSource.BANK_BUYBACK -> R.string.dashboard_source_bank
    RateSource.NBRB -> R.string.dashboard_source_nbrb
}

// "Gold, 60 grams, 21,830.00 BYN, minus 11.4%, break-even at 410.64 BYN per gram"
@Composable
@ReadOnlyComposable
private fun metalDescription(name: String, card: MetalCardUi, formats: NumberFormats): String {
    val summary = card.summary
    val worth = summary.currentWorth
    val percent = summary.profitPercent
    val parts = listOfNotNull(
        name,
        gramsDescription(summary.totalWeight, formats),
        when {
            worth != null -> "${formats.money(worth)} $CURRENCY_BYN"
            card.price is MetalPriceUi.Loading -> stringResource(R.string.dashboard_a11y_loading)
            else -> stringResource(R.string.dashboard_a11y_no_price)
        },
        percent?.let {
            // The sign is said only when the rounded number is not zero, as on screen.
            val shown = formats.percent(it.abs())
            when {
                shown == formats.percent(BigDecimal.ZERO) -> shown
                it.signum() > 0 -> stringResource(R.string.dashboard_a11y_plus, shown)
                else -> stringResource(R.string.dashboard_a11y_minus, shown)
            }
        },
        summary.averagePrice?.let { stringResource(R.string.dashboard_a11y_break_even, formats.money(it)) },
    )
    return parts.joinToString(DESCRIPTION_SEPARATOR)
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

// "US dollar, NBRB rate 3.0385 BYN, 500.00 USD, 1,519.25 BYN, 1.2% above the average for the period"
@Composable
@ReadOnlyComposable
private fun currencyDescription(name: String, card: CurrencyCardUi, deviation: String, formats: NumberFormats): String {
    val rate = card.rate
    val balance = card.balance
    val parts = listOfNotNull(
        name,
        when (rate) {
            RateUiState.Loading -> stringResource(R.string.dashboard_a11y_loading)
            is RateUiState.Error -> stringResource(R.string.dashboard_a11y_no_rate)
            is RateUiState.Ready -> stringResource(R.string.dashboard_a11y_rate, formats.rate(rate.rate.perUnit))
        },
        "${formats.money(balance)} ${card.currency.name}",
        card.worth?.let { "${formats.money(it)} $CURRENCY_BYN" },
        deviation.takeIf { it != NO_VALUE },
    )
    return parts.joinToString(DESCRIPTION_SEPARATOR)
}
