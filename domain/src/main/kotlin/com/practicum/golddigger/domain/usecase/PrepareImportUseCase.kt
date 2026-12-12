package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.backup.newPurchases
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.BackupRepository
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.map
import javax.inject.Inject

/** What a backup file would bring in: all its purchases and how many of them are not stored yet. */
data class ImportPreview(
    val incoming: List<Purchase>,
    val newCount: Int,
) {
    val total: Int get() = incoming.size
}

interface PrepareImportUseCase {
    suspend operator fun invoke(source: BackupLocation): Outcome<ImportPreview>
}

class PrepareImportUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val backups: BackupRepository,
) : PrepareImportUseCase {

    override suspend fun invoke(source: BackupLocation): Outcome<ImportPreview> =
        when (val backup = backups.read(source)) {
            is Outcome.Failure -> backup
            is Outcome.Success -> if (backup.value.purchases.isEmpty()) {
                Outcome.Failure(DomainError.EmptyBackup)
            } else {
                purchases.getPurchases().map { stored ->
                    val incoming = backup.value.purchases
                    ImportPreview(incoming = incoming, newCount = newPurchases(stored, incoming).size)
                }
            }
        }
}
