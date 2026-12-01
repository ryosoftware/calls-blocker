package com.ryosoftware.calls_blocker.ui.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ryosoftware.calls_blocker.PhoneUtils
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.db.HistoryEntry

internal enum class HistoryAction {
    BLOCK,
    UNBLOCK,
    ALLOW,
    UNALLOW,
}

@Composable
internal fun DeleteSelectedEntriesDialog(
    selectedEntries: List<HistoryEntry>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_history_entries_title)) },
        text = {
            val displayEntries = selectedEntries.take(10)
            val remaining = selectedEntries.size - displayEntries.size

            Text(
                stringResource(
                    if (remaining > 0) R.string.delete_numbers_and_x_more else R.string.delete_numbers,
                    displayEntries.joinToString("\n") { PhoneUtils.formatPhoneNumber(it.phoneNumber) },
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
internal fun DeletingDialog() {
    AlertDialog(
        onDismissRequest = { },
        title = { Text(stringResource(R.string.deleting_title)) },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.deleting_message))
            }
        },
        confirmButton = {}
    )
}

@Composable
internal fun ActionConfirmDialog(
    phoneNumber: String,
    action: HistoryAction,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (action) {
                    HistoryAction.BLOCK -> stringResource(R.string.action_block)
                    HistoryAction.UNBLOCK -> stringResource(R.string.action_unblock)
                    HistoryAction.ALLOW -> stringResource(R.string.action_allow)
                    HistoryAction.UNALLOW -> stringResource(R.string.action_unallow)
                }
            )
        },
        text = {
            Text(
                when (action) {
                    HistoryAction.BLOCK -> stringResource(R.string.confirm_block_number, PhoneUtils.formatPhoneNumber(phoneNumber))
                    HistoryAction.UNBLOCK -> stringResource(R.string.confirm_unblock_number, PhoneUtils.formatPhoneNumber(phoneNumber))
                    HistoryAction.ALLOW -> stringResource(R.string.confirm_allow_number, PhoneUtils.formatPhoneNumber(phoneNumber))
                    HistoryAction.UNALLOW -> stringResource(R.string.confirm_unallow_number, PhoneUtils.formatPhoneNumber(phoneNumber))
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
internal fun DeleteEntryDialog(
    entry: HistoryEntry,
    isBlocked: Boolean,
    isAllowed: Boolean,
    loadSameNumberCount: suspend (String) -> Int,
    onConfirm: (deleteAllForNumber: Boolean, alsoRemoveFromNumbers: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var alsoRemoveFromNumbers by remember(entry) { mutableStateOf(false) }
    var deleteAllForNumber by remember(entry) { mutableStateOf(false) }
    var sameNumberCount by remember(entry) { mutableIntStateOf(0) }

    LaunchedEffect(entry) {
        sameNumberCount = loadSameNumberCount(entry.phoneNumber)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(PhoneUtils.formatPhoneNumber(entry.phoneNumber)) },
        text = {
            Column {
                Text(stringResource(R.string.delete_history_entry_message))

                val checkboxText = when {
                    isBlocked -> stringResource(R.string.also_unblock)
                    isAllowed -> stringResource(R.string.also_unallow)
                    else -> null
                }
                if (checkboxText != null) {
                    Spacer(Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = alsoRemoveFromNumbers,
                            onCheckedChange = { alsoRemoveFromNumbers = it }
                        )

                        Spacer(Modifier.width(4.dp))

                        Text(
                            text = checkboxText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                if (sameNumberCount > 1) {
                    Spacer(Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = deleteAllForNumber,
                            onCheckedChange = { deleteAllForNumber = it }
                        )

                        Spacer(Modifier.width(4.dp))

                        Text(
                            text = stringResource(R.string.delete_all_entries_for_number, sameNumberCount),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(deleteAllForNumber, alsoRemoveFromNumbers) }) {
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
internal fun BlockHiddenDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.block_hidden_title)) },
        text = { Text(stringResource(R.string.block_hidden_description)) },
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
internal fun UnblockHiddenDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.unblock_hidden_title)) },
        text = { Text(stringResource(R.string.unblock_hidden_description)) },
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
