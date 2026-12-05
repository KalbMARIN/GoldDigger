package com.practicum.golddigger.presentation.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

const val CURRENCY_BYN = "BYN"
const val NO_VALUE = "—"

@Composable
fun rememberNumberFormats(): NumberFormats {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormats(locale) }
}

@Composable
fun rememberDateFormats(): DateFormats {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateFormats(locale) }
}
