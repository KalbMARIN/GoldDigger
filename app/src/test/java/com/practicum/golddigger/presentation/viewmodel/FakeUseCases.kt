package com.practicum.golddigger.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle

import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.model.HistoryPeriod
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import com.practicum.golddigger.domain.model.PriceHistory
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.model.RateQuotes
import com.practicum.golddigger.domain.portfolio.Holding
import com.practicum.golddigger.domain.portfolio.PortfolioCalculator
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import com.practicum.golddigger.domain.usecase.AddPurchaseUseCase
import com.practicum.golddigger.domain.usecase.BalanceImport
import com.practicum.golddigger.domain.usecase.DeletePurchaseUseCase
import com.practicum.golddigger.domain.usecase.ExportBackupUseCase
import com.practicum.golddigger.domain.usecase.GetPriceHistoryUseCase
import com.practicum.golddigger.domain.usecase.ImportBackupUseCase
import com.practicum.golddigger.domain.usecase.ImportPreview
import com.practicum.golddigger.domain.usecase.ImportResult
import com.practicum.golddigger.domain.usecase.ObservePortfolioUseCase
import com.practicum.golddigger.domain.usecase.PrepareImportUseCase
import com.practicum.golddigger.domain.usecase.RefreshMarketRateUseCase
import com.practicum.golddigger.domain.usecase.RestorePurchaseUseCase
import com.practicum.golddigger.domain.usecase.SaveBankRateUseCase
import com.practicum.golddigger.domain.usecase.UpdatePurchaseUseCase
import com.practicum.golddigger.presentation.chart.ChartModelBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

val TODAY: LocalDate = LocalDate.of(2026, 12, 4)

val fixedClock: Clock = Clock.fixed(TODAY.atTime(10, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

class FakePortfolioSource {

    val purchases: Map<MetalType, MutableStateFlow<List<Purchase>>> =
        MetalType.entries.associateWith { MutableStateFlow(emptyList()) }

    val quotes: Map<MetalType, MutableStateFlow<RateQuotes>> =
        MetalType.entries.associateWith { MutableStateFlow(RateQuotes(bankBuyback = null, nbrb = null)) }

    var purchasesLoadDelayMillis = 0L
    var purchaseSubscriptions = 0
        private set

    fun observePurchases(): Flow<List<Purchase>> = flow {
        purchaseSubscriptions++
        if (purchasesLoadDelayMillis > 0) delay(purchasesLoadDelayMillis)
        emitAll(combine(purchases.values) { lists -> lists.flatMap { it } })
    }

    fun setBankRate(metal: MetalType, rate: BigDecimal?) {
        quotes.getValue(metal).update { it.copy(bankBuyback = rate) }
    }

    fun setNbrbRate(metal: MetalType, rate: BigDecimal?) {
        quotes.getValue(metal).update { it.copy(nbrb = rate) }
    }
}

class FakeObservePortfolio(private val source: FakePortfolioSource) : ObservePortfolioUseCase {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun invoke(metal: Flow<MetalType>): Flow<Portfolio> {
        val quotesOfMetal = metal.flatMapLatest { selected ->
            source.quotes.getValue(selected).map { selected to it }
        }
        return combine(source.observePurchases(), quotesOfMetal) { all, (selected, quotes) ->
            val newestFirst = all.filter { it.metal == selected }.sortedByDescending { it.date }
            Portfolio(
                metal = selected,
                purchases = newestFirst,
                quotes = quotes,
                summary = PortfolioCalculator.summarize(
                    holdings = newestFirst.map { Holding(it.weightGrams, it.pricePerGram) },
                    bankBuyback = quotes.bankBuyback,
                    nbrb = quotes.nbrb,
                ),
            )
        }
    }
}

class FakeRefreshMarketRate(
    private val source: FakePortfolioSource,
    private val hold: Boolean,
) : RefreshMarketRateUseCase {

    val calls = mutableListOf<RefreshCall>()
    var failure: DomainError? = null
    var failOnCancel = false

    override suspend fun invoke(metal: MetalType): Outcome<Unit> {
        val call = RefreshCall(metal, source)
        calls += call
        if (!hold) return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
        try {
            return call.response.await()
        } catch (e: CancellationException) {
            call.cancelled = true
            if (failOnCancel) return Outcome.Failure(DomainError.Network)
            throw e
        }
    }
}

class RefreshCall(
    val metal: MetalType,
    private val source: FakePortfolioSource,
) {
    val response = CompletableDeferred<Outcome<Unit>>()
    var cancelled = false

    fun respond(rate: String) {
        if (!cancelled) source.setNbrbRate(metal, BigDecimal(rate))
        response.complete(Outcome.Success(Unit))
    }

    fun fail(error: DomainError) {
        response.complete(Outcome.Failure(error))
    }
}

class FakeGetPriceHistory(private val hold: Boolean) : GetPriceHistoryUseCase {

    var failure: DomainError? = null

    val calls = mutableListOf<HistoryCall>()

    override suspend fun invoke(
        metal: MetalType,
        period: HistoryPeriod,
        firstPurchaseDate: LocalDate?,
    ): Outcome<PriceHistory> {
        val call = HistoryCall(metal, period, firstPurchaseDate)
        calls += call
        if (!hold) return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(emptyHistory())
        try {
            return call.response.await()
        } catch (e: CancellationException) {
            call.cancelled = true
            throw e
        }
    }
}

fun emptyHistory() = PriceHistory(TODAY.minusMonths(1), TODAY, emptyList())

class HistoryCall(
    val metal: MetalType,
    val period: HistoryPeriod,
    val firstPurchaseDate: LocalDate?,
) {
    val response = CompletableDeferred<Outcome<PriceHistory>>()
    var cancelled = false

    fun respond(vararg prices: String) {
        val points = prices.mapIndexed { index, price ->
            PricePoint(TODAY.minusDays((prices.size - 1 - index).toLong()), BigDecimal(price))
        }
        response.complete(Outcome.Success(PriceHistory(TODAY.minusMonths(1), TODAY, points)))
    }

    fun fail(error: DomainError) {
        response.complete(Outcome.Failure(error))
    }
}

data class AddedPurchase(
    val metal: MetalType,
    val weightGrams: BigDecimal,
    val pricePerGram: BigDecimal,
    val date: LocalDate,
)

class FakeAddPurchase(private val source: FakePortfolioSource) : AddPurchaseUseCase {

    val added = mutableListOf<AddedPurchase>()
    var gate: CompletableDeferred<Unit>? = null
    var failure: DomainError? = null

    override suspend fun invoke(
        metal: MetalType,
        weightGrams: BigDecimal,
        pricePerGram: BigDecimal,
        date: LocalDate,
    ): Outcome<Unit> {
        gate?.await()
        failure?.let { return Outcome.Failure(it) }
        added += AddedPurchase(metal, weightGrams, pricePerGram, date)
        source.purchases.getValue(metal).update {
            it + Purchase(
                id = it.size + 1,
                metal = metal,
                weightGrams = weightGrams,
                pricePerGram = pricePerGram,
                date = date,
            )
        }
        return Outcome.Success(Unit)
    }
}

class FakeDeletePurchase(private val source: FakePortfolioSource) : DeletePurchaseUseCase {

    val deleted = mutableListOf<Purchase>()
    var gate: CompletableDeferred<Unit>? = null
    var failure: DomainError? = null

    override suspend fun invoke(purchase: Purchase): Outcome<Unit> {
        gate?.await()
        failure?.let { return Outcome.Failure(it) }
        deleted += purchase
        source.purchases.getValue(purchase.metal).update { it - purchase }
        return Outcome.Success(Unit)
    }
}

class FakeUpdatePurchase(private val source: FakePortfolioSource) : UpdatePurchaseUseCase {

    val updated = mutableListOf<Purchase>()
    var failure: DomainError? = null

    override suspend fun invoke(purchase: Purchase): Outcome<Unit> {
        failure?.let { return Outcome.Failure(it) }
        updated += purchase
        source.purchases.getValue(purchase.metal).update { list ->
            list.map { if (it.id == purchase.id) purchase else it }
        }
        return Outcome.Success(Unit)
    }
}

class FakeRestorePurchase(private val source: FakePortfolioSource) : RestorePurchaseUseCase {

    val restored = mutableListOf<Purchase>()
    var failure: DomainError? = null

    override suspend fun invoke(purchase: Purchase): Outcome<Unit> {
        failure?.let { return Outcome.Failure(it) }
        restored += purchase
        source.purchases.getValue(purchase.metal).update { it + purchase }
        return Outcome.Success(Unit)
    }
}

class FakeSaveBankRate(private val source: FakePortfolioSource) : SaveBankRateUseCase {

    val saved = mutableListOf<Pair<MetalType, BigDecimal?>>()
    var failure: DomainError? = null

    override suspend fun invoke(metal: MetalType, rate: BigDecimal?): Outcome<Unit> {
        failure?.let { return Outcome.Failure(it) }
        saved += metal to rate
        source.setBankRate(metal, rate)
        return Outcome.Success(Unit)
    }
}

class FakeExportBackup : ExportBackupUseCase {

    val targets = mutableListOf<BackupLocation>()
    var result: Outcome<Int> = Outcome.Success(0)

    override suspend fun invoke(target: BackupLocation): Outcome<Int> {
        targets += target
        return result
    }
}

class FakePrepareImport : PrepareImportUseCase {

    val sources = mutableListOf<BackupLocation>()
    var result: Outcome<ImportPreview> = Outcome.Success(ImportPreview(emptyList(), newCount = 0))

    override suspend fun invoke(source: BackupLocation): Outcome<ImportPreview> {
        sources += source
        return result
    }
}

class FakeImportBackup : ImportBackupUseCase {

    val previews = mutableListOf<ImportPreview>()
    var result: Outcome<ImportResult>? = null

    override suspend fun invoke(preview: ImportPreview): Outcome<ImportResult> {
        previews += preview
        val balances = if (preview.currencyBalances.isEmpty()) BalanceImport.NOT_IN_FILE else BalanceImport.RESTORED
        return result ?: Outcome.Success(ImportResult(preview.newCount, balances))
    }
}

class MutableClock(var instant: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(instant, zone)

    override fun instant(): Instant = instant
}

class FakeUseCases(
    holdRequests: Boolean = false,
    private val clock: Clock = fixedClock,
    private val chartDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
) {

    val source = FakePortfolioSource()
    val observePortfolio = FakeObservePortfolio(source)
    val refreshMarketRate = FakeRefreshMarketRate(source, holdRequests)
    val getPriceHistory = FakeGetPriceHistory(holdRequests)
    val addPurchase = FakeAddPurchase(source)
    val deletePurchase = FakeDeletePurchase(source)
    val updatePurchase = FakeUpdatePurchase(source)
    val restorePurchase = FakeRestorePurchase(source)
    val saveBankRate = FakeSaveBankRate(source)
    val exportBackup = FakeExportBackup()
    val prepareImport = FakePrepareImport()
    val importBackup = FakeImportBackup()

    fun createViewModel(
        savedStateHandle: SavedStateHandle = metalsHandle(MetalType.GOLD),
    ) = GoldViewModel(
        observePortfolio = observePortfolio,
        refreshMarketRate = refreshMarketRate,
        getPriceHistory = getPriceHistory,
        addPurchase = addPurchase,
        deletePurchase = deletePurchase,
        updatePurchase = updatePurchase,
        restorePurchase = restorePurchase,
        saveBankRate = saveBankRate,
        exportBackup = exportBackup,
        prepareImport = prepareImport,
        importBackup = importBackup,
        clock = clock,
        chartModelBuilder = ChartModelBuilder(),
        chartDispatcher = chartDispatcher,
        savedStateHandle = savedStateHandle,
    )
}

/** Arguments the navigation library puts into the handle for a Metals route. */
fun metalsHandle(metal: MetalType) = SavedStateHandle(mapOf("metal" to metal))
