package com.practicum.golddigger.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.math.BigDecimal

class BankRateRepositoryImplTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tmp.newFile("test.preferences_pb") },
        )

    @Test
    fun `saved rate is read back exactly`() = runTest {
        val repository = BankRateRepositoryImpl(dataStore())
        val rates = listOf(BigDecimal("12.5"), BigDecimal("0.123456789012345678901"))

        rates.forEach { rate ->
            assertTrue(repository.saveBankRate(MetalType.GOLD, rate) is Outcome.Success<*>)
            assertEquals(rate, repository.observeBankRate(MetalType.GOLD).first())
        }
    }

    @Test
    fun `rates are kept per metal`() = runTest {
        val repository = BankRateRepositoryImpl(dataStore())

        repository.saveBankRate(MetalType.GOLD, BigDecimal("12.5"))
        repository.saveBankRate(MetalType.SILVER, BigDecimal("0.75"))

        assertEquals(BigDecimal("12.5"), repository.observeBankRate(MetalType.GOLD).first())
        assertEquals(BigDecimal("0.75"), repository.observeBankRate(MetalType.SILVER).first())
    }

    @Test
    fun `null clears rate`() = runTest {
        val store = dataStore()
        val repository = BankRateRepositoryImpl(store)
        store.edit { it[doublePreferencesKey("bank_price_GOLD")] = 7.0 }
        repository.saveBankRate(MetalType.GOLD, BigDecimal("12.5"))

        repository.saveBankRate(MetalType.GOLD, null)

        assertNull(repository.observeBankRate(MetalType.GOLD).first())
        assertNull(store.data.first()[doublePreferencesKey("bank_price_GOLD")])
    }

    @Test
    fun `legacy double rate is read`() = runTest {
        val store = dataStore()
        store.edit { it[doublePreferencesKey("bank_price_GOLD")] = 12.5 }

        val rate = BankRateRepositoryImpl(store).observeBankRate(MetalType.GOLD).first()

        assertEquals(BigDecimal("12.5"), rate)
    }

    @Test
    fun `legacy zero means no rate`() = runTest {
        val store = dataStore()
        store.edit { it[doublePreferencesKey("bank_price_GOLD")] = 0.0 }

        assertNull(BankRateRepositoryImpl(store).observeBankRate(MetalType.GOLD).first())
    }

    @Test
    fun `saving replaces legacy value`() = runTest {
        val store = dataStore()
        store.edit { it[doublePreferencesKey("bank_price_GOLD")] = 7.0 }
        val repository = BankRateRepositoryImpl(store)

        repository.saveBankRate(MetalType.GOLD, BigDecimal("12.5"))

        val prefs = store.data.first()
        assertNull(prefs[doublePreferencesKey("bank_price_GOLD")])
        assertEquals("12.5", prefs[stringPreferencesKey("bank_rate_GOLD")])
        assertEquals(BigDecimal("12.5"), repository.observeBankRate(MetalType.GOLD).first())
    }

    @Test
    fun `unparsable value falls back to legacy`() = runTest {
        val store = dataStore()
        store.edit {
            it[stringPreferencesKey("bank_rate_GOLD")] = "abc"
            it[doublePreferencesKey("bank_price_GOLD")] = 3.5
        }

        assertEquals(
            BigDecimal("3.5"),
            BankRateRepositoryImpl(store).observeBankRate(MetalType.GOLD).first(),
        )
    }

    @Test
    fun `unreadable preferences mean no rate`() = runTest {
        val failing = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException("corrupted") }
            override suspend fun updateData(
                transform: suspend (t: Preferences) -> Preferences,
            ): Preferences = throw IOException("corrupted")
        }

        assertNull(BankRateRepositoryImpl(failing).observeBankRate(MetalType.GOLD).first())
    }
}
