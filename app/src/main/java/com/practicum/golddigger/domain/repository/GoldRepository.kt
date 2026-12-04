package com.practicum.golddigger.domain.repository

import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.domain.model.MetalType
import kotlinx.coroutines.flow.Flow

interface GoldRepository {

    fun getAllPurchases(): Flow<List<GoldPurchaseEntity>>
    suspend fun insertPurchase(purchase: GoldPurchaseEntity)
    suspend fun deletePurchase(purchase: GoldPurchaseEntity)


    fun getBankPrice(metalType: MetalType): Flow<Double>
    suspend fun saveBankPrice(metalType: MetalType, price: Double)

    suspend fun getMarketPrices(metalId: Int, startDate: String, endDate: String): List<MarketPrice>
}

data class MarketPrice(val date: String, val metalId: Int, val value: Double)
