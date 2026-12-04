package com.practicum.golddigger.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.practicum.golddigger.data.error.outcomeOf
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.BankRateRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject

class BankRateRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : BankRateRepository {

    override fun observeBankRate(metal: MetalType): Flow<BigDecimal?> =
        dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { prefs ->
            prefs[rateKey(metal)]?.toBigDecimalOrNull()
                ?: prefs[legacyKey(metal)]?.takeIf { it > 0.0 }?.let(BigDecimal::valueOf)
        }

    override suspend fun saveBankRate(metal: MetalType, rate: BigDecimal?): Outcome<Unit> =
        outcomeOf({ DomainError.Storage }) {
            dataStore.edit { prefs ->
                if (rate != null) {
                    prefs[rateKey(metal)] = rate.toPlainString()
                } else {
                    prefs.remove(rateKey(metal))
                }
                prefs.remove(legacyKey(metal))
            }
        }

    private fun rateKey(metal: MetalType) = stringPreferencesKey("bank_rate_${metal.name}")

    private fun legacyKey(metal: MetalType) = doublePreferencesKey("bank_price_${metal.name}")
}
