package com.practicum.golddigger.data.backup

import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

object BackupCodec {

    const val FORMAT_VERSION = 2

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encode(backup: Backup): String = json.encodeToString(
        BackupJson.serializer(),
        BackupJson(
            formatVersion = FORMAT_VERSION,
            exportedAt = backup.exportedAt.toString(),
            purchases = backup.purchases.map { it.toJson() },
            currencyBalances = backup.currencyBalances.map { (currency, amount) ->
                CurrencyBalanceJson(currency = currency.name, amount = amount.toPlainString())
            },
        ),
    )

    fun decode(text: String): Outcome<Backup> {
        if (text.isBlank()) return Outcome.Failure(DomainError.EmptyBackup)
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return Outcome.Failure(DomainError.InvalidBackup)

        val version = (root["formatVersion"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        return when {
            version == null || version < 1 -> Outcome.Failure(DomainError.InvalidBackup)
            version > FORMAT_VERSION -> Outcome.Failure(DomainError.UnsupportedBackupVersion)
            else -> parse(root)?.let { Outcome.Success(it) } ?: Outcome.Failure(DomainError.InvalidBackup)
        }
    }

    private fun parse(root: JsonObject): Backup? = try {
        val dto = json.decodeFromJsonElement(BackupJson.serializer(), root)
        Backup(
            exportedAt = LocalDate.parse(dto.exportedAt),
            purchases = dto.purchases.map { it.toDomain() ?: return null },
            currencyBalances = dto.currencyBalances.toDomain() ?: return null,
        )
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: DateTimeParseException) {
        null
    }

    private fun Purchase.toJson() = PurchaseJson(
        metal = metal.name,
        weightGrams = weightGrams.toPlainString(),
        pricePerGram = pricePerGram.toPlainString(),
        date = date.toString(),
        note = note,
    )

    private fun PurchaseJson.toDomain(): Purchase? {
        val metal = MetalType.entries.firstOrNull { it.name == metal } ?: return null
        val weight = weightGrams.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
        val price = pricePerGram.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
        return Purchase(metal = metal, weightGrams = weight, pricePerGram = price, date = LocalDate.parse(date), note = note)
    }

    /** Null when an entry is broken or a currency repeats; a zero amount means no balance. */
    private fun List<CurrencyBalanceJson>.toDomain(): Map<CurrencyCode, BigDecimal>? {
        val balances = mutableMapOf<CurrencyCode, BigDecimal>()
        val seen = mutableSetOf<CurrencyCode>()
        forEach { entry ->
            val currency = CurrencyCode.entries.firstOrNull { it.name == entry.currency } ?: return null
            val amount = entry.amount.toBigDecimalOrNull()?.takeIf { it.signum() >= 0 } ?: return null
            if (!seen.add(currency)) return null
            if (amount.signum() > 0) balances[currency] = amount
        }
        return balances
    }

    private fun String.toBigDecimalOrNull(): BigDecimal? = try {
        BigDecimal(trim())
    } catch (_: NumberFormatException) {
        null
    }
}
