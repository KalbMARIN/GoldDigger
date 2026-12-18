package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.presentation.format.rememberNumberFormats
import com.practicum.golddigger.presentation.model.AmountInput
import com.practicum.golddigger.presentation.model.BalanceSheetMode
import com.practicum.golddigger.presentation.model.isError
import com.practicum.golddigger.presentation.model.parseAmountInput
import com.practicum.golddigger.presentation.model.rateInputText
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BalanceSheet(
    currency: CurrencyCode,
    balance: BigDecimal?,
    /** Replace the whole amount, or add to it. */
    mode: BalanceSheetMode,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurfaceVariant) },
    ) {
        val adding = mode == BalanceSheetMode.ADD
        // Adding starts from an empty field; editing starts from the amount held.
        var text by rememberSaveable(currency, mode) { mutableStateOf(if (adding) "" else rateInputText(balance)) }
        val input = parseAmountInput(text)
        val invalid = input.isError
        // Adding nothing is no change.
        val canSave = !invalid && !(adding && input == AmountInput.Empty)
        val formats = rememberNumberFormats()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (adding) {
                    stringResource(R.string.currency_add_sheet_title, currency.name)
                } else {
                    stringResource(R.string.currency_balance_sheet_title, currency.name)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            CustomInputField(
                value = text,
                onValueChange = { text = it },
                label = stringResource(R.string.currency_balance_sheet_label, currency.name),
                isError = invalid,
                onDone = { if (canSave) onSave(text) },
            )
            Text(
                text = when {
                    !adding -> stringResource(R.string.currency_balance_sheet_hint)
                    balance != null -> stringResource(R.string.currency_add_sheet_hint, "${formats.money(balance)} ${currency.name}")
                    else -> stringResource(R.string.currency_add_sheet_hint_first)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { onSave(text) },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = stringResource(if (adding) R.string.add_purchase else R.string.save),
                    color = MaterialTheme.colorScheme.background,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}
