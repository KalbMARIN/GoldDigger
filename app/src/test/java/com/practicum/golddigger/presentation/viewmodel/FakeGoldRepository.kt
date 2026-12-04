package com.practicum.golddigger.presentation.viewmodel

import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbPriceResponse
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.GoldRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeGoldRepository(
    private val marketPricesError: Exception? = null,
    private val holdMarketPrices: Boolean = false,
) : GoldRepository {

    val marketPriceCalls = mutableListOf<MarketPriceCall>()

    val bankPrices: Map<MetalType, MutableStateFlow<Double>> =
        MetalType.entries.associateWith { MutableStateFlow(0.0) }

    val savedBankPrices = mutableListOf<Pair<MetalType, Double>>()

    val insertedPurchases = mutableListOf<GoldPurchaseEntity>()
    var insertGate: CompletableDeferred<Unit>? = null
    var insertError: Exception? = null

    val purchases = MutableStateFlow<List<GoldPurchaseEntity>>(emptyList())

    override fun getAllPurchases(): Flow<List<GoldPurchaseEntity>> = purchases

    override suspend fun insertPurchase(purchase: GoldPurchaseEntity) {
        insertGate?.await()
        insertError?.let { throw it }
        insertedPurchases += purchase
    }

    override suspend fun deletePurchase(purchase: GoldPurchaseEntity) = Unit

    override fun getBankPrice(metalType: MetalType): Flow<Double> = bankPrices.getValue(metalType)

    override suspend fun saveBankPrice(metalType: MetalType, price: Double) {
        savedBankPrices += metalType to price
        bankPrices.getValue(metalType).value = price
    }

    override suspend fun getMarketPrices(
        metalId: Int,
        startDate: String,
        endDate: String,
    ): List<NbRbPriceResponse> {
        marketPricesError?.let { throw it }
        if (!holdMarketPrices) return emptyList()

        val call = MarketPriceCall(metalId, startDate, endDate)
        marketPriceCalls += call
        try {
            return call.response.await()
        } catch (e: CancellationException) {
            call.cancelled = true
            throw e
        }
    }
}

class MarketPriceCall(
    val metalId: Int,
    val startDate: String,
    val endDate: String,
) {
    val response = CompletableDeferred<List<NbRbPriceResponse>>()
    var cancelled = false

    fun respond(vararg values: Double) {
        response.complete(values.map { NbRbPriceResponse(date = "2026-12-01T00:00:00", metalId = metalId, value = it) })
    }
}
