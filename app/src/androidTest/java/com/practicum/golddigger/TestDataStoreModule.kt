package com.practicum.golddigger

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.practicum.golddigger.di.DataStoreModule
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.io.File
import java.util.UUID
import javax.inject.Singleton

/**
 * Each test gets settings of its own, so balances set by one test neither reach the next one nor
 * the data of the app installed on the device.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DataStoreModule::class])
object TestDataStoreModule {

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        // Two stores may not share a file in one process, and every test builds a new component.
        val directory = File(context.cacheDir, "test_prefs").apply { mkdirs() }
        return PreferenceDataStoreFactory.create {
            File(directory, "${UUID.randomUUID()}.preferences_pb")
        }
    }
}
