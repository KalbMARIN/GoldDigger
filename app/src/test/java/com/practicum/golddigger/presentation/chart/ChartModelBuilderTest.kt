package com.practicum.golddigger.presentation.chart

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.model.Purchase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.sin

class ChartModelBuilderTest {

    private val builder = ChartModelBuilder()

    @Test
    fun `single point sits in the middle`() {
        val model = builder.build(history("2026-12-04" to "250.0"), emptyList())

        assertEquals(0.5f, model.xs.single(), 0f)
        assertEquals(0.5f, model.ys.single(), 0f)
        assertTrue(model.yTicks.isNotEmpty())
    }

    @Test
    fun `flat line sits in the middle with finite ticks`() {
        val model = builder.build(
            history("2026-12-01" to "200.0", "2026-12-02" to "200.0", "2026-12-03" to "200.0"),
            emptyList(),
        )

        model.ys.forEach { assertEquals(0.5f, it, 0f) }
        assertTrue(model.yTicks.size >= 2)
    }

    @Test
    fun `zero flat line still gets a range`() {
        val model = builder.build(history("2026-12-01" to "0", "2026-12-02" to "0"), emptyList())

        assertEquals(0.5f, model.ys.first(), 0f)
        assertTrue(model.yTicks.size >= 2)
    }

    @Test
    fun `x follows time so weekends are gaps`() {
        val model = builder.build(
            history("2026-12-02" to "200", "2026-12-03" to "201", "2026-12-04" to "202", "2026-12-07" to "203"),
            emptyList(),
        )

        val weekday = model.xs[1] - model.xs[0]
        val overWeekend = model.xs[3] - model.xs[2]
        assertEquals(3 * weekday, overWeekend, 1e-6f)
        assertEquals(0f, model.xs.first(), 0f)
        assertEquals(1f, model.xs.last(), 0f)
    }

    @Test
    fun `price summary comes from market points only`() {
        val purchase = Purchase(
            metal = MetalType.GOLD,
            weightGrams = BigDecimal.ONE,
            pricePerGram = BigDecimal("500"),
            date = LocalDate.parse("2026-12-02"),
        )
        val model = builder.build(
            history("2026-12-03" to "350.5", "2026-12-01" to "340", "2026-12-02" to "367"),
            listOf(purchase),
        )

        assertEquals(BigDecimal("340"), model.lowPrice)
        assertEquals(BigDecimal("367"), model.highPrice)
        assertEquals(BigDecimal("350.5"), model.lastPrice)
    }

    @Test
    fun `y range is padded by a tenth of the spread`() {
        val model = builder.build(history("2026-12-01" to "340", "2026-12-02" to "367"), emptyList())

        assertEquals(0.1f / 1.2f, model.ys[0], 1e-6f)
        assertEquals(1.1f / 1.2f, model.ys[1], 1e-6f)
    }

    @Test
    fun `gold ticks are whole numbers`() {
        val model = builder.build(history("2026-12-01" to "340", "2026-12-02" to "367"), emptyList())

        assertEquals(listOf(340.0, 345.0, 350.0, 355.0, 360.0, 365.0), model.yTicks.map { it.value })
        assertEquals(0, model.yFractionDigits)
    }

    @Test
    fun `silver ticks get distinct labels`() {
        val model = builder.build(
            history("2026-12-01" to "1.21", "2026-12-02" to "1.35", "2026-12-03" to "1.58"),
            emptyList(),
        )

        val labels = model.yTicks.map { String.format(Locale.US, "%.${model.yFractionDigits}f", it.value) }
        assertTrue(labels.size >= 3)
        assertEquals(labels.size, labels.toSet().size)
        assertTrue(model.yFractionDigits >= 1)
    }

    @Test
    fun `tick positions match their values`() {
        val model = builder.build(history("2026-12-01" to "340", "2026-12-02" to "367"), emptyList())

        val tick = model.yTicks.first { it.value == 340.0 }
        assertEquals(model.ys[0], tick.y, 1e-6f)
    }

    @Test
    fun `purchase on a holiday is marked on its own date`() {
        val model = builder.build(
            history("2025-12-31" to "300", "2026-01-02" to "310", from = "2025-12-01", to = "2026-01-02"),
            listOf(purchase("2026-01-01", "305")),
        )

        val marker = model.markers.single()
        assertEquals(0.5f, marker.x, 1e-6f)
        assertEquals(0.5f, marker.y, 1e-6f)
        assertEquals(0, model.hiddenPurchaseCount)
    }

