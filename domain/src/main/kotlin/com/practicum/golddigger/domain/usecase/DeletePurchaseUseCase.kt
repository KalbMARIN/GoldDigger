package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.Outcome
import javax.inject.Inject

interface DeletePurchaseUseCase {
    suspend operator fun invoke(purchase: Purchase): Outcome<Unit>
}

class DeletePurchaseUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
) : DeletePurchaseUseCase {

    override suspend fun invoke(purchase: Purchase): Outcome<Unit> = purchases.deletePurchase(purchase)
}
