package com.practicum.golddigger.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface NbRbApi {
    @GET("bankingots/prices/{metalId}")
    suspend fun getPrices(
        @Path("metalId") metalId: Int,
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String
    ): List<NbRbPriceResponse>

    companion object {
        const val BASE_URL = "https://api.nbrb.by/"
    }
}

@Serializable
data class NbRbPriceResponse(
    @SerialName("Date") val date: String? = null,
    @SerialName("MetalId") val metalId: Int? = null,
    @SerialName("Value") val value: Double? = null
)
