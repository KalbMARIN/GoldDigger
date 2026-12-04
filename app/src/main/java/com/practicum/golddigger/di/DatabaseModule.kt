package com.practicum.golddigger.di

import android.content.Context
import androidx.room.Room
import com.practicum.golddigger.data.local.GoldDao
import com.practicum.golddigger.data.local.GoldDatabase
import com.practicum.golddigger.data.local.MIGRATION_1_2
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): GoldDatabase {
        return Room.databaseBuilder(
            context,
            GoldDatabase::class.java,
            "gold_digger_db"
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    @Provides
    fun provideGoldDao(database: GoldDatabase): GoldDao {
        return database.dao()
    }
}
