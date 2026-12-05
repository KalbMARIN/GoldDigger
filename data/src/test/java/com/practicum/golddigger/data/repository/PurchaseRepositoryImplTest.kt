package com.practicum.golddigger.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.practicum.golddigger.data.local.GoldDatabase
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PurchaseRepositoryImplTest {

    private lateinit var database: GoldDatabase
    private lateinit var repository: PurchaseRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, GoldDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PurchaseRepositoryImpl(database.dao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun purchase(
        day: Int,
        metal: MetalType = MetalType.GOLD,
    ) = Purchase(
        metal = metal,
        weightGrams = BigDecimal("1.5"),
        pricePerGram = BigDecimal("200.5"),
        date = LocalDate.of(2024, 3, day),
    )

    @Test
    fun `added purchase is observed newest first`() = runTest {
        repository.addPurchase(purchase(day = 1))
        repository.addPurchase(purchase(day = 5))

        repository.observePurchases().test {
            val list = awaitItem()
            assertEquals(listOf(5, 1), list.map { it.date.dayOfMonth })
            assertEquals(BigDecimal("1.5"), list.first().weightGrams)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleted purchase disappears`() = runTest {
        repository.addPurchase(purchase(day = 1))

        repository.observePurchases().test {
            val saved = awaitItem().single()
            assertEquals(Outcome.Success(Unit), repository.deletePurchase(saved))
            assertEquals(emptyList<Purchase>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `purchases keep metal type`() = runTest {
        repository.addPurchase(purchase(day = 1, metal = MetalType.SILVER))

        repository.observePurchases().test {
            assertEquals(MetalType.SILVER, awaitItem().single().metal)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `updated purchase keeps its id and gets new values`() = runTest {
        repository.addPurchase(purchase(day = 1))

        repository.observePurchases().test {
            val saved = awaitItem().single()
            val edited = saved.copy(weightGrams = BigDecimal("2.25"), pricePerGram = BigDecimal("210.75"), date = LocalDate.of(2024, 3, 9))
            assertEquals(Outcome.Success(Unit), repository.updatePurchase(edited))
            assertEquals(listOf(edited), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleted purchase added back keeps its id and data`() = runTest {
        repository.addPurchase(purchase(day = 1).copy(note = "bar"))

        repository.observePurchases().test {
            val saved = awaitItem().single()
            repository.deletePurchase(saved)
            assertEquals(emptyList<Purchase>(), awaitItem())
            repository.addPurchase(saved)
            assertEquals(listOf(saved), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
