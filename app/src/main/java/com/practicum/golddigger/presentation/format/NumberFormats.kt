package com.practicum.golddigger.presentation.format

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

class NumberFormats(locale: Locale) {

    private val symbols = DecimalFormatSymbols.getInstance(locale)

    private val moneyFormat = decimalFormat("#,##0.00")
    private val weightFormat = decimalFormat("#,##0.###")
    private val rateFormat = decimalFormat("#,##0.0000")
    private val percentFormat = decimalFormat("#,##0.0").apply { positiveSuffix = "%" }
    private val signedMoneyFormat = decimalFormat("#,##0.00").apply { positivePrefix = "+" }
    private val signedPercentFormat = decimalFormat("#,##0.0").apply {
        positivePrefix = "+"
        positiveSuffix = "%"
        negativeSuffix = "%"
    }

    fun money(value: BigDecimal): String = moneyFormat.format(value)

    fun weight(value: BigDecimal): String = weightFormat.format(value)

    /** Currency rate: BYN for one unit, four decimals like the NBRB publishes it. */
    fun rate(value: BigDecimal): String = rateFormat.format(value)

    /** Size of a percentage without its sign, for wording that says the direction itself. */
    fun percent(value: BigDecimal): String = percentFormat.format(value)

    fun signedMoney(value: BigDecimal): String = signedMoneyFormat.format(value)

    fun signedPercent(value: BigDecimal): String = signedPercentFormat.format(value)

    private fun decimalFormat(pattern: String) = DecimalFormat(pattern, symbols).apply {
        roundingMode = RoundingMode.HALF_UP
    }
}
