package com.practicum.golddigger.domain.usecase

import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.repository.PurchaseRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

interface AddPurchaseUseCase {
    suspend operator fun invoke(
        metal: MetalType,
        weightGrams: BigDecimal,
        pricePerGram: BigDecimal,
        date: LocalDate,
    ): Outcome<Unit>
}

class AddPurchaseUseCaseImpl @Inject constructor(
    private val purchases: PurchaseRepository,
    private val clock: Clock,
) : AddPurchaseUseCase {

    override suspend fun invoke(
        metal: MetalType,
        weightGrams: BigDecimal,
        pricePerGram: BigDecimal,
        date: LocalDate,
    ): Outcome<Unit> {
        if (weightGrams.signum() <= 0 || pricePerGram.signum() <= 0 || date.isAfter(LocalDate.now(clock))) {
            return Outcome.Failure(DomainError.InvalidInput)
        }
        return purchases.addPurchase(
            Purchase(metal = metal, weightGrams = weightGrams, pricePerGram = pricePerGram, date = date),
        )
    }
}
