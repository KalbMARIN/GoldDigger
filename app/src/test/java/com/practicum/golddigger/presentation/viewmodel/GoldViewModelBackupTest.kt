package com.practicum.golddigger.presentation.viewmodel

import app.cash.turbine.test
import com.practicum.golddigger.MainDispatcherRule
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.usecase.BalanceImport
import com.practicum.golddigger.domain.usecase.ImportPreview
import com.practicum.golddigger.domain.usecase.ImportResult
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldEvent
import com.practicum.golddigger.presentation.model.ImportPrompt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class GoldViewModelBackupTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val file = "content://com.android.providers.downloads.documents/document/42"

    private fun purchase(day: Int) = Purchase(
        metal = MetalType.GOLD,
        weightGrams = BigDecimal("10"),
        pricePerGram = BigDecimal("245.5"),
        date = LocalDate.of(2026, 3, day),
    )

    private val preview = ImportPreview(incoming = listOf(purchase(1), purchase(2), purchase(3)), newCount = 2)

    @Test
    fun `export writes to the picked file and reports the count`() = runTest {
        val fakes = FakeUseCases().apply { exportBackup.result = Outcome.Success(4) }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.ExportBackup(file))

            assertEquals(GoldEvent.BackupExported(4), awaitItem())
        }
        assertEquals(listOf(BackupLocation(file)), fakes.exportBackup.targets)
    }

    @Test
    fun `a failed export shows the error`() = runTest {
        val fakes = FakeUseCases().apply { exportBackup.result = Outcome.Failure(DomainError.Storage) }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.ExportBackup(file))

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
    }

    @Test
    fun `a file with new purchases asks for confirmation`() = runTest {
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Success(preview) }
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.ImportBackup(file))

        assertEquals(ImportPrompt(total = 3, newCount = 2), viewModel.state.value.importPrompt)
        assertEquals(listOf(BackupLocation(file)), fakes.prepareImport.sources)
        assertEquals(emptyList<ImportPreview>(), fakes.importBackup.previews)
    }

    @Test
    fun `confirming imports the previewed file and reports the count`() = runTest {
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Success(preview) }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ImportBackup(file))

        viewModel.events.test {
            viewModel.onAction(GoldAction.ConfirmImport)

            assertEquals(GoldEvent.BackupImported(2, BalanceImport.NOT_IN_FILE), awaitItem())
        }
        assertNull(viewModel.state.value.importPrompt)
        assertEquals(listOf(preview), fakes.importBackup.previews)
    }

    @Test
    fun `confirming twice imports once`() = runTest {
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Success(preview) }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ImportBackup(file))

        viewModel.onAction(GoldAction.ConfirmImport)
        viewModel.onAction(GoldAction.ConfirmImport)

        assertEquals(listOf(preview), fakes.importBackup.previews)
    }

    @Test
    fun `dismissing the confirmation imports nothing`() = runTest {
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Success(preview) }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ImportBackup(file))

        viewModel.onAction(GoldAction.DismissImport)

        assertNull(viewModel.state.value.importPrompt)
        assertEquals(emptyList<ImportPreview>(), fakes.importBackup.previews)
    }

    @Test
    fun `a file with nothing new says so without asking`() = runTest {
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Success(preview.copy(newCount = 0)) }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.ImportBackup(file))

            assertEquals(GoldEvent.NothingToImport(3), awaitItem())
        }
        assertNull(viewModel.state.value.importPrompt)
    }

    @Test
    fun `a broken file shows the error and asks nothing`() = runTest {
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Failure(DomainError.InvalidBackup) }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.ImportBackup(file))

            assertEquals(GoldEvent.ShowError(DomainError.InvalidBackup), awaitItem())
        }
        assertNull(viewModel.state.value.importPrompt)
    }

    @Test
    fun `a failed import shows the error`() = runTest {
        val fakes = FakeUseCases().apply {
            prepareImport.result = Outcome.Success(preview)
            importBackup.result = Outcome.Failure(DomainError.Storage)
        }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ImportBackup(file))

        viewModel.events.test {
            viewModel.onAction(GoldAction.ConfirmImport)

            assertEquals(GoldEvent.ShowError(DomainError.Storage), awaitItem())
        }
    }

    private val balances = mapOf(CurrencyCode.USD to BigDecimal("500"), CurrencyCode.EUR to BigDecimal("120.5"))

    @Test
    fun `the confirmation shows the balances of the file`() = runTest {
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Success(preview.copy(currencyBalances = balances)) }
        val viewModel = fakes.createViewModel()

        viewModel.onAction(GoldAction.ImportBackup(file))

        assertEquals(ImportPrompt(total = 3, newCount = 2, balances = balances), viewModel.state.value.importPrompt)
    }

    @Test
    fun `a file with balances but no new purchases still asks`() = runTest {
        val onlyBalances = preview.copy(newCount = 0, currencyBalances = balances)
        val fakes = FakeUseCases().apply { prepareImport.result = Outcome.Success(onlyBalances) }
        val viewModel = fakes.createViewModel()

        viewModel.events.test {
            viewModel.onAction(GoldAction.ImportBackup(file))

            expectNoEvents()
        }
        assertEquals(ImportPrompt(total = 3, newCount = 0, balances = balances), viewModel.state.value.importPrompt)
    }

    @Test
    fun `restored balances are reported`() = runTest {
        val fakes = FakeUseCases().apply {
            prepareImport.result = Outcome.Success(preview.copy(newCount = 0, currencyBalances = balances))
            importBackup.result = Outcome.Success(ImportResult(0, BalanceImport.RESTORED))
        }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ImportBackup(file))

        viewModel.events.test {
            viewModel.onAction(GoldAction.ConfirmImport)

            assertEquals(GoldEvent.BackupImported(0, BalanceImport.RESTORED), awaitItem())
        }
    }

    @Test
    fun `balances that could not be saved are reported with the added purchases`() = runTest {
        val fakes = FakeUseCases().apply {
            prepareImport.result = Outcome.Success(preview.copy(currencyBalances = balances))
            importBackup.result = Outcome.Success(ImportResult(2, BalanceImport.FAILED))
        }
        val viewModel = fakes.createViewModel()
        viewModel.onAction(GoldAction.ImportBackup(file))

        viewModel.events.test {
            viewModel.onAction(GoldAction.ConfirmImport)

            assertEquals(GoldEvent.BackupImported(2, BalanceImport.FAILED), awaitItem())
        }
    }
}
