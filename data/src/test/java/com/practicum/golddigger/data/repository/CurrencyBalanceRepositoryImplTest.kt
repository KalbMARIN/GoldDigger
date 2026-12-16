package com.practicum.golddigger.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.math.BigDecimal

class CurrencyBalanceRepositoryImplTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tmp.newFile("test.preferences_pb") },
        )

    private val failing = object : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("corrupted") }
        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = throw IOException("disk full")
    }

    @Test
    fun `saved balance is read back exactly`() = runTest {
        val repository = CurrencyBalanceRepositoryImpl(dataStore())
        val amounts = listOf(BigDecimal("500"), BigDecimal("0.123456789012345678901"), BigDecimal("1000.50"))

        amounts.forEach { amount ->
            assertEquals(Outcome.Success(Unit), repository.saveBalance(CurrencyCode.USD, amount))
            assertEquals(amount, repository.observeBalance(CurrencyCode.USD).first())
        }
    }

    @Test
    fun `balances are stored as plain strings under per currency keys`() = runTest {
        val store = dataStore()
        val repository = CurrencyBalanceRepositoryImpl(store)

        repository.saveBalance(CurrencyCode.USD, BigDecimal("1E+3"))
        repository.saveBalance(CurrencyCode.EUR, BigDecimal("120.55"))

        val prefs = store.data.first()
        assertEquals("1000", prefs[stringPreferencesKey("currency_balance_USD")])
        assertEquals("120.55", prefs[stringPreferencesKey("currency_balance_EUR")])
    }

    @Test
    fun `a currency without balance is null`() = runTest {
        assertNull(CurrencyBalanceRepositoryImpl(dataStore()).observeBalance(CurrencyCode.EUR).first())
    }

    @Test
    fun `null clears the balance`() = runTest {
        val repository = CurrencyBalanceRepositoryImpl(dataStore())
        repository.saveBalance(CurrencyCode.USD, BigDecimal("500"))

        repository.saveBalance(CurrencyCode.USD, null)

        assertNull(repository.observeBalance(CurrencyCode.USD).first())
    }

    @Test
    fun `an unparsable value means no balance`() = runTest {
        val store = dataStore()
        store.edit { it[stringPreferencesKey("currency_balance_USD")] = "abc" }

        assertNull(CurrencyBalanceRepositoryImpl(store).observeBalance(CurrencyCode.USD).first())
    }

    @Test
    fun `other settings are left as they are`() = runTest {
        val store = dataStore()
        store.edit { it[stringPreferencesKey("bank_rate_GOLD")] = "363.79" }

        CurrencyBalanceRepositoryImpl(store).saveBalances(mapOf(CurrencyCode.USD to BigDecimal("500")))

        assertEquals("363.79", store.data.first()[stringPreferencesKey("bank_rate_GOLD")])
    }

    @Test
    fun `get balances returns every stored balance`() = runTest {
        val store = dataStore()
        store.edit { it[stringPreferencesKey("currency_balance_EUR")] = "not a number" }
        val repository = CurrencyBalanceRepositoryImpl(store)
        repository.saveBalance(CurrencyCode.USD, BigDecimal("500"))

        assertEquals(Outcome.Success(mapOf(CurrencyCode.USD to BigDecimal("500"))), repository.getBalances())
    }

    @Test
    fun `saving several balances keeps the currencies not given`() = runTest {
        val repository = CurrencyBalanceRepositoryImpl(dataStore())
        repository.saveBalance(CurrencyCode.EUR, BigDecimal("120"))
        repository.saveBalance(CurrencyCode.USD, BigDecimal("1"))

        assertEquals(Outcome.Success(Unit), repository.saveBalances(mapOf(CurrencyCode.USD to BigDecimal("500"))))

        assertEquals(
            Outcome.Success(mapOf(CurrencyCode.USD to BigDecimal("500"), CurrencyCode.EUR to BigDecimal("120"))),
            repository.getBalances(),
        )
    }

    @Test
    fun `unreadable preferences mean no balance when observed`() = runTest {
        assertNull(CurrencyBalanceRepositoryImpl(failing).observeBalance(CurrencyCode.USD).first())
    }

    @Test
    fun `unreadable preferences fail a one shot read`() = runTest {
        assertEquals(Outcome.Failure(DomainError.Storage), CurrencyBalanceRepositoryImpl(failing).getBalances())
    }

    @Test
    fun `a failed write is a storage error`() = runTest {
        val repository = CurrencyBalanceRepositoryImpl(failing)

        assertEquals(Outcome.Failure(DomainError.Storage), repository.saveBalance(CurrencyCode.USD, BigDecimal("1")))
        assertEquals(
            Outcome.Failure(DomainError.Storage),
            repository.saveBalances(mapOf(CurrencyCode.USD to BigDecimal("1"))),
        )
    }
}
