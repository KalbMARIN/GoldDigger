package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakeMarketRateRepository
import com.practicum.golddigger.domain.fake.FakeMarketRateRepository.Request
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RefreshMarketRateUseCaseTest {

    private val repository = FakeMarketRateRepository()
    private val useCase = RefreshMarketRateUseCaseImpl(repository, testClock)

    @Test
    fun `requests last five days up to today`() = runTest {
        val outcome = useCase(MetalType.GOLD)

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(
            listOf(Request(MetalType.GOLD, LocalDate.parse("2026-11-29"), LocalDate.parse("2026-12-04"))),
            repository.refreshRequests,
        )
    }

    @Test
    fun `failure is returned`() = runTest {
        repository.refreshResult = Outcome.Failure(DomainError.Network)

        assertEquals(Outcome.Failure(DomainError.Network), useCase(MetalType.GOLD))
    }
}
