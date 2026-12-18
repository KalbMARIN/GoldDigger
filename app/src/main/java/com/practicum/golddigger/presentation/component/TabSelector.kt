package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.practicum.golddigger.presentation.theme.ui.gradientBorder

@Composable
fun <T> TabSelector(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * A small selector as wide as its tabs, for a header row, sized like the list and chart toggle
     * of the purchases: 32 dp round tabs, 8 dp apart. The regular one fills the width.
     */
    compact: Boolean = false,
    /** What TalkBack reads for a tab whose label is an abbreviation; the label when null. */
    description: (@Composable (T) -> String)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (compact) 24.dp else 28.dp)
    Row(
        modifier = modifier
            .then(if (compact) Modifier else Modifier.fillMaxWidth())
            .background(colors.surfaceVariant, shape)
            .gradientBorder(shape, colors)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val spoken = description?.invoke(option)
            Box(
                modifier = Modifier
                    .then(if (compact) Modifier.widthIn(min = 32.dp) else Modifier.weight(1f))
                    .then(if (compact) Modifier.height(32.dp) else Modifier.heightIn(min = 48.dp))
                    .clip(if (compact) CircleShape else RoundedCornerShape(24.dp))
                    .background(if (isSelected) colors.secondaryContainer else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(option) })
                    .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
                    .padding(horizontal = if (compact) 10.dp else 4.dp, vertical = if (compact) 0.dp else 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val textStyle = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge
                Text(
                    text = label(option),
                    color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                    style = textStyle,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = textStyle.fontSize),
                )
            }
        }
    }
}
