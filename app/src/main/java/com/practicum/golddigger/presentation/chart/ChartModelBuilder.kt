package com.practicum.golddigger.presentation.chart

import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.Purchase
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.abs

class ChartModelBuilder @Inject constructor() {

    fun build(history: PriceHistory, purchases: List<Purchase>, averagePrice: BigDecimal? = null): ChartModel {
        val points = history.points.sortedBy { it.date }
        val (visible, hidden) = purchases.partition { it.date in history.from..history.to }

        val pointDays = LongArray(points.size) { points[it].date.toEpochDay() }
        val pointValues = DoubleArray(points.size) { points[it].pricePerGram.toDouble() }
        val markerDays = visible.map { it.date.toEpochDay() }
        val markerValues = visible.map { it.pricePerGram.toDouble() }

        val xAxis = TimeAxis(
            first = minOf(pointDays.minOrNull() ?: Long.MAX_VALUE, markerDays.minOrNull() ?: Long.MAX_VALUE),
            last = maxOf(pointDays.maxOrNull() ?: Long.MIN_VALUE, markerDays.maxOrNull() ?: Long.MIN_VALUE),
        )
        val average = averagePrice?.toDouble()
        val yAxis = ValueAxis.covering(pointValues.toList() + markerValues + listOfNotNull(average))

        val kept = minMaxIndices(pointValues, BUCKET_COUNT)
        return ChartModel(
            xs = FloatArray(kept.size) { xAxis.position(pointDays[kept[it]]) },
            ys = FloatArray(kept.size) { yAxis.position(pointValues[kept[it]]) },
            yTicks = yAxis.ticks.map { YTick(it, yAxis.position(it)) },
            yFractionDigits = yAxis.fractionDigits,
            xTicks = xAxis.ticks(),
            markers = markerDays.indices.map { ChartMarker(xAxis.position(markerDays[it]), yAxis.position(markerValues[it])) },
            hiddenPurchaseCount = hidden.size,
            averageY = average?.let(yAxis::position),
            averageValue = average,
            lowPrice = points.minOfOrNull { it.pricePerGram },
            highPrice = points.maxOfOrNull { it.pricePerGram },
            lastPrice = points.lastOrNull()?.pricePerGram,
        )
    }

    private class TimeAxis(private val first: Long, private val last: Long) {

        private val span = last - first

        fun position(epochDay: Long): Float =
            if (span <= 0) 0.5f else ((epochDay - first).toDouble() / span).toFloat()

        fun ticks(): List<XTick> {
            if (span <= 0) return emptyList()
            val start = LocalDate.ofEpochDay(first)
            val end = LocalDate.ofEpochDay(last)
            return when {
                span <= DAY_TICKS_MAX_SPAN -> dayTicks(start, end)
                span <= MONTH_TICKS_MAX_SPAN -> monthTicks(start, end)
                else -> yearTicks(start, end)
            }
        }

        private fun dayTicks(start: LocalDate, end: LocalDate): List<XTick> {
            val daily = sequence(start, end) { it.plusDays(1) }
            for (step in listOf(1, 2)) {
                val ticks = daily.filterIndexed { index, _ -> index % step == 0 }
                if (ticks.size <= MAX_X_TICKS) return ticks.toTicks(XTickUnit.DAY)
            }
            val firstMonday = start.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
            return chooseStep(listOf(7L, 14L), XTickUnit.DAY) { step ->
                sequence(firstMonday, end) { it.plusDays(step) }
            }
        }

        private fun monthTicks(start: LocalDate, end: LocalDate): List<XTick> {
            val firstMonth = start.plusMonths(if (start.dayOfMonth == 1) 0 else 1).withDayOfMonth(1)
            return chooseStep(listOf(1L, 2L, 3L, 6L, 12L), XTickUnit.MONTH) { step ->
                sequence(firstMonth, end) { it.plusMonths(1) }
                    .filter { (it.monthValue - 1) % step == 0L }
            }
        }

        private fun yearTicks(start: LocalDate, end: LocalDate): List<XTick> {
            val firstYear = start.plusYears(if (start.dayOfYear == 1) 0 else 1).withDayOfYear(1)
            return chooseStep(listOf(1L, 2L, 5L, 10L, 20L, 50L), XTickUnit.YEAR) { step ->
                sequence(firstYear, end) { it.plusYears(1) }
                    .filter { it.year % step == 0L }
            }
        }

        private fun chooseStep(
            steps: List<Long>,
            unit: XTickUnit,
            datesFor: (Long) -> List<LocalDate>,
        ): List<XTick> {
            val dates = steps.asSequence().map(datesFor).firstOrNull { it.size <= MAX_X_TICKS }
                ?: datesFor(steps.last()).take(MAX_X_TICKS)
            return dates.toTicks(unit)
        }

        private fun List<LocalDate>.toTicks(unit: XTickUnit) =
            map { XTick(it, position(it.toEpochDay()), unit) }

        private fun sequence(start: LocalDate, end: LocalDate, next: (LocalDate) -> LocalDate): List<LocalDate> =
            generateSequence(start, next).takeWhile { !it.isAfter(end) }.toList()
    }

    private class ValueAxis(
        private val min: Double,
        private val max: Double,
        val ticks: List<Double>,
        val fractionDigits: Int,
    ) {
        fun position(value: Double): Float =
            ((value - min) / (max - min)).toFloat().coerceIn(0f, 1f)

        companion object {
            fun covering(values: List<Double>): ValueAxis {
                val low = values.minOrNull() ?: 0.0
                val high = values.maxOrNull() ?: 0.0
                val pad = when {
                    high > low -> (high - low) * RANGE_PADDING
                    low != 0.0 -> abs(low) * FLAT_PADDING
                    else -> 1.0
                }
                val min = low - pad
                val max = high + pad
                val step = niceStep((max - min) / TARGET_Y_TICKS)
                return ValueAxis(min, max, tickValues(min, max, step), fractionDigitsFor(step))
            }
        }
    }

    private companion object {
        const val BUCKET_COUNT = 150
        const val RANGE_PADDING = 0.1
        const val FLAT_PADDING = 0.02
        const val TARGET_Y_TICKS = 5
        const val MAX_X_TICKS = 6
        const val DAY_TICKS_MAX_SPAN = 45L
        const val MONTH_TICKS_MAX_SPAN = 1100L
    }
}
