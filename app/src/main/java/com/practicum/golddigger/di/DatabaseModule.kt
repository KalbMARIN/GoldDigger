package com.practicum.golddigger.di

import android.content.Context
import androidx.room.Room
import com.practicum.golddigger.data.local.GoldDao
import com.practicum.golddigger.data.local.GoldDatabase
import com.practicum.golddigger.data.local.GoldPrefs
import com.practicum.golddigger.data.local.MIGRATION_1_2
import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.data.repository.GoldRepositoryImpl
import com.practicum.golddigger.domain.repository.GoldRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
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

    @Provides
    @Singleton
    fun provideGoldPrefs(@ApplicationContext context: Context): GoldPrefs {
        return GoldPrefs(context)
    }

    @Provides
    @Singleton
    fun provideRetrofit(): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://api.nbrb.by/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideNbRbApi(retrofit: Retrofit): NbRbApi {
        return retrofit.create(NbRbApi::class.java)
    }

    @Provides
    @Singleton
    fun provideGoldRepository(
        dao: GoldDao,
        prefs: GoldPrefs,
        api: NbRbApi
    ): GoldRepository {
        return GoldRepositoryImpl(dao, prefs, api)
    }
}