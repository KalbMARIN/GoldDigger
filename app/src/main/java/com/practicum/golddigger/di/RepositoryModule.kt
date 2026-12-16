package com.practicum.golddigger.di

import com.practicum.golddigger.data.repository.BackupRepositoryImpl
import com.practicum.golddigger.data.repository.BankRateRepositoryImpl
import com.practicum.golddigger.data.repository.CurrencyBalanceRepositoryImpl
import com.practicum.golddigger.data.repository.CurrencyRateRepositoryImpl
import com.practicum.golddigger.data.repository.MarketRateRepositoryImpl
import com.practicum.golddigger.data.repository.PurchaseRepositoryImpl
import com.practicum.golddigger.domain.repository.BackupRepository
import com.practicum.golddigger.domain.repository.BankRateRepository
import com.practicum.golddigger.domain.repository.CurrencyBalanceRepository
import com.practicum.golddigger.domain.repository.CurrencyRateRepository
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
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    abstract fun bindCurrencyRateRepository(impl: CurrencyRateRepositoryImpl): CurrencyRateRepository

    @Binds
    abstract fun bindCurrencyBalanceRepository(impl: CurrencyBalanceRepositoryImpl): CurrencyBalanceRepository
}
