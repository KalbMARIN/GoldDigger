package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.backup.newPurchases
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.result.map
import javax.inject.Inject

interface ImportBackupUseCase {
    /** Stores the purchases from [preview] that are still new, all or none, and returns how many were added. */
    suspend operator fun invoke(preview: ImportPreview): Outcome<Int>
}

class ImportBackupUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
) : ImportBackupUseCase {

    override suspend fun invoke(preview: ImportPreview): Outcome<Int> =
        when (val stored = purchases.getPurchases()) {
            is Outcome.Failure -> stored
            is Outcome.Success -> {
                val fresh = newPurchases(stored.value, preview.incoming)
                if (fresh.isEmpty()) Outcome.Success(0) else purchases.addPurchases(fresh).map { fresh.size }
            }
        }
}
