package com.practicum.golddigger.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [GoldPurchaseEntity::class],
    version = 2,
    exportSchema = true
)
abstract class GoldDatabase : RoomDatabase() {
    abstract fun dao(): GoldDao
}
