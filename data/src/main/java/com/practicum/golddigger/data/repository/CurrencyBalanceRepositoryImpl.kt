package com.practicum.golddigger.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.practicum.golddigger.data.error.outcomeOf
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject

/** Balances live next to the manual metal rates, as plain decimal strings so no digit is lost. */
class CurrencyBalanceRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : CurrencyBalanceRepository {

    override fun observeBalance(currency: CurrencyCode): Flow<BigDecimal?> =
        dataStore.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .map { it.balanceOf(currency) }

    override suspend fun getBalances(): Outcome<Map<CurrencyCode, BigDecimal>> =
        outcomeOf({ DomainError.Storage }) {
            val prefs = dataStore.data.first()
            CurrencyCode.entries.mapNotNull { currency -> prefs.balanceOf(currency)?.let { currency to it } }.toMap()
        }

    override suspend fun saveBalance(currency: CurrencyCode, amount: BigDecimal?): Outcome<Unit> =
        outcomeOf({ DomainError.Storage }) {
            dataStore.edit { it.put(currency, amount) }
        }

    override suspend fun saveBalances(balances: Map<CurrencyCode, BigDecimal>): Outcome<Unit> =
        outcomeOf({ DomainError.Storage }) {
            dataStore.edit { prefs -> balances.forEach { (currency, amount) -> prefs.put(currency, amount) } }
        }

    private fun Preferences.balanceOf(currency: CurrencyCode): BigDecimal? =
        this[keyOf(currency)]?.toBigDecimalOrNull()

    private fun MutablePreferences.put(currency: CurrencyCode, amount: BigDecimal?) {
        if (amount != null) this[keyOf(currency)] = amount.toPlainString() else remove(keyOf(currency))
    }

    private fun keyOf(currency: CurrencyCode) = stringPreferencesKey("currency_balance_${currency.name}")
}
