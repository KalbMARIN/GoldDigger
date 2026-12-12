package com.practicum.golddigger.domain.fake

import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

class FakePurchaseRepository(
    initial: List<Purchase> = emptyList(),
    var result: Outcome<Unit> = Outcome.Success(Unit),
) : PurchaseRepository {

    val purchases = MutableStateFlow(initial)
    val added = mutableListOf<Purchase>()
    val deleted = mutableListOf<Purchase>()
    val updated = mutableListOf<Purchase>()
    var loadDelayMillis = 0L
    var subscriptions = 0
        private set

    override fun observePurchases(): Flow<List<Purchase>> = flow {
        subscriptions++
        if (loadDelayMillis > 0) delay(loadDelayMillis)
        emitAll(purchases)
    }

    var readResult: Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun getPurchases(): Outcome<List<Purchase>> = when (val read = readResult) {
        is Outcome.Success -> Outcome.Success(purchases.value)
        is Outcome.Failure -> read
    }

    override suspend fun addPurchases(purchases: List<Purchase>): Outcome<Unit> {
        added += purchases
        if (result is Outcome.Success) this.purchases.value += purchases
        return result
    }

    override suspend fun addPurchase(purchase: Purchase): Outcome<Unit> {
        added += purchase
        return result
    }

    override suspend fun updatePurchase(purchase: Purchase): Outcome<Unit> {
        updated += purchase
        return result
    }

    override suspend fun deletePurchase(purchase: Purchase): Outcome<Unit> {
        deleted += purchase
        return result
    }
}
