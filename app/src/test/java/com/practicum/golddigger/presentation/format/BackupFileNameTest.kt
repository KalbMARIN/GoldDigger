package com.practicum.golddigger.presentation.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BackupFileNameTest {

    @Test
    fun `file name carries the iso date`() {
        assertEquals("golddigger-backup-2026-12-12.json", backupFileName(LocalDate.of(2026, 12, 12)))
        assertEquals("golddigger-backup-2027-01-05.json", backupFileName(LocalDate.of(2027, 1, 5)))
    }
}
