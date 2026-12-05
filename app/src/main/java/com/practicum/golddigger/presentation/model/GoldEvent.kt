package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.domain.result.DomainError

sealed interface GoldEvent {
    data class ShowError(val error: DomainError) : GoldEvent
}
