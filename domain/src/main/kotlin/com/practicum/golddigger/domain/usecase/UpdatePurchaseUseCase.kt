package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface UpdatePurchaseUseCase {
    suspend operator fun invoke(purchase: Purchase): Outcome<Unit>
}

class UpdatePurchaseUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val clock: Clock,
) : UpdatePurchaseUseCase {

    override suspend fun invoke(purchase: Purchase): Outcome<Unit> {
        val valid = purchase.id != 0 &&
            purchase.weightGrams.signum() > 0 &&
            purchase.pricePerGram.signum() > 0 &&
            !purchase.date.isAfter(LocalDate.now(clock))
        if (!valid) return Outcome.Failure(DomainError.InvalidInput)
        return purchases.updatePurchase(purchase)
    }
}
