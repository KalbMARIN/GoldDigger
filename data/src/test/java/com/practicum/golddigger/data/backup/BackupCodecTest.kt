package com.practicum.golddigger.data.backup

import com.practicum.golddigger.data.mapper.toDomain
import com.practicum.golddigger.data.mapper.toEntity
import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BackupCodecTest {

    private val backup = Backup(
        exportedAt = LocalDate.of(2026, 12, 12),
        purchases = listOf(
            Purchase(metal = MetalType.GOLD, weightGrams = BigDecimal("10.5"), pricePerGram = BigDecimal("245.55"), date = LocalDate.of(2026, 3, 1)),
            Purchase(metal = MetalType.SILVER, weightGrams = BigDecimal("31.1035"), pricePerGram = BigDecimal("0.1"), date = LocalDate.of(2025, 1, 31), note = "coin"),
            Purchase(metal = MetalType.PLATINUM, weightGrams = BigDecimal("1"), pricePerGram = BigDecimal("190"), date = LocalDate.of(2024, 2, 29)),
        ),
    )

    private fun decodeSuccess(text: String): Backup = (BackupCodec.decode(text) as Outcome.Success<Backup>).value

    private fun Purchase.plain() = listOf(metal, weightGrams.toPlainString(), pricePerGram.toPlainString(), date, note)

    @Test
    fun `decoding an encoded backup gives the same backup`() {
        assertEquals(backup, decodeSuccess(BackupCodec.encode(backup)))
    }

    @Test
    fun `numbers read from the database survive a round trip digit for digit`() {
        val fromDatabase = backup.purchases.map { it.toEntity().toDomain().copy(id = 0) }

        val restored = decodeSuccess(BackupCodec.encode(backup.copy(purchases = fromDatabase))).purchases

        assertEquals(fromDatabase.map { it.plain() }, restored.map { it.plain() })
        assertEquals(fromDatabase.map { it.toEntity() }, restored.map { it.toEntity() })
    }

    @Test
    fun `encoded text has the version and numbers as strings`() {
        val text = BackupCodec.encode(backup)

        assertTrue(text, text.contains("\"formatVersion\": 2"))
        assertTrue(text, text.contains("\"exportedAt\": \"2026-12-12\""))
        assertTrue(text, text.contains("\"weightGrams\": \"10.5\""))
        assertTrue(text, text.contains("\"pricePerGram\": \"245.55\""))
        assertTrue(text, text.contains("\"metal\": \"SILVER\""))
        assertTrue(text, text.contains("\"date\": \"2025-01-31\""))
    }

    @Test
    fun `blank text is an empty backup`() {
        assertEquals(Outcome.Failure(DomainError.EmptyBackup), BackupCodec.decode(""))
        assertEquals(Outcome.Failure(DomainError.EmptyBackup), BackupCodec.decode("  \n"))
    }

    @Test
    fun `text that is not json is not a backup`() {
        assertEquals(Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode("hello"))
        assertEquals(Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode("{\"formatVersion\": 1, \"purchases\": ["))
    }

    @Test
    fun `json from somewhere else is not a backup`() {
        assertEquals(Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode("{}"))
        assertEquals(Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode("[1, 2]"))
        assertEquals(Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode("{\"name\": \"report\", \"items\": []}"))
        assertEquals(Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode("{\"formatVersion\": \"one\"}"))
    }

    @Test
    fun `a newer format version is reported as unsupported`() {
        val text = """{"formatVersion": 3, "exportedAt": "2027-01-01", "purchases": []}"""

        assertEquals(Outcome.Failure(DomainError.UnsupportedBackupVersion), BackupCodec.decode(text))
    }

    @Test
    fun `unknown fields are ignored`() {
        val text = """
            {"formatVersion": 1, "exportedAt": "2026-12-12", "app": "x",
             "purchases": [{"metal": "GOLD", "weightGrams": "2", "pricePerGram": "300", "date": "2026-01-05", "currency": "BYN"}]}
        """.trimIndent()

        val purchase = decodeSuccess(text).purchases.single()
        assertEquals(listOf(MetalType.GOLD, "2", "300", LocalDate.of(2026, 1, 5), ""), purchase.plain())
    }

    @Test
    fun `a backup with no purchases decodes`() {
        val text = """{"formatVersion": 1, "exportedAt": "2026-12-12", "purchases": []}"""

        assertEquals(Backup(LocalDate.of(2026, 12, 12), emptyList()), decodeSuccess(text))
    }

    @Test
    fun `a purchase with bad values makes the whole file invalid`() {
        fun withPurchase(json: String) = """{"formatVersion": 1, "exportedAt": "2026-12-12", "purchases": [$json]}"""
        val bad = listOf(
            """{"metal": "COPPER", "weightGrams": "1", "pricePerGram": "1", "date": "2026-01-01"}""",
            """{"metal": "GOLD", "weightGrams": "-1", "pricePerGram": "1", "date": "2026-01-01"}""",
            """{"metal": "GOLD", "weightGrams": "1", "pricePerGram": "0", "date": "2026-01-01"}""",
            """{"metal": "GOLD", "weightGrams": "abc", "pricePerGram": "1", "date": "2026-01-01"}""",
            """{"metal": "GOLD", "weightGrams": "1", "pricePerGram": "1", "date": "01.01.2026"}""",
            """{"metal": "GOLD", "weightGrams": "1", "pricePerGram": "1"}""",
        )

        bad.forEach { json ->
            assertEquals(json, Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode(withPurchase(json)))
        }
    }

    private val balances = mapOf(
        CurrencyCode.USD to BigDecimal("500"),
        CurrencyCode.EUR to BigDecimal("0.123456789012345678901"),
        CurrencyCode.CNY to BigDecimal("2500"),
    )

    private fun v2(balances: String, purchases: String = "") =
        """{"formatVersion": 2, "exportedAt": "2026-12-16", "purchases": [$purchases], "currencyBalances": [$balances]}"""

    @Test
    fun `currency balances survive a round trip digit for digit`() {
        val withBalances = backup.copy(currencyBalances = balances)

        assertEquals(withBalances, decodeSuccess(BackupCodec.encode(withBalances)))
    }

    @Test
    fun `balances are written as currency and amount strings`() {
        val text = BackupCodec.encode(backup.copy(currencyBalances = mapOf(CurrencyCode.USD to BigDecimal("1E+3"))))

        assertTrue(text, text.contains("\"currency\": \"USD\""))
        assertTrue(text, text.contains("\"amount\": \"1000\""))
    }

    @Test
    fun `a backup without balances writes an empty list`() {
        assertTrue(BackupCodec.encode(backup).contains("\"currencyBalances\": ["))
    }

    @Test
    fun `a version 1 file has no balances`() {
        val text = """{"formatVersion": 1, "exportedAt": "2026-12-12",
            "purchases": [{"metal": "GOLD", "weightGrams": "2", "pricePerGram": "300", "date": "2026-01-05"}]}"""

        val decoded = decodeSuccess(text)

        assertEquals(1, decoded.purchases.size)
        assertEquals(emptyMap<CurrencyCode, BigDecimal>(), decoded.currencyBalances)
    }

    @Test
    fun `a version 2 file with only balances decodes`() {
        val decoded = decodeSuccess(v2("""{"currency": "USD", "amount": "500"}"""))

        assertEquals(emptyList<Purchase>(), decoded.purchases)
        assertEquals(mapOf(CurrencyCode.USD to BigDecimal("500")), decoded.currencyBalances)
    }

    @Test
    fun `a zero balance is the same as no balance`() {
        val decoded = decodeSuccess(v2("""{"currency": "USD", "amount": "0"}, {"currency": "EUR", "amount": "10"}"""))

        assertEquals(mapOf(CurrencyCode.EUR to BigDecimal("10")), decoded.currencyBalances)
    }

    @Test
    fun `a balance with bad values makes the whole file invalid`() {
        val bad = listOf(
            """{"currency": "GBP", "amount": "1"}""",
            """{"currency": "USD", "amount": "-1"}""",
            """{"currency": "USD", "amount": "abc"}""",
            """{"currency": "USD"}""",
            """{"currency": "USD", "amount": "1"}, {"currency": "USD", "amount": "2"}""",
        )

        bad.forEach { json ->
            assertEquals(json, Outcome.Failure(DomainError.InvalidBackup), BackupCodec.decode(v2(json)))
        }
    }
}
