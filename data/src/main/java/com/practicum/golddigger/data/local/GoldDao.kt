package com.practicum.golddigger.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GoldDao {
    @Query("SELECT * FROM gold_purchases ORDER BY date DESC")
    fun getAllPurchases(): Flow<List<GoldPurchaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: GoldPurchaseEntity)

    @Update
    suspend fun updatePurchase(purchase: GoldPurchaseEntity)

    @Delete
    suspend fun deletePurchase(purchase: GoldPurchaseEntity)
}