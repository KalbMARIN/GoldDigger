package com.practicum.golddigger.presentation.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.model.ImportPrompt

@Composable
fun ImportBackupDialog(
    prompt: ImportPrompt,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import)) },
        text = { Text(stringResource(R.string.backup_import_summary, prompt.total, prompt.newCount)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.backup_import_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
