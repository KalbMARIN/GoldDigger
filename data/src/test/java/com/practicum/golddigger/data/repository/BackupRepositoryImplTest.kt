package com.practicum.golddigger.data.repository

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRepositoryImplTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val repository = BackupRepositoryImpl(
        resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver,
        io = UnconfinedTestDispatcher(),
    )

    private fun purchase(day: Int) = Purchase(
        metal = MetalType.GOLD,
        weightGrams = BigDecimal("10.5"),
        pricePerGram = BigDecimal("245.55"),
        date = LocalDate.of(2026, 3, day),
    )

    private fun File.location() = BackupLocation(Uri.fromFile(this).toString())

    @Test
    fun `a written backup reads back the same`() = runTest {
        val file = folder.newFile("backup.json")
        val backup = Backup(LocalDate.of(2026, 12, 12), listOf(purchase(1), purchase(2)))

        assertEquals(Outcome.Success(Unit), repository.write(file.location(), backup))

        assertEquals(Outcome.Success(backup), repository.read(file.location()))
    }

    @Test
    fun `writing over a longer backup replaces it completely`() = runTest {
        val file = folder.newFile("backup.json")
        val long = Backup(LocalDate.of(2026, 12, 1), (1..20).map { purchase(it) })
        val short = Backup(LocalDate.of(2026, 12, 12), listOf(purchase(1)))

        repository.write(file.location(), long)
        repository.write(file.location(), short)

        assertEquals(Outcome.Success(short), repository.read(file.location()))
    }

    @Test
    fun `a file that cannot be opened is reported as unreadable`() = runTest {
        val missing = File(folder.root, "missing.json")

        assertEquals(Outcome.Failure(DomainError.UnreadableBackup), repository.read(missing.location()))
    }

    @Test
    fun `a file that is not a backup is reported as such`() = runTest {
        val file = folder.newFile("photo.jpg").apply { writeBytes(byteArrayOf(-1, -40, -1, -32, 0, 16)) }

        assertEquals(Outcome.Failure(DomainError.InvalidBackup), repository.read(file.location()))
    }

    @Test
    fun `an empty file is reported as empty`() = runTest {
        val file = folder.newFile("empty.json")

        assertEquals(Outcome.Failure(DomainError.EmptyBackup), repository.read(file.location()))
    }

    @Test
    fun `a file larger than any backup is not read into memory`() = runTest {
        val file = folder.newFile("huge.json").apply { writeBytes(ByteArray(5 * 1024 * 1024 + 1) { ' '.code.toByte() }) }

        assertEquals(Outcome.Failure(DomainError.InvalidBackup), repository.read(file.location()))
    }
}
