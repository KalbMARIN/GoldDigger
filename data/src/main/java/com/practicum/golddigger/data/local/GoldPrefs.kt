package com.practicum.golddigger.data.local

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.practicum.golddigger.domain.model.MetalType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GoldPrefs(
    private val context: Context
) {

    private val Context.dataStore by preferencesDataStore(name = "gold_prefs")


    private fun getBankPriceKey(metalType: MetalType) =
        doublePreferencesKey("bank_price_${metalType.name}")


    fun getBankPrice(metalType: MetalType): Flow<Double> = context.dataStore.data.map { prefs ->
        prefs[getBankPriceKey(metalType)] ?: 0.0
    }

    suspend fun saveBankPrice(metalType: MetalType, price: Double) {
        context.dataStore.edit { prefs ->
            prefs[getBankPriceKey(metalType)] = price
        }
    }
}