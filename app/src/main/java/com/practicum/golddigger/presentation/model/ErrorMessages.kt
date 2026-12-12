package com.practicum.golddigger.presentation.model

import androidx.annotation.StringRes
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.result.DomainError

@StringRes
fun DomainError.messageRes(): Int = when (this) {
    DomainError.Network -> R.string.error_network
    DomainError.Server -> R.string.error_server
    DomainError.NoData -> R.string.error_no_data
    DomainError.Storage -> R.string.error_storage
    DomainError.InvalidInput -> R.string.error_invalid_input
    DomainError.Unknown -> R.string.error_unknown
    DomainError.InvalidBackup -> R.string.error_invalid_backup
    DomainError.EmptyBackup -> R.string.error_empty_backup
    DomainError.UnsupportedBackupVersion -> R.string.error_unsupported_backup_version
    DomainError.UnreadableBackup -> R.string.error_unreadable_backup
}
