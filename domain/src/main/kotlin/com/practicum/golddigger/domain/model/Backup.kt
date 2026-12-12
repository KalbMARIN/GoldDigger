package com.practicum.golddigger.domain.model

import java.time.LocalDate

data class Backup(
    val exportedAt: LocalDate,
    val purchases: List<Purchase>,
)

/** Where a backup file lives, as an opaque string (a content URI on Android). */
@JvmInline
value class BackupLocation(val value: String)
