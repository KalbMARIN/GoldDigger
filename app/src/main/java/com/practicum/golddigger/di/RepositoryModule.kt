package com.practicum.golddigger.di

import com.practicum.golddigger.data.repository.BankRateRepositoryImpl
import com.practicum.golddigger.data.repository.GoldRepositoryImpl
import com.practicum.golddigger.data.repository.MarketRateRepositoryImpl
import com.practicum.golddigger.data.repository.PurchaseRepositoryImpl
import com.practicum.golddigger.domain.repository.BankRateRepository
import com.practicum.golddigger.domain.repository.GoldRepository
import com.practicum.golddigger.domain.repository.MarketRateRepository
import com.practicum.golddigger.domain.repository.PurchaseRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindPurchaseRepository(impl: PurchaseRepositoryImpl): PurchaseRepository

    @Binds
    abstract fun bindBankRateRepository(impl: BankRateRepositoryImpl): BankRateRepository

    @Binds
    abstract fun bindMarketRateRepository(impl: MarketRateRepositoryImpl): MarketRateRepository

    @Binds
    abstract fun bindGoldRepository(impl: GoldRepositoryImpl): GoldRepository
}
