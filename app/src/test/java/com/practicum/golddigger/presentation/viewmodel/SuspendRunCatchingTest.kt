package com.practicum.golddigger.presentation.viewmodel

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class SuspendRunCatchingTest {

    @Test
    fun `returns success value`() {
        val result = suspendRunCatching { 42 }

        assertEquals(42, result.getOrNull())
    }

    @Test
    fun `wraps ordinary exception into failure`() {
        val error = IOException("No network")

        val result = suspendRunCatching { throw error }

        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun `rethrows cancellation exception`() {
        assertThrows(CancellationException::class.java) {
            suspendRunCatching { throw CancellationException("Cancelled") }
        }
    }
}
