package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakeMarketRateRepository
import com.practicum.golddigger.domain.fake.FakeMarketRateRepository.Request
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class GetPriceHistoryUseCaseTest {

    private val repository = FakeMarketRateRepository()
    private val useCase = GetPriceHistoryUseCaseImpl(repository, testClock)
    private val today = LocalDate.parse("2026-12-04")

    @Test
    fun `returns points with the requested range`() = runTest {
        val points = listOf(PricePoint(LocalDate.parse("2026-12-01"), BigDecimal(200)))
        repository.historyResult = Outcome.Success(points)

        val outcome = useCase(MetalType.GOLD, HistoryPeriod.MONTH, firstPurchaseDate = null)

        assertEquals(Outcome.Success(PriceHistory(LocalDate.parse("2026-11-04"), today, points)), outcome)
        assertEquals(
            listOf(Request(MetalType.GOLD, LocalDate.parse("2026-11-04"), today)),
            repository.historyRequests,
        )
    }

    @Test
    fun `fixed periods ignore first purchase date`() = runTest {
        val firstPurchase = LocalDate.parse("2020-01-01")

        useCase(MetalType.GOLD, HistoryPeriod.HALF_YEAR, firstPurchase)
        useCase(MetalType.GOLD, HistoryPeriod.YEAR, firstPurchase)

        assertEquals(
            listOf(LocalDate.parse("2026-06-04"), LocalDate.parse("2025-12-04")),
            repository.historyRequests.map { it.from },
        )
    }

    @Test
    fun `all starts a week before first purchase`() = runTest {
        useCase(MetalType.SILVER, HistoryPeriod.ALL, LocalDate.parse("2024-03-01"))

        assertEquals(
            listOf(Request(MetalType.SILVER, LocalDate.parse("2024-02-23"), today)),
            repository.historyRequests,
        )
    }

    @Test
    fun `all is never shorter than a month`() = runTest {
        useCase(MetalType.GOLD, HistoryPeriod.ALL, LocalDate.parse("2026-11-25"))

        assertEquals(LocalDate.parse("2026-11-04"), repository.historyRequests.single().from)
    }

    @Test
    fun `all without purchases covers five years`() = runTest {
        useCase(MetalType.GOLD, HistoryPeriod.ALL, firstPurchaseDate = null)

        assertEquals(LocalDate.parse("2021-12-04"), repository.historyRequests.single().from)
    }

    @Test
    fun `failure passes through`() = runTest {
        repository.historyResult = Outcome.Failure(DomainError.Network)

        val outcome = useCase(MetalType.GOLD, HistoryPeriod.YEAR, firstPurchaseDate = null)

        assertEquals(Outcome.Failure(DomainError.Network), outcome)
    }
}
