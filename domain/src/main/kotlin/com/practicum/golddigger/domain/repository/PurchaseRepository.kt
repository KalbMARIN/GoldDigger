package com.practicum.golddigger.domain.repository

import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow

interface PurchaseRepository {
    fun observePurchases(): Flow<List<Purchase>>
    suspend fun getPurchases(): Outcome<List<Purchase>>
    suspend fun addPurchase(purchase: Purchase): Outcome<Unit>
    suspend fun addPurchases(purchases: List<Purchase>): Outcome<Unit>
    suspend fun updatePurchase(purchase: Purchase): Outcome<Unit>
    suspend fun deletePurchase(purchase: Purchase): Outcome<Unit>
}
