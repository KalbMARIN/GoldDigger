package com.practicum.golddigger.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface NbRbApi {
    @GET("bankingots/prices/{metalId}")
    suspend fun getPrices(
        @Path("metalId") metalId: Int = 0,
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String
    ): List<NbRbPriceResponse>

    companion object {
        const val BASE_URL = "https://api.nbrb.by/"
    }
}

data class NbRbPriceResponse(
    @SerializedName("Date") val date: String?,
    @SerializedName("MetalId") val metalId: Int?,
    @SerializedName("Value") val value: Double?
)
