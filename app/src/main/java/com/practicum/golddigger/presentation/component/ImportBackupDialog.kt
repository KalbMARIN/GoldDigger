package com.practicum.golddigger.presentation.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.ImportPrompt

@Composable
fun ImportBackupDialog(
    prompt: ImportPrompt,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val formats = rememberNumberFormats()
    val purchases = when {
        prompt.newCount > 0 -> stringResource(R.string.backup_import_summary, prompt.total, prompt.newCount)
        prompt.total > 0 -> stringResource(R.string.backup_import_no_new_purchases, prompt.total)
        else -> stringResource(R.string.backup_import_no_purchases)
    }
    val balances = prompt.balances.entries.joinToString { (currency, amount) ->
        "${formats.money(amount)} ${currency.name}"
    }
    val text = if (prompt.balances.isEmpty()) {
        purchases
    } else {
        purchases + "\n\n" + stringResource(R.string.backup_import_balances, balances)
    }
    val confirm = if (prompt.newCount > 0) R.string.backup_import_confirm else R.string.backup_import_confirm_balances
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import)) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
