package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.repository.BackupRepository
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface ExportBackupUseCase {
    /** Writes every purchase and currency balance to [target] and returns how many purchases were written. */
    suspend operator fun invoke(target: BackupLocation): Outcome<Int>
}

class ExportBackupUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val balances: CurrencyBalanceRepository,
    private val backups: BackupRepository,
    private val clock: Clock,
) : ExportBackupUseCase {

    override suspend fun invoke(target: BackupLocation): Outcome<Int> {
        val stored = when (val read = purchases.getPurchases()) {
            is Outcome.Failure -> return read
            is Outcome.Success -> read.value
        }
        val held = when (val read = balances.getBalances()) {
            is Outcome.Failure -> return read
            is Outcome.Success -> read.value
        }
        val backup = Backup(exportedAt = LocalDate.now(clock), purchases = stored, currencyBalances = held)
        return backups.write(target, backup).map { stored.size }
    }
}
