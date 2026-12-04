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

class DeletePurchaseUseCaseTest {

    private val repository = FakePurchaseRepository()
    private val useCase = DeletePurchaseUseCaseImpl(repository)

    @Test
    fun `delete passes purchase to repository and returns its outcome`() = runTest {
        val purchase = Purchase(
            id = 7,
            metal = MetalType.GOLD,
            weightGrams = BigDecimal.ONE,
            pricePerGram = BigDecimal.TEN,
            date = LocalDate.parse("2026-06-10"),
        )
        repository.result = Outcome.Failure(DomainError.Storage)

        val outcome = useCase(purchase)

        assertEquals(listOf(purchase), repository.deleted)
        assertEquals(Outcome.Failure(DomainError.Storage), outcome)
    }
}
