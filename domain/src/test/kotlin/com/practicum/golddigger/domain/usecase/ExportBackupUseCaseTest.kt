package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.fake.FakeBackupRepository
import com.practicum.golddigger.domain.fake.FakeCurrencyBalanceRepository
import com.practicum.golddigger.domain.fake.FakePurchaseRepository
import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class ExportBackupUseCaseTest {

    private val target = BackupLocation("content://downloads/backup.json")
    private val stored = listOf(
        Purchase(id = 1, metal = MetalType.GOLD, weightGrams = BigDecimal("10"), pricePerGram = BigDecimal("245.5"), date = LocalDate.of(2026, 3, 1)),
        Purchase(id = 2, metal = MetalType.SILVER, weightGrams = BigDecimal("31.1035"), pricePerGram = BigDecimal("4.42"), date = LocalDate.of(2026, 5, 2)),
    )
    private val purchases = FakePurchaseRepository(initial = stored)
    private val balances = FakeCurrencyBalanceRepository(initial = mapOf(CurrencyCode.USD to BigDecimal("500")))
    private val backups = FakeBackupRepository()
    private val exportBackup = ExportBackupUseCaseImpl(purchases, balances, backups, testClock)

    @Test
    fun `writes every purchase dated today and returns their count`() = runTest {
        assertEquals(Outcome.Success(2), exportBackup(target))

        assertEquals(
            listOf(target to Backup(LocalDate.of(2026, 12, 4), stored, mapOf(CurrencyCode.USD to BigDecimal("500")))),
            backups.written,
        )
    }

    @Test
    fun `a failed read writes nothing`() = runTest {
        purchases.readResult = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), exportBackup(target))
        assertEquals(emptyList<Any>(), backups.written)
    }

    @Test
    fun `a failed write is reported`() = runTest {
        backups.writeResult = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), exportBackup(target))
    }

    @Test
    fun `a failed balance read writes nothing`() = runTest {
        balances.readResult = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), exportBackup(target))
        assertEquals(emptyList<Any>(), backups.written)
    }

    @Test
    fun `balances are exported even without purchases`() = runTest {
        purchases.purchases.value = emptyList()

        assertEquals(Outcome.Success(0), exportBackup(target))
        assertEquals(mapOf(CurrencyCode.USD to BigDecimal("500")), backups.written.single().second.currencyBalances)
    }
}
