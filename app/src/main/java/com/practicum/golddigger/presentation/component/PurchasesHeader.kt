package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.theme.ui.Gray300
import com.practicum.golddigger.presentation.theme.ui.Gray500

@Composable
fun PurchasesHeader(
    isGraphView: Boolean,
    onViewChange: (Boolean) -> Unit,
    onAddClick: () -> Unit
) {
    val borderBrush = Brush.linearGradient(
        colors = listOf(Gray500, Gray300),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = "Purchases",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        // Общий контейнер-пилюля для кнопок
        Row(
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(24.dp)
                )
                .border(
                    width = 1.dp,
                    brush = borderBrush,
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(4.dp), // Внутренний зазор, чтобы активный кружок не прилипал к границам
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp) // Фиксированный зазор между кнопками
        ) {
            // 1. Кнопка списка
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (!isGraphView) MaterialTheme.colorScheme.surfaceTint else Color.Transparent
                    )
                    .clickable { onViewChange(false) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_view_list),
                    contentDescription = "List View",
                    tint = if (!isGraphView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(18.dp)
                )
            }

            // 2. Кнопка графика
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (isGraphView) MaterialTheme.colorScheme.surfaceTint else Color.Transparent
                    )
                    .clickable { onViewChange(true) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_view_graph),
                    contentDescription = "Graph View",
                    tint = if (isGraphView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }


        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            modifier = Modifier
                .height(40.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary, // Твой фирменный золотой/желтый цвет
                    shape = RoundedCornerShape(20.dp) // Овальная форма "пилюли"
                )
                .clickable { onAddClick() }
                .padding(start = 12.dp, end = 8.dp), // Внутренние отступы по бокам
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp) // Зазор между текстом и плюсом
        ) {
            Text(
                text = "Add",
                color = Color.Black, // Текст строго черный для высокого контраста
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_add),
                contentDescription = "Add Item",
                tint = Color.Black,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}