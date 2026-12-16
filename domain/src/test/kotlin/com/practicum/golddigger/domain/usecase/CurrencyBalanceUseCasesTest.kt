package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakeCurrencyBalanceRepository
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class CurrencyBalanceUseCasesTest {

    private val repository = FakeCurrencyBalanceRepository(initial = mapOf(CurrencyCode.USD to BigDecimal("500")))
    private val observe = ObserveCurrencyBalanceUseCaseImpl(repository)
    private val save = SaveCurrencyBalanceUseCaseImpl(repository)

    @Test
    fun `observing gives the stored balance of that currency`() = runTest {
        assertEquals(BigDecimal("500"), observe(CurrencyCode.USD).first())
        assertNull(observe(CurrencyCode.EUR).first())
    }

    @Test
    fun `a positive amount is saved as is`() = runTest {
        assertEquals(Outcome.Success(Unit), save(CurrencyCode.EUR, BigDecimal("120.55")))

        assertEquals(listOf(CurrencyCode.EUR to BigDecimal("120.55")), repository.saved)
    }

    @Test
    fun `null clears the balance`() = runTest {
        save(CurrencyCode.USD, null)

        assertEquals(listOf(CurrencyCode.USD to null), repository.saved)
    }

    @Test
    fun `zero clears the balance`() = runTest {
        assertEquals(Outcome.Success(Unit), save(CurrencyCode.USD, BigDecimal("0.00")))

        assertEquals(listOf<Pair<CurrencyCode, BigDecimal?>>(CurrencyCode.USD to null), repository.saved)
    }

    @Test
    fun `a negative amount is rejected and nothing is saved`() = runTest {
        assertEquals(Outcome.Failure(DomainError.InvalidInput), save(CurrencyCode.USD, BigDecimal("-1")))

        assertEquals(emptyList<Pair<CurrencyCode, BigDecimal?>>(), repository.saved)
    }

    @Test
    fun `a storage failure is returned`() = runTest {
        repository.result = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), save(CurrencyCode.USD, BigDecimal("1")))
    }
}
