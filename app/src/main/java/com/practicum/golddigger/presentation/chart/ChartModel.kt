package com.practicum.golddigger.presentation.chart

import java.math.BigDecimal
import java.time.LocalDate

class ChartModel(
    val xs: FloatArray,
    val ys: FloatArray,
    val yTicks: List<YTick>,
    val yFractionDigits: Int,
    val xTicks: List<XTick>,
    val markers: List<ChartMarker>,
    val hiddenPurchaseCount: Int,
    val averageY: Float?,
    val averageValue: Double?,
    val lowPrice: BigDecimal?,
    val highPrice: BigDecimal?,
    val lastPrice: BigDecimal?,
)

data class YTick(val value: Double, val y: Float)

data class XTick(val date: LocalDate, val x: Float, val unit: XTickUnit)

enum class XTickUnit { DAY, MONTH, YEAR }

data class ChartMarker(val x: Float, val y: Float)
