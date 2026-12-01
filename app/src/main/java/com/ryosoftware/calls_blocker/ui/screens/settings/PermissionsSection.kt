package com.ryosoftware.calls_blocker.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ryosoftware.calls_blocker.R

@Composable
fun PermissionsSection(
    notificationPermissionGranted: Boolean,
    batteryOptimizationGranted: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.permissions_title),
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = stringResource(R.string.permissions_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onRequestNotifications,
                enabled = !notificationPermissionGranted,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.permission_notifications))
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onRequestBatteryOptimization,
                enabled = !batteryOptimizationGranted,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.permission_battery))
            }
        }
    }
}
