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

    @GET("exrates/rates/{code}")
    suspend fun getCurrencyRate(
        @Path("code") code: String,
        @Query("parammode") paramMode: Int = PARAM_MODE_CODE,
    ): NbRbCurrencyRateResponse

    @GET("exrates/rates/dynamics/{curId}")
    suspend fun getCurrencyDynamics(
        @Path("curId") curId: Int,
        @Query("startdate") startDate: String,
        @Query("enddate") endDate: String,
    ): List<NbRbRateDynamicsResponse>

    companion object {
        const val BASE_URL = "https://api.nbrb.by/"

        /** Look the currency up by its three-letter code. */
        const val PARAM_MODE_CODE = 2
    }
}

@Serializable
data class NbRbPriceResponse(
    @SerialName("Date") val date: String? = null,
    @SerialName("MetalId") val metalId: Int? = null,
    @SerialName("Value") val value: Double? = null
)

/** Official rate: [officialRate] BYN for [scale] units of the currency. */
@Serializable
data class NbRbCurrencyRateResponse(
    @SerialName("Cur_ID") val id: Int? = null,
    @SerialName("Date") val date: String? = null,
    @SerialName("Cur_Abbreviation") val abbreviation: String? = null,
    @SerialName("Cur_Scale") val scale: Int? = null,
    @SerialName("Cur_OfficialRate") val officialRate: Double? = null,
)

@Serializable
data class NbRbRateDynamicsResponse(
    @SerialName("Cur_ID") val id: Int? = null,
    @SerialName("Date") val date: String? = null,
    @SerialName("Cur_OfficialRate") val officialRate: Double? = null,
)
