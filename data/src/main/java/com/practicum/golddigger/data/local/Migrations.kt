package com.practicum.golddigger.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE gold_purchases ADD COLUMN metalType TEXT NOT NULL DEFAULT 'GOLD'")
    }
}
