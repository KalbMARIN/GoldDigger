package com.practicum.golddigger.data.error

import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException

class OutcomeCatchingTest {

    @Test
    fun `returns success value`() = runTest {
        val result = outcomeOf({ DomainError.Unknown }) { 42 }

        assertEquals(Outcome.Success(42), result)
    }

    @Test
    fun `maps ordinary exception to domain error`() = runTest {
        val result = outcomeOf({ DomainError.Network }) { throw IOException("No network") }

        assertEquals(Outcome.Failure(DomainError.Network), result)
    }

    @Test
    fun `rethrows cancellation exception`() = runTest {
        val cancellation = CancellationException("Cancelled")

        val thrown = try {
            outcomeOf({ DomainError.Unknown }) { throw cancellation }
            null
        } catch (e: CancellationException) {
            e
        }

        assertSame(cancellation, thrown)
    }
}