    @Test
    fun `purchase outside the period is counted not drawn`() {
        val model = builder.build(
            history("2026-11-30" to "300", "2026-12-04" to "310", from = "2026-11-04"),
            listOf(purchase("2025-01-01", "200"), purchase("2026-12-01", "305")),
        )

        assertEquals(1, model.markers.size)
        assertEquals(1, model.hiddenPurchaseCount)
        assertEquals(0.1f / 1.2f, model.ys[0], 1e-6f)
    }

    @Test
    fun `purchase price outside market range stays on the chart`() {
        val model = builder.build(
            history("2026-12-01" to "300", "2026-12-03" to "310"),
            listOf(purchase("2026-12-02", "330")),
        )

        val marker = model.markers.single()
        assertTrue(marker.y in 0f..1f)
        assertTrue(model.ys.all { it < marker.y })
    }

    @Test
    fun `purchase after last price extends the axis`() {
        val model = builder.build(
            history("2026-12-01" to "300", "2026-12-03" to "310"),
            listOf(purchase("2026-12-04", "305")),
        )

        assertEquals(1f, model.markers.single().x, 0f)
        assertEquals(2f / 3f, model.xs.last(), 1e-6f)
    }

    @Test
    fun `average price line sits at its value`() {
        val model = builder.build(
            history("2026-12-01" to "340", "2026-12-02" to "367"),
            emptyList(),
            averagePrice = BigDecimal("350"),
        )

        assertEquals((350f - 337.3f) / 32.4f, model.averageY!!, 1e-5f)
        assertEquals(350.0, model.averageValue!!, 0.0)
    }

    @Test
    fun `average above market prices widens the axis`() {
        val model = builder.build(
            history("2026-12-01" to "300", "2026-12-02" to "310"),
            emptyList(),
            averagePrice = BigDecimal("330"),
        )

        assertEquals(33f / 36f, model.averageY!!, 1e-5f)
        assertTrue(model.ys.all { it < model.averageY!! })
    }

    @Test
    fun `no average means no line`() {
        val model = builder.build(history("2026-12-01" to "300", "2026-12-02" to "310"), emptyList())

        assertEquals(null, model.averageY)
    }

