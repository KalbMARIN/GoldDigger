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

class ImportBackupUseCasesTest {

    private val source = BackupLocation("content://downloads/backup.json")

    private fun purchase(day: Int, id: Int = 0) = Purchase(
        id = id,
        metal = MetalType.GOLD,
        weightGrams = BigDecimal("10"),
        pricePerGram = BigDecimal("245.5"),
        date = LocalDate.of(2026, 3, day),
    )

    private val purchases = FakePurchaseRepository(initial = listOf(purchase(day = 1, id = 1), purchase(day = 2, id = 2)))
    private val backups = FakeBackupRepository()
    private val prepareImport = PrepareImportUseCaseImpl(purchases, backups)
    private val balances = FakeCurrencyBalanceRepository(
        initial = mapOf(CurrencyCode.USD to BigDecimal("1"), CurrencyCode.EUR to BigDecimal("2")),
    )
    private val importBackup = ImportBackupUseCaseImpl(purchases, balances)
    private val fileBalances = mapOf(CurrencyCode.USD to BigDecimal("500"))

    private val fileContents = listOf(purchase(day = 1), purchase(day = 2), purchase(day = 3))

    @Test
    fun `preview counts purchases in the file and the new ones`() = runTest {
        backups.readResult = Outcome.Success(Backup(LocalDate.of(2026, 12, 1), fileContents))

        assertEquals(Outcome.Success(ImportPreview(incoming = fileContents, newCount = 1)), prepareImport(source))
    }

    @Test
    fun `preview total is the size of the file`() {
        assertEquals(3, ImportPreview(incoming = fileContents, newCount = 1).total)
    }

    @Test
    fun `a file without purchases is reported as empty`() = runTest {
        backups.readResult = Outcome.Success(Backup(LocalDate.of(2026, 12, 1), emptyList()))

        assertEquals(Outcome.Failure(DomainError.EmptyBackup), prepareImport(source))
    }

    @Test
    fun `a broken file fails the preview`() = runTest {
        backups.readResult = Outcome.Failure(DomainError.InvalidBackup)

        assertEquals(Outcome.Failure(DomainError.InvalidBackup), prepareImport(source))
    }

    @Test
    fun `a failed database read fails the preview`() = runTest {
        backups.readResult = Outcome.Success(Backup(LocalDate.of(2026, 12, 1), fileContents))
        purchases.readResult = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), prepareImport(source))
    }

    @Test
    fun `import stores only new purchases and returns their count`() = runTest {
        assertEquals(
            Outcome.Success(ImportResult(addedPurchases = 1, balances = BalanceImport.NOT_IN_FILE)),
            importBackup(ImportPreview(fileContents, newCount = 1)),
        )

        assertEquals(listOf(purchase(day = 3)), purchases.added)
    }

    @Test
    fun `import checks duplicates again against the current database`() = runTest {
        val preview = ImportPreview(fileContents, newCount = 1)
        importBackup(preview)
        purchases.added.clear()

        assertEquals(Outcome.Success(ImportResult(0, BalanceImport.NOT_IN_FILE)), importBackup(preview))
        assertEquals(emptyList<Purchase>(), purchases.added)
    }

    @Test
    fun `a failed insert is reported`() = runTest {
        purchases.result = Outcome.Failure(DomainError.Storage)

        assertEquals(Outcome.Failure(DomainError.Storage), importBackup(ImportPreview(fileContents, newCount = 1)))
    }

    @Test
    fun `preview carries the balances of the file`() = runTest {
        backups.readResult = Outcome.Success(Backup(LocalDate.of(2026, 12, 1), fileContents, fileBalances))

        assertEquals(
            Outcome.Success(ImportPreview(incoming = fileContents, newCount = 1, currencyBalances = fileBalances)),
            prepareImport(source),
        )
    }

    @Test
    fun `a file with only balances is not empty`() = runTest {
        backups.readResult = Outcome.Success(Backup(LocalDate.of(2026, 12, 1), emptyList(), fileBalances))

        assertEquals(
            Outcome.Success(ImportPreview(incoming = emptyList(), newCount = 0, currencyBalances = fileBalances)),
            prepareImport(source),
        )
    }

    @Test
    fun `balances of the file replace only the currencies it has`() = runTest {
        val result = importBackup(ImportPreview(fileContents, newCount = 1, currencyBalances = fileBalances))

        assertEquals(Outcome.Success(ImportResult(1, BalanceImport.RESTORED)), result)
        assertEquals(mapOf(CurrencyCode.USD to BigDecimal("500"), CurrencyCode.EUR to BigDecimal("2")), balances.balances.value)
    }

    @Test
    fun `purchases are stored before balances`() = runTest {
        val order = mutableListOf<String>()
        val recordingPurchases = object : com.practicum.golddigger.domain.repository.PurchaseRepository by purchases {
            override suspend fun addPurchases(purchases: List<Purchase>): Outcome<Unit> {
                order += "purchases"
                return Outcome.Success(Unit)
            }
        }
        val recordingBalances = object : com.practicum.golddigger.domain.repository.CurrencyBalanceRepository by balances {
            override suspend fun saveBalances(balances: Map<CurrencyCode, BigDecimal>): Outcome<Unit> {
                order += "balances"
                return Outcome.Success(Unit)
            }
        }

        ImportBackupUseCaseImpl(recordingPurchases, recordingBalances)(ImportPreview(fileContents, 1, fileBalances))

        assertEquals(listOf("purchases", "balances"), order)
    }

    @Test
    fun `failed purchases leave the balances untouched`() = runTest {
        purchases.result = Outcome.Failure(DomainError.Storage)

        val result = importBackup(ImportPreview(fileContents, newCount = 1, currencyBalances = fileBalances))

        assertEquals(Outcome.Failure(DomainError.Storage), result)
        assertEquals(emptyList<Map<CurrencyCode, BigDecimal>>(), balances.savedAll)
    }

    @Test
    fun `failed balances keep the stored purchases and are reported`() = runTest {
        balances.result = Outcome.Failure(DomainError.Storage)

        val result = importBackup(ImportPreview(fileContents, newCount = 1, currencyBalances = fileBalances))

        assertEquals(Outcome.Success(ImportResult(1, BalanceImport.FAILED)), result)
        assertEquals(listOf(purchase(day = 3)), purchases.added)
    }

    @Test
    fun `balances are restored when no purchase is new`() = runTest {
        val result = importBackup(ImportPreview(fileContents.take(2), newCount = 0, currencyBalances = fileBalances))

        assertEquals(Outcome.Success(ImportResult(0, BalanceImport.RESTORED)), result)
        assertEquals(emptyList<Purchase>(), purchases.added)
    }

    @Test
    fun `a failed database read stores no balances`() = runTest {
        purchases.readResult = Outcome.Failure(DomainError.Storage)

        assertEquals(
            Outcome.Failure(DomainError.Storage),
            importBackup(ImportPreview(fileContents, newCount = 1, currencyBalances = fileBalances)),
        )
        assertEquals(emptyList<Map<CurrencyCode, BigDecimal>>(), balances.savedAll)
    }
}
