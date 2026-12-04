package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakePurchaseRepository
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class AddPurchaseUseCaseTest {

    private val repository = FakePurchaseRepository()
    private val useCase = AddPurchaseUseCaseImpl(repository, testClock)
    private val today = LocalDate.parse("2026-12-04")

    @Test
    fun `valid purchase is stored with metal and date`() = runTest {
        val date = LocalDate.parse("2026-06-10")

        val outcome = useCase(MetalType.SILVER, BigDecimal("12.5"), BigDecimal("3.2"), date)

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(
            listOf(Purchase(metal = MetalType.SILVER, weightGrams = BigDecimal("12.5"), pricePerGram = BigDecimal("3.2"), date = date)),
            repository.added,
        )
    }

    @Test
    fun `non-positive weight or price is rejected`() = runTest {
        val invalid = Outcome.Failure(DomainError.InvalidInput)

        assertEquals(invalid, useCase(MetalType.GOLD, BigDecimal.ZERO, BigDecimal.ONE, today))
        assertEquals(invalid, useCase(MetalType.GOLD, BigDecimal(-1), BigDecimal.ONE, today))
        assertEquals(invalid, useCase(MetalType.GOLD, BigDecimal.ONE, BigDecimal.ZERO, today))
        assertEquals(invalid, useCase(MetalType.GOLD, BigDecimal.ONE, BigDecimal(-1), today))
        assertTrue(repository.added.isEmpty())
    }

    @Test
    fun `future date is rejected`() = runTest {
        val outcome = useCase(MetalType.GOLD, BigDecimal.ONE, BigDecimal.ONE, LocalDate.parse("2026-12-05"))

        assertEquals(Outcome.Failure(DomainError.InvalidInput), outcome)
        assertTrue(repository.added.isEmpty())
    }

    @Test
    fun `today is accepted`() = runTest {
        val outcome = useCase(MetalType.GOLD, BigDecimal.ONE, BigDecimal.ONE, today)

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(1, repository.added.size)
    }

    @Test
    fun `storage failure is returned`() = runTest {
        repository.result = Outcome.Failure(DomainError.Storage)

        val outcome = useCase(MetalType.GOLD, BigDecimal.ONE, BigDecimal.ONE, today)

        assertEquals(Outcome.Failure(DomainError.Storage), outcome)
    }
}
