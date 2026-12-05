package com.practicum.golddigger.presentation.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.GoldDiggerState

@Composable
fun DeleteConfirmationDialog(
    state: GoldDiggerState,
    onAction: (GoldAction) -> Unit
) {
    if (state.isDeleteDialogVisible) {
        AlertDialog(
            onDismissRequest = { onAction(GoldAction.HideDeleteDialog) },
            title = {
                Text(text = "Удалить запись?")
            },
            text = {
                Text(
                    text = "Вы уверены, что хотите удалить эту покупку? Это действие нельзя отменить."
                )
            },
            confirmButton = {
                TextButton(onClick = { onAction(GoldAction.ConfirmDelete) }) {
                    Text(
                        text = "УДАЛИТЬ",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(GoldAction.HideDeleteDialog) }) {
                    Text(text = "ОТМЕНА")
                }
            }
        )
    }
}