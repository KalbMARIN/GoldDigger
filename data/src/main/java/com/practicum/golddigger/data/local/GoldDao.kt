package com.practicum.golddigger.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GoldDao {
    @Query("SELECT * FROM gold_purchases ORDER BY date DESC")
    fun getAllPurchases(): Flow<List<GoldPurchaseEntity>>

    @Query("SELECT * FROM gold_purchases ORDER BY date DESC")
    suspend fun getPurchasesOnce(): List<GoldPurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: GoldPurchaseEntity)

    /** Inserts all purchases in one transaction: a conflict on any row stores none of them. */
    @Insert
    suspend fun insertPurchases(purchases: List<GoldPurchaseEntity>)

    @Update
    suspend fun updatePurchase(purchase: GoldPurchaseEntity)

    @Delete
    suspend fun deletePurchase(purchase: GoldPurchaseEntity)
}
