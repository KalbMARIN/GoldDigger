package com.practicum.golddigger.presentation.navigation

import androidx.lifecycle.SavedStateHandle
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import kotlinx.serialization.Serializable

/** Start screen with every asset the user can open. */
@Serializable
data object Dashboard

/** Purchases of precious metals, opened on [metal]. */
@Serializable
data class Metals(val metal: MetalType)

/** Currency balance and its NBRB rate, opened on [currency]. */
@Serializable
data class Currency(val currency: CurrencyCode)

// Navigation keeps every route property in the destination's SavedStateHandle under the
// property's name. Reading it directly instead of toRoute() keeps view models testable on
// the JVM, where toRoute() needs a real Bundle; the navigation UI test covers the real wiring.

fun SavedStateHandle.metalsRoute(): Metals = Metals(metal = checkNotNull(get<MetalType>("metal")))

fun SavedStateHandle.currencyRoute(): Currency = Currency(currency = checkNotNull(get<CurrencyCode>("currency")))
