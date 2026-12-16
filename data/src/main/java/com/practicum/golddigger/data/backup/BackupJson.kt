package com.practicum.golddigger.data.backup

import kotlinx.serialization.Serializable

@Serializable
internal data class BackupJson(
    val formatVersion: Int,
    val exportedAt: String,
    val purchases: List<PurchaseJson>,
    val currencyBalances: List<CurrencyBalanceJson> = emptyList(),
)

/** Numbers are plain decimal strings so no digit is lost on the way through JSON. */
@Serializable
internal data class PurchaseJson(
    val metal: String,
    val weightGrams: String,
    val pricePerGram: String,
    val date: String,
    val note: String = "",
)

/** Added in format version 2. */
@Serializable
internal data class CurrencyBalanceJson(
    val currency: String,
    val amount: String,
)
