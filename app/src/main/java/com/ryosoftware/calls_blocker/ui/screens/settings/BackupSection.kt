package com.ryosoftware.calls_blocker.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ryosoftware.calls_blocker.R

@Composable
fun BackupSection(
    onImportNumbers: () -> Unit,
    onExportNumbers: () -> Unit,
    onImportBackup: () -> Unit,
    onExportBackup: () -> Unit,
) {
    HorizontalDivider()

    Spacer(Modifier.height(8.dp))

    Text(
        text = stringResource(R.string.blocked_numbers_backup_title),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(Modifier.height(12.dp))

    Text(
        text = stringResource(R.string.blocked_numbers_backup_description),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = onImportNumbers,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(R.string.backup_import_numbers))
        }

        OutlinedButton(
            onClick = onExportNumbers,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(R.string.backup_export_numbers))
        }
    }

    Spacer(Modifier.height(12.dp))

    Text(
        text = stringResource(R.string.settings_backup_title),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(Modifier.height(12.dp))

    Text(
        text = stringResource(R.string.settings_backup_description),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = onImportBackup,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(R.string.backup_import))
        }

        OutlinedButton(
            onClick = onExportBackup,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(R.string.backup_export))
        }
    }
}
