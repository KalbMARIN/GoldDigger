package com.practicum.golddigger.data.error

import com.practicum.golddigger.domain.result.DomainError
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

/** Maps a failed NBRB call: a bad answer is the server's fault, a failed connection is the network's. */
internal fun remoteErrorOf(e: Exception): DomainError = when (e) {
    is SerializationException, is HttpException -> DomainError.Server
    is IOException -> DomainError.Network
    else -> DomainError.Unknown
}
