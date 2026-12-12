package com.practicum.golddigger.presentation.format

import java.time.LocalDate

/** Default name offered in the save dialog, e.g. golddigger-backup-2026-12-12.json. */
fun backupFileName(date: LocalDate): String = "golddigger-backup-$date.json"
