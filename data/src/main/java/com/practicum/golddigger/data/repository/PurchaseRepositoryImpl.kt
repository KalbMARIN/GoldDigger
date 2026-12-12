package com.practicum.golddigger.data.repository

import com.practicum.golddigger.data.error.outcomeOf
import com.practicum.golddigger.data.local.GoldDao
import com.practicum.golddigger.data.mapper.toDomain
import com.practicum.golddigger.data.mapper.toEntity
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PurchaseRepositoryImpl @Inject constructor(
    private val dao: GoldDao,
) : PurchaseRepository {

    override fun observePurchases(): Flow<List<Purchase>> =
        dao.getAllPurchases().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getPurchases(): Outcome<List<Purchase>> =
        outcomeOf({ DomainError.Storage }) { dao.getPurchasesOnce().map { it.toDomain() } }

    override suspend fun addPurchases(purchases: List<Purchase>): Outcome<Unit> =
        outcomeOf({ DomainError.Storage }) { dao.insertPurchases(purchases.map { it.toEntity() }) }

    override suspend fun addPurchase(purchase: Purchase): Outcome<Unit> =
        outcomeOf({ DomainError.Storage }) { dao.insertPurchase(purchase.toEntity()) }

    override suspend fun updatePurchase(purchase: Purchase): Outcome<Unit> =
        outcomeOf({ DomainError.Storage }) { dao.updatePurchase(purchase.toEntity()) }

    override suspend fun deletePurchase(purchase: Purchase): Outcome<Unit> =
        outcomeOf({ DomainError.Storage }) { dao.deletePurchase(purchase.toEntity()) }
}
