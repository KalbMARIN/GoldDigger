package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakeMarketRateRepository
import com.practicum.golddigger.domain.fake.FakeMarketRateRepository.Request
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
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
    fun `starts ten days before first purchase`() = runTest {
        val points = listOf(PricePoint(LocalDate.parse("2026-06-10"), BigDecimal(200)))
        repository.historyResult = Outcome.Success(points)

        val outcome = useCase(MetalType.GOLD, LocalDate.parse("2026-06-10"))

        assertEquals(Outcome.Success(points), outcome)
        assertEquals(
            listOf(Request(MetalType.GOLD, LocalDate.parse("2026-05-31"), today)),
            repository.historyRequests,
        )
    }

    @Test
    fun `defaults to last thirty days without purchases`() = runTest {
        useCase(MetalType.SILVER, null)

        assertEquals(
            listOf(Request(MetalType.SILVER, LocalDate.parse("2026-11-04"), today)),
            repository.historyRequests,
        )
    }
}
