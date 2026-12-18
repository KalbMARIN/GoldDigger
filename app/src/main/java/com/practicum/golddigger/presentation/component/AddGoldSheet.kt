package com.practicum.golddigger.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.practicum.golddigger.R
import com.practicum.golddigger.presentation.format.isSelectablePurchaseDate
import com.practicum.golddigger.presentation.format.rememberDateFormats
import com.practicum.golddigger.presentation.format.toUtcMillis
import com.practicum.golddigger.presentation.model.AddGoldState
import com.practicum.golddigger.presentation.model.GoldAction
import com.practicum.golddigger.presentation.model.isError
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGoldSheet(
    state: AddGoldState,
    onAction: (GoldAction) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    val today = LocalDate.now()
    val dateFormats = rememberDateFormats()
    val dateText = if (state.date == today) {
        stringResource(R.string.today)
    } else {
        remember(state.date, dateFormats) { dateFormats.medium(state.date) }
    }

    if (state.isSheetVisible) {
        ModalBottomSheet(
            onDismissRequest = { onAction(GoldAction.CloseAddSheet) },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurfaceVariant) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(if (state.isEditing) R.string.edit_purchase else R.string.new_purchase),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Surface(
                    onClick = { onAction(GoldAction.OpenDatePicker) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.purchase_date),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            dateText,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                CustomInputField(
                    value = state.weight,
                    onValueChange = { onAction(GoldAction.OnWeightChanged(it)) },
                    label = stringResource(R.string.weight_placeholder),
                    isError = state.weightInput.isError
                )

                CustomInputField(
                    value = state.price,
                    onValueChange = { onAction(GoldAction.OnPriceChanged(it)) },
                    label = stringResource(R.string.price_per_gram_placeholder),
                    isError = state.priceInput.isError,
                    onDone = { onAction(GoldAction.SavePurchase) },
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { onAction(GoldAction.SavePurchase) },
                    enabled = state.canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        color = MaterialTheme.colorScheme.background,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }

    if (state.isDatePickerOpen) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date.toUtcMillis(),
            yearRange = DatePickerDefaults.YearRange.first..today.year,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        isSelectablePurchaseDate(utcTimeMillis, today)

                    override fun isSelectableYear(year: Int): Boolean = year <= today.year
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { onAction(GoldAction.CloseDatePicker) },
            confirmButton = {
                TextButton(onClick = {
                    onAction(GoldAction.OnDateSelected(datePickerState.selectedDateMillis))
                }) {
                    Text(stringResource(R.string.ok), color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(GoldAction.CloseDatePicker) }) {
                    Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun CustomInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean = false,
    /** Called by the keyboard's Done key; without it the key moves to the next field. */
    onDone: (() -> Unit)? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = isError,
        supportingText = if (isError) {
            { Text(stringResource(R.string.error_positive_number)) }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.primary,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
        )
    )
}
