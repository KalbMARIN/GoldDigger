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

class UpdatePurchaseUseCaseTest {

    private val repository = FakePurchaseRepository()
    private val useCase = UpdatePurchaseUseCaseImpl(repository, testClock)

    private val purchase = Purchase(
        id = 7,
        metal = MetalType.SILVER,
        weightGrams = BigDecimal("12.5"),
        pricePerGram = BigDecimal("3.2"),
        date = LocalDate.parse("2026-06-10"),
    )

    @Test
    fun `valid purchase is updated with the same id`() = runTest {
        val outcome = useCase(purchase)

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(listOf(purchase), repository.updated)
    }

    @Test
    fun `non-positive weight or price is rejected`() = runTest {
        val invalid = Outcome.Failure(DomainError.InvalidInput)

        assertEquals(invalid, useCase(purchase.copy(weightGrams = BigDecimal.ZERO)))
        assertEquals(invalid, useCase(purchase.copy(pricePerGram = BigDecimal(-1))))
        assertTrue(repository.updated.isEmpty())
    }

    @Test
    fun `future date is rejected`() = runTest {
        val outcome = useCase(purchase.copy(date = LocalDate.parse("2026-12-05")))

        assertEquals(Outcome.Failure(DomainError.InvalidInput), outcome)
        assertTrue(repository.updated.isEmpty())
    }

    @Test
    fun `purchase that was never stored is rejected`() = runTest {
        val outcome = useCase(purchase.copy(id = 0))

        assertEquals(Outcome.Failure(DomainError.InvalidInput), outcome)
        assertTrue(repository.updated.isEmpty())
    }

    @Test
    fun `storage failure is returned`() = runTest {
        repository.result = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), useCase(purchase))
    }
}
