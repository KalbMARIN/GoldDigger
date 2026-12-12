package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.R
import com.practicum.golddigger.domain.result.DomainError
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorMessagesTest {

    @Test
    fun `each error has its own message`() {
        val messages = mapOf(
            DomainError.Network to R.string.error_network,
            DomainError.Server to R.string.error_server,
            DomainError.NoData to R.string.error_no_data,
            DomainError.Storage to R.string.error_storage,
            DomainError.InvalidInput to R.string.error_invalid_input,
            DomainError.Unknown to R.string.error_unknown,
            DomainError.InvalidBackup to R.string.error_invalid_backup,
            DomainError.EmptyBackup to R.string.error_empty_backup,
            DomainError.UnsupportedBackupVersion to R.string.error_unsupported_backup_version,
            DomainError.UnreadableBackup to R.string.error_unreadable_backup,
        )

        messages.forEach { (error, message) -> assertEquals(message, error.messageRes()) }
        assertEquals(messages.size, messages.values.toSet().size)
    }
}
