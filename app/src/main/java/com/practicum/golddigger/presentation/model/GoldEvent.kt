package com.practicum.golddigger.presentation.model

import com.practicum.golddigger.domain.model.Purchase
import com.practicum.golddigger.domain.result.DomainError

sealed interface GoldEvent {
    data class ShowError(val error: DomainError) : GoldEvent
    data class PurchaseDeleted(val purchase: Purchase) : GoldEvent
}
