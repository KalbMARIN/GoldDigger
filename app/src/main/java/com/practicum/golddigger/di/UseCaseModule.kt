package com.practicum.golddigger.di

import com.practicum.golddigger.domain.usecase.AddPurchaseUseCase
import com.practicum.golddigger.domain.usecase.AddPurchaseUseCaseImpl
import com.practicum.golddigger.domain.usecase.DeletePurchaseUseCase
import com.practicum.golddigger.domain.usecase.DeletePurchaseUseCaseImpl
import com.practicum.golddigger.domain.usecase.ExportBackupUseCase
import com.practicum.golddigger.domain.usecase.ExportBackupUseCaseImpl
import com.practicum.golddigger.domain.usecase.GetCurrencyHistoryUseCase
import com.practicum.golddigger.domain.usecase.GetCurrencyHistoryUseCaseImpl
import com.practicum.golddigger.domain.usecase.GetCurrencyRateUseCase
import com.practicum.golddigger.domain.usecase.GetCurrencyRateUseCaseImpl
import com.practicum.golddigger.domain.usecase.GetPriceHistoryUseCase
import com.practicum.golddigger.domain.usecase.GetPriceHistoryUseCaseImpl
import com.practicum.golddigger.domain.usecase.ImportBackupUseCase
import com.practicum.golddigger.domain.usecase.ImportBackupUseCaseImpl
import com.practicum.golddigger.domain.usecase.ObserveCurrencyBalanceUseCase
import com.practicum.golddigger.domain.usecase.ObserveCurrencyBalanceUseCaseImpl
import com.practicum.golddigger.domain.usecase.ObserveHoldingsUseCase
import com.practicum.golddigger.domain.usecase.ObserveHoldingsUseCaseImpl
import com.practicum.golddigger.domain.usecase.ObservePortfolioUseCase
import com.practicum.golddigger.domain.usecase.ObservePortfolioUseCaseImpl
import com.practicum.golddigger.domain.usecase.ObserveValuationRateUseCase
import com.practicum.golddigger.domain.usecase.ObserveValuationRateUseCaseImpl
import com.practicum.golddigger.domain.usecase.PrepareImportUseCase
import com.practicum.golddigger.domain.usecase.PrepareImportUseCaseImpl
import com.practicum.golddigger.domain.usecase.RefreshMarketRateUseCase
import com.practicum.golddigger.domain.usecase.RefreshMarketRateUseCaseImpl
import com.practicum.golddigger.domain.usecase.RestorePurchaseUseCase
import com.practicum.golddigger.domain.usecase.RestorePurchaseUseCaseImpl
import com.practicum.golddigger.domain.usecase.SaveBankRateUseCase
import com.practicum.golddigger.domain.usecase.SaveBankRateUseCaseImpl
import com.practicum.golddigger.domain.usecase.SaveCurrencyBalanceUseCase
import com.practicum.golddigger.domain.usecase.SaveCurrencyBalanceUseCaseImpl
import com.practicum.golddigger.domain.usecase.UpdatePurchaseUseCase
import com.practicum.golddigger.domain.usecase.UpdatePurchaseUseCaseImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class UseCaseModule {

    @Binds
    abstract fun bindObservePortfolio(impl: ObservePortfolioUseCaseImpl): ObservePortfolioUseCase

    @Binds
    abstract fun bindObserveValuationRate(impl: ObserveValuationRateUseCaseImpl): ObserveValuationRateUseCase

    @Binds
    abstract fun bindAddPurchase(impl: AddPurchaseUseCaseImpl): AddPurchaseUseCase

    @Binds
    abstract fun bindDeletePurchase(impl: DeletePurchaseUseCaseImpl): DeletePurchaseUseCase

    @Binds
    abstract fun bindUpdatePurchase(impl: UpdatePurchaseUseCaseImpl): UpdatePurchaseUseCase

    @Binds
    abstract fun bindRestorePurchase(impl: RestorePurchaseUseCaseImpl): RestorePurchaseUseCase

    @Binds
    abstract fun bindSaveBankRate(impl: SaveBankRateUseCaseImpl): SaveBankRateUseCase

    @Binds
    abstract fun bindRefreshMarketRate(impl: RefreshMarketRateUseCaseImpl): RefreshMarketRateUseCase

    @Binds
    abstract fun bindGetPriceHistory(impl: GetPriceHistoryUseCaseImpl): GetPriceHistoryUseCase

    @Binds
    abstract fun bindExportBackup(impl: ExportBackupUseCaseImpl): ExportBackupUseCase

    @Binds
    abstract fun bindPrepareImport(impl: PrepareImportUseCaseImpl): PrepareImportUseCase

    @Binds
    abstract fun bindImportBackup(impl: ImportBackupUseCaseImpl): ImportBackupUseCase

    @Binds
    abstract fun bindObserveHoldings(impl: ObserveHoldingsUseCaseImpl): ObserveHoldingsUseCase

    @Binds
    abstract fun bindGetCurrencyRate(impl: GetCurrencyRateUseCaseImpl): GetCurrencyRateUseCase

    @Binds
    abstract fun bindGetCurrencyHistory(impl: GetCurrencyHistoryUseCaseImpl): GetCurrencyHistoryUseCase

    @Binds
    abstract fun bindObserveCurrencyBalance(impl: ObserveCurrencyBalanceUseCaseImpl): ObserveCurrencyBalanceUseCase

    @Binds
    abstract fun bindSaveCurrencyBalance(impl: SaveCurrencyBalanceUseCaseImpl): SaveCurrencyBalanceUseCase
}
