package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.HistoryPeriod
import java.time.LocalDate

private const val ALL_WITHOUT_PURCHASES_YEARS = 5L
private const val ALL_LEAD_DAYS = 7L

/**
 * First day of [period] ending [today]. "All" starts a week before [firstPurchaseDate], but covers
 * at least a month; without a first purchase it is the last five years.
 */
internal fun historyStart(period: HistoryPeriod, today: LocalDate, firstPurchaseDate: LocalDate?): LocalDate =
    when (period) {
        HistoryPeriod.MONTH -> today.minusMonths(1)
        HistoryPeriod.HALF_YEAR -> today.minusMonths(6)
        HistoryPeriod.YEAR -> today.minusYears(1)
        HistoryPeriod.ALL -> {
            val monthAgo = today.minusMonths(1)
            val start = firstPurchaseDate?.minusDays(ALL_LEAD_DAYS)
            when {
                start == null -> today.minusYears(ALL_WITHOUT_PURCHASES_YEARS)
                start.isAfter(monthAgo) -> monthAgo
                else -> start
            }
        }
    }
