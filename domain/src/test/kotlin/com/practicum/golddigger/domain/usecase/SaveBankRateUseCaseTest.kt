package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakeBankRateRepository
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class SaveBankRateUseCaseTest {

    private val repository = FakeBankRateRepository()
    private val useCase = SaveBankRateUseCaseImpl(repository)

    @Test
    fun `positive rate saved for metal`() = runTest {
        val outcome = useCase(MetalType.PLATINUM, BigDecimal("12.5"))

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(listOf(MetalType.PLATINUM to BigDecimal("12.5")), repository.saved)
    }

    @Test
    fun `null clears rate`() = runTest {
        val outcome = useCase(MetalType.GOLD, null)

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(listOf<Pair<MetalType, BigDecimal?>>(MetalType.GOLD to null), repository.saved)
    }

    @Test
    fun `zero or negative rate rejected`() = runTest {
        val invalid = Outcome.Failure(DomainError.InvalidInput)

        assertEquals(invalid, useCase(MetalType.GOLD, BigDecimal.ZERO))
        assertEquals(invalid, useCase(MetalType.GOLD, BigDecimal(-5)))
        assertTrue(repository.saved.isEmpty())
    }
}
