package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.backup.newPurchases
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.Outcome
import javax.inject.Inject

enum class BalanceImport { NOT_IN_FILE, RESTORED, FAILED }

data class ImportResult(
    val addedPurchases: Int,
    val balances: BalanceImport,
)

interface ImportBackupUseCase {
    /**
     * Stores the purchases from [preview] that are still new, all or none, then the currency
     * balances of the file. Purchases and balances live in different stores, so they cannot be
     * written together: when the purchases fail nothing changes and the error is returned; when only
     * the balances fail the purchases stay and the result says [BalanceImport.FAILED].
     */
    suspend operator fun invoke(preview: ImportPreview): Outcome<ImportResult>
}

class ImportBackupUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val balances: CurrencyBalanceRepository,
) : ImportBackupUseCase {

    override suspend fun invoke(preview: ImportPreview): Outcome<ImportResult> {
        val stored = when (val read = purchases.getPurchases()) {
            is Outcome.Failure -> return read
            is Outcome.Success -> read.value
        }
        val fresh = newPurchases(stored, preview.incoming)
        if (fresh.isNotEmpty()) {
            val added = purchases.addPurchases(fresh)
            if (added is Outcome.Failure) return added
        }
        val balanceImport = when {
            preview.currencyBalances.isEmpty() -> BalanceImport.NOT_IN_FILE
            balances.saveBalances(preview.currencyBalances) is Outcome.Success -> BalanceImport.RESTORED
            else -> BalanceImport.FAILED
        }
        return Outcome.Success(ImportResult(addedPurchases = fresh.size, balances = balanceImport))
    }
}
