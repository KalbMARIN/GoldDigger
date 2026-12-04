package com.practicum.golddigger.data.repository

import com.practicum.golddigger.data.local.GoldDao
import com.practicum.golddigger.data.local.GoldPrefs
import com.practicum.golddigger.data.local.GoldPurchaseEntity
import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.domain.repository.MarketPrice
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.repository.GoldRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoldRepositoryImpl @Inject constructor(
    private val dao: GoldDao,
    private val prefs: GoldPrefs,
    private val api: NbRbApi
) : GoldRepository {

    override fun getAllPurchases(): Flow<List<GoldPurchaseEntity>> {
        return dao.getAllPurchases()
    }

    override suspend fun insertPurchase(purchase: GoldPurchaseEntity) = withContext(Dispatchers.IO) {
        dao.insertPurchase(purchase)
    }

    override suspend fun deletePurchase(purchase: GoldPurchaseEntity) = withContext(Dispatchers.IO) {
        dao.deletePurchase(purchase)
    }

    override fun getBankPrice(metalType: MetalType): Flow<Double> {
        return prefs.getBankPrice(metalType)
    }

    override suspend fun saveBankPrice(metalType: MetalType, price: Double) = withContext(Dispatchers.IO) {
        prefs.saveBankPrice(metalType, price)
    }

    override suspend fun getMarketPrices(
        metalId: Int,
        startDate: String,
        endDate: String
    ): List<MarketPrice> {
        return api.getPrices(metalId, startDate, endDate).mapNotNull {
            MarketPrice(
                date = it.date ?: return@mapNotNull null,
                metalId = it.metalId ?: return@mapNotNull null,
                value = it.value ?: return@mapNotNull null,
            )
        }
    }
}