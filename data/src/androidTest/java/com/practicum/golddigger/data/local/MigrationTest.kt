package com.practicum.golddigger.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.practicum.golddigger.domain.model.MetalType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MigrationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, GoldDatabase::class.java)

    @Test
    fun migrate1To2_keepsRowsAndDefaultsMetalTypeToGold() = runTest {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL("INSERT INTO gold_purchases (weight, priceAtBuy, date, note) VALUES (10.5, 200.0, 1000, 'first')")
            db.execSQL("INSERT INTO gold_purchases (weight, priceAtBuy, date, note) VALUES (3.0, 180.5, 2000, 'second')")
        }

        helper.runMigrationsAndValidate(TEST_DB, 2, true, MIGRATION_1_2).use { db ->
            db.query("SELECT note, metalType FROM gold_purchases ORDER BY date").use { cursor ->
                val rows = buildList {
                    while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1))
                }
                assertEquals(listOf("first" to "GOLD", "second" to "GOLD"), rows)
            }
        }

        val context = instrumentation.targetContext
        val database = Room.databaseBuilder(context, GoldDatabase::class.java, TEST_DB)
            .addMigrations(MIGRATION_1_2)
            .build()
        try {
            val purchases = database.dao().getAllPurchases().first()
            assertEquals(
                setOf(
                    Quad(10.5, 200.0, 1000L, "first"),
                    Quad(3.0, 180.5, 2000L, "second"),
                ),
                purchases.map { Quad(it.weight, it.priceAtBuy, it.date, it.note) }.toSet(),
            )
            assertEquals(2, purchases.size)
            assertEquals(listOf(MetalType.GOLD, MetalType.GOLD), purchases.map { it.metalType })
        } finally {
            database.close()
        }
    }

    private data class Quad(val weight: Double, val priceAtBuy: Double, val date: Long, val note: String)

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
