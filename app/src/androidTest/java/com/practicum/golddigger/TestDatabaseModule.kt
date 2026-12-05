package com.practicum.golddigger

import android.content.Context
import androidx.room.Room
import com.practicum.golddigger.data.local.GoldDao
import com.practicum.golddigger.data.local.GoldDatabase
import com.practicum.golddigger.di.DatabaseModule
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GoldDatabase =
        Room.inMemoryDatabaseBuilder(context, GoldDatabase::class.java).build()

    @Provides
    fun provideGoldDao(database: GoldDatabase): GoldDao = database.dao()
}
