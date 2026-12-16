package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakeCurrencyRateRepository
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class CurrencyRateUseCasesTest {

    private val repository = FakeCurrencyRateRepository()
    private val getRate = GetCurrencyRateUseCaseImpl(repository)
    private val getHistory = GetCurrencyHistoryUseCaseImpl(repository, testClock)
    private val today = LocalDate.of(2026, 12, 4)

    @Test
    fun `current rate comes from the repository`() = runTest {
        val rate = CurrencyRate(today, BigDecimal("3.0385"))
        repository.currentResult = Outcome.Success(rate)

        assertEquals(Outcome.Success(rate), getRate(CurrencyCode.EUR))
        assertEquals(listOf(CurrencyCode.EUR), repository.currentRequests)
    }

    @Test
    fun `a month of history ends today`() = runTest {
        val points = listOf(PricePoint(today, BigDecimal("3.0385")))
        repository.historyResult = Outcome.Success(points)

        val outcome = getHistory(CurrencyCode.USD, HistoryPeriod.MONTH)

        assertEquals(Outcome.Success(PriceHistory(LocalDate.of(2026, 11, 4), today, points)), outcome)
        assertEquals(
            listOf(FakeCurrencyRateRepository.Request(CurrencyCode.USD, LocalDate.of(2026, 11, 4), today)),
            repository.historyRequests,
        )
    }

    @Test
    fun `all history of a currency is the last five years`() = runTest {
        getHistory(CurrencyCode.USD, HistoryPeriod.ALL)

        assertEquals(LocalDate.of(2021, 12, 4), repository.historyRequests.single().from)
    }

    @Test
    fun `half a year and a year count back from today`() = runTest {
        getHistory(CurrencyCode.EUR, HistoryPeriod.HALF_YEAR)
        getHistory(CurrencyCode.EUR, HistoryPeriod.YEAR)

        assertEquals(
            listOf(LocalDate.of(2026, 6, 4), LocalDate.of(2025, 12, 4)),
            repository.historyRequests.map { it.from },
        )
    }

    @Test
    fun `a failed history request is returned`() = runTest {
        repository.historyResult = Outcome.Failure(DomainError.Network)

        assertEquals(Outcome.Failure(DomainError.Network), getHistory(CurrencyCode.USD, HistoryPeriod.YEAR))
    }
}
