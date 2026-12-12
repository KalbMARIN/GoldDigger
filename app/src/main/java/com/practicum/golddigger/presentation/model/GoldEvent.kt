package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.domain.result.DomainError

sealed interface GoldEvent {
    data class ShowError(val error: DomainError) : GoldEvent
    data class BackupExported(val count: Int) : GoldEvent
    data class BackupImported(val count: Int) : GoldEvent
    data class NothingToImport(val total: Int) : GoldEvent
}