    @Test
    fun `unsorted input is drawn in date order`() {
        val model = builder.build(
            history("2026-12-03" to "302", "2026-12-01" to "300", "2026-12-02" to "301"),
            emptyList(),
        )

        assertEquals(listOf(0f, 0.5f, 1f), model.xs.toList())
        assertTrue(model.ys.toList().zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun `same day points do not divide by zero`() {
        val model = builder.build(history("2026-12-04" to "300", "2026-12-04" to "310"), emptyList())

        assertTrue(model.xs.all { it == 0.5f })
        assertAllFinite(model)
    }

    @Test
    fun `long series is decimated and keeps extremes`() {
        val start = LocalDate.parse("2021-01-01")
        val values = DoubleArray(2000) { 300 + 20 * sin(it / 40.0) }
        values[700] = 200.0
        values[1500] = 400.0
        val points = values.mapIndexed { i, v -> PricePoint(start.plusDays(i.toLong()), BigDecimal(v)) }
        val model = builder.build(PriceHistory(start, start.plusDays(1999), points), emptyList())

        assertTrue(model.xs.size <= 302)
        assertEquals(model.xs.size, model.ys.size)
        assertEquals(0.1f / 1.2f, model.ys.min(), 1e-6f)
        assertEquals(1.1f / 1.2f, model.ys.max(), 1e-6f)
        assertEquals(0f, model.xs.first(), 0f)
        assertEquals(1f, model.xs.last(), 0f)
    }

    @Test
    fun `month period has day ticks`() {
        val model = builder.build(dailyHistory("2026-11-04", "2026-12-04"), emptyList())

        assertEquals(XTickUnit.DAY, model.xTicks.first().unit)
        assertTrue(model.xTicks.size in 2..6)
        assertTicksMatchDates(model, LocalDate.parse("2026-11-04"), LocalDate.parse("2026-12-04"))
        assertTrue(model.xTicks.all { it.date.dayOfWeek == DayOfWeek.MONDAY })
    }

    @Test
    fun `week has a tick per day or two`() {
        val model = builder.build(dailyHistory("2026-11-30", "2026-12-04"), emptyList())

        assertEquals(XTickUnit.DAY, model.xTicks.first().unit)
        assertTrue(model.xTicks.size in 3..6)
    }

    @Test
    fun `year period has month ticks`() {
        val model = builder.build(dailyHistory("2025-12-04", "2026-12-04"), emptyList())

        assertEquals(XTickUnit.MONTH, model.xTicks.first().unit)
        assertTrue(model.xTicks.size in 2..6)
        assertTrue(model.xTicks.all { it.date.dayOfMonth == 1 })
        assertTicksMatchDates(model, LocalDate.parse("2025-12-04"), LocalDate.parse("2026-12-04"))
    }

    @Test
    fun `half year has monthly ticks`() {
        val model = builder.build(dailyHistory("2026-06-04", "2026-12-04"), emptyList())

        assertEquals(XTickUnit.MONTH, model.xTicks.first().unit)
        assertEquals(6, model.xTicks.size)
    }

    @Test
    fun `a bit over two years still gets several ticks`() {
        val model = builder.build(dailyHistory("2024-11-05", "2026-12-04"), emptyList())

        assertTrue(model.xTicks.size >= 4)
        assertTrue(model.xTicks.size <= 6)
        assertTicksMatchDates(model, LocalDate.parse("2024-11-05"), LocalDate.parse("2026-12-04"))
    }

    @Test
    fun `several years have year ticks`() {
        val model = builder.build(dailyHistory("2020-12-04", "2026-12-04"), emptyList())

        assertEquals(XTickUnit.YEAR, model.xTicks.first().unit)
        assertTrue(model.xTicks.size in 2..6)
        assertTrue(model.xTicks.all { it.date.dayOfYear == 1 })
        assertTicksMatchDates(model, LocalDate.parse("2020-12-04"), LocalDate.parse("2026-12-04"))
    }

    @Test
    fun `output is always finite`() {
        val cases = listOf(
            history("2026-12-04" to "250.0") to emptyList(),
            history("2026-12-01" to "0", "2026-12-02" to "0") to listOf(purchase("2026-12-01", "0")),
            history("2026-12-04" to "1.5") to listOf(purchase("2026-12-04", "1.5")),
            history("2026-12-01" to "0.0001", "2026-12-02" to "0.0002") to emptyList(),
            history("2026-12-01" to "1000000", "2026-12-02" to "1000001") to emptyList(),
            dailyHistory("2016-01-01", "2026-12-04") to listOf(purchase("2020-02-29", "100")),
        )

        cases.forEach { (history, purchases) -> assertAllFinite(builder.build(history, purchases)) }
    }

    private fun assertAllFinite(model: ChartModel) {
        val floats = model.xs.toList() + model.ys.toList() +
            model.yTicks.map { it.y } + model.xTicks.map { it.x } +
            model.markers.flatMap { listOf(it.x, it.y) }
        assertTrue(floats.all { it.isFinite() && it in 0f..1f })
        assertTrue(model.yTicks.all { it.value.isFinite() })
    }

    private fun assertTicksMatchDates(model: ChartModel, first: LocalDate, last: LocalDate) {
        val span = ChronoUnit.DAYS.between(first, last).toFloat()
        model.xTicks.forEach { tick ->
            assertEquals(ChronoUnit.DAYS.between(first, tick.date) / span, tick.x, 1e-6f)
        }
        assertTrue(model.xTicks.map { it.date }.zipWithNext().all { (a, b) -> a < b })
    }

    private fun history(
        vararg points: Pair<String, String>,
        from: String? = null,
        to: String? = null,
    ): PriceHistory {
        val parsed = points.map { (date, price) -> PricePoint(LocalDate.parse(date), BigDecimal(price)) }
        val dates = parsed.map { it.date }
        return PriceHistory(
            from = from?.let(LocalDate::parse) ?: dates.min(),
            to = to?.let(LocalDate::parse) ?: maxOf(dates.max(), LocalDate.parse("2026-12-04")),
            points = parsed,
        )
    }

    private fun dailyHistory(from: String, to: String): PriceHistory {
        val start = LocalDate.parse(from)
        val end = LocalDate.parse(to)
        val days = ChronoUnit.DAYS.between(start, end).toInt()
        val points = (0..days).map { PricePoint(start.plusDays(it.toLong()), BigDecimal(300 + it % 17)) }
        return PriceHistory(start, end, points)
    }

    private fun purchase(date: String, price: String) = Purchase(
        metal = MetalType.GOLD,
        weightGrams = BigDecimal.ONE,
        pricePerGram = BigDecimal(price),
        date = LocalDate.parse(date),
    )
}
