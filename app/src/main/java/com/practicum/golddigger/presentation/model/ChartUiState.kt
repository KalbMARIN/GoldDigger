package com.practicum.golddigger.presentation.model

import androidx.compose.runtime.Immutable
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.presentation.chart.ChartModel

@Immutable
sealed interface ChartUiState {
    data object Loading : ChartUiState
    data object Empty : ChartUiState
    data class Error(val error: DomainError) : ChartUiState
    data class Ready(val model: ChartModel) : ChartUiState
}
