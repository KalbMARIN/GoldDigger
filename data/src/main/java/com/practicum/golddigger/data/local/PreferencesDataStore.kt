package com.practicum.golddigger.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore

val Context.goldPreferences: DataStore<Preferences> by preferencesDataStore(
    name = "gold_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
