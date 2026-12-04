package com.practicum.golddigger.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [GoldPurchaseEntity::class],
    version = 2,
    exportSchema = true
)
@TypeConverters(MetalTypeConverter::class)
abstract class GoldDatabase : RoomDatabase() {
    abstract fun dao(): GoldDao
}
