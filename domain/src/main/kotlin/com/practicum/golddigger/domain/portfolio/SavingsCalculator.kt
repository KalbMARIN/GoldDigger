package com.practicum.golddigger.domain.portfolio

import com.practicum.golddigger.domain.currency.CurrencyMath
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Portfolio
import java.math.BigDecimal

data class CurrencyHolding(
    val currency: CurrencyCode,
    val balance: BigDecimal?,
    val rate: BigDecimal?,
) {
    val worth: BigDecimal? get() = if (balance != null && rate != null) CurrencyMath.worth(balance, rate) else null
}

/**
 * Sum of everything the user holds in BYN. Assets whose rate is unknown are left out of [amount]
 * and listed, so a partial sum is never shown as the whole one. [amount] is null when there are
 * assets but none of them can be valued.
 */
data class SavingsTotal(
    val amount: BigDecimal?,
    val missingMetals: List<MetalType>,
    val missingCurrencies: List<CurrencyCode>,
) {
    val isPartial: Boolean get() = amount != null && (missingMetals.isNotEmpty() || missingCurrencies.isNotEmpty())
}

object SavingsCalculator {

    fun total(metals: List<Portfolio>, currencies: List<CurrencyHolding>): SavingsTotal {
        val heldMetals = metals.filter { it.summary.totalWeight.signum() > 0 }
        val heldCurrencies = currencies.filter { it.balance != null }
        val known = heldMetals.mapNotNull { it.summary.valuation?.currentWorth } +
            heldCurrencies.mapNotNull { it.worth }
        val missingMetals = heldMetals.filter { it.summary.valuation == null }.map { it.metal }
        val missingCurrencies = heldCurrencies.filter { it.worth == null }.map { it.currency }
        val amount = when {
            known.isNotEmpty() -> known.fold(BigDecimal.ZERO, BigDecimal::add)
            missingMetals.isEmpty() && missingCurrencies.isEmpty() -> BigDecimal.ZERO
            else -> null
        }
        return SavingsTotal(amount, missingMetals, missingCurrencies)
    }
}
