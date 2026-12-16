package com.practicum.golddigger.presentation.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.presentation.model.labelRes

@Composable
fun MetalSelector(
    selectedMetal: MetalType,
    onMetalSelected: (MetalType) -> Unit,
    modifier: Modifier = Modifier,
) {
    TabSelector(
        options = MetalType.entries,
        selected = selectedMetal,
        label = { stringResource(it.labelRes()) },
        onSelect = onMetalSelected,
        modifier = modifier,
    )
}
