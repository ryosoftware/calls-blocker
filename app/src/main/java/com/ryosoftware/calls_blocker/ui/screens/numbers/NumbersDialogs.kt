package com.ryosoftware.calls_blocker.ui.screens.numbers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ryosoftware.calls_blocker.PhoneUtils
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.db.Action
import com.ryosoftware.calls_blocker.data.db.Number

@Composable
internal fun DeleteSelectedNumbersDialog(
    selectedNumbers: List<Number>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_entries_title)) },
        text = {
            val displayNumbers = selectedNumbers.take(10)
            val remaining = selectedNumbers.size - displayNumbers.size

            Text(
                stringResource(
                    if (remaining > 0) R.string.delete_numbers_and_x_more else R.string.delete_numbers,
                    displayNumbers.joinToString("\n") { PhoneUtils.formatForDisplay(it.phoneNumber, it.type) },
                    remaining
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
internal fun RemoveNumberDialog(
    entry: Number,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(PhoneUtils.formatForDisplay(entry.phoneNumber, entry.type)) },
        text = {
            Text(
                when (entry.action) {
                    Action.BLOCK -> stringResource(R.string.confirm_stop_blocking)
                    Action.ALLOW -> stringResource(R.string.confirm_stop_allowing)
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
internal fun EditDescriptionDialog(
    entry: Number,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newDescription by remember(entry.id) { mutableStateOf(entry.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(PhoneUtils.formatForDisplay(entry.phoneNumber, entry.type)) },
        text = {
            Column {
                OutlinedTextField(
                    value = newDescription,
                    onValueChange = { newDescription = it },
                    label = { Text(stringResource(R.string.description_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(newDescription) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
