package com.practicum.golddigger.domain.result

sealed interface DomainError {
    data object Network : DomainError
    data object Server : DomainError
    data object NoData : DomainError
    data object Storage : DomainError
    data object InvalidInput : DomainError
    data object Unknown : DomainError
    data object InvalidBackup : DomainError
    data object EmptyBackup : DomainError
    data object UnsupportedBackupVersion : DomainError
    data object UnreadableBackup : DomainError
}
