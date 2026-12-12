package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.repository.BackupRepository
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface ExportBackupUseCase {
    /** Writes every purchase to [target] and returns how many were written. */
    suspend operator fun invoke(target: BackupLocation): Outcome<Int>
}

class ExportBackupUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val backups: BackupRepository,
    private val clock: Clock,
) : ExportBackupUseCase {

    override suspend fun invoke(target: BackupLocation): Outcome<Int> =
        when (val stored = purchases.getPurchases()) {
            is Outcome.Failure -> stored
            is Outcome.Success -> backups
                .write(target, Backup(exportedAt = LocalDate.now(clock), purchases = stored.value))
                .map { stored.value.size }
        }
}
