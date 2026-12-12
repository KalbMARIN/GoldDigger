package com.practicum.golddigger.data.remote

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Converter
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object NbRbJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun converterFactory(): Converter.Factory = json.asConverterFactory("application/json".toMediaType())
}
