package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakePurchaseRepository
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class RestorePurchaseUseCaseTest {

    private val repository = FakePurchaseRepository()
    private val useCase = RestorePurchaseUseCaseImpl(repository)

    private val purchase = Purchase(
        id = 7,
        metal = MetalType.GOLD,
        weightGrams = BigDecimal("1.5"),
        pricePerGram = BigDecimal("200.5"),
        date = LocalDate.parse("2026-06-10"),
        note = "bar",
    )

    @Test
    fun `restored purchase keeps its id and data`() = runTest {
        val outcome = useCase(purchase)

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(listOf(purchase), repository.added)
    }

    @Test
    fun `storage failure is returned`() = runTest {
        repository.result = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), useCase(purchase))
    }
}
