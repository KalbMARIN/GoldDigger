package com.practicum.golddigger.data.error

import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.CancellationException

internal suspend inline fun <T> outcomeOf(
    errorOf: (Exception) -> DomainError,
    block: () -> T,
): Outcome<T> =
    try {
        Outcome.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failure(errorOf(e))
    }
