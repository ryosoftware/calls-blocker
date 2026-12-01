package com.ryosoftware.calls_blocker.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ryosoftware.calls_blocker.R

@Composable
fun BehaviorAndNotificationsSection(
    skipCallLog: Boolean,
    onSkipCallLogChange: (Boolean) -> Unit,
    skipMissedCallNotification: Boolean,
    onSkipMissedCallNotificationChange: (Boolean) -> Unit,
    silenceInsteadOfHangup: Boolean,
    onSilenceInsteadOfHangupChange: (Boolean) -> Unit,
    notifyBlockedCallsByExactCoincidence: Boolean,
    onNotifyBlockedCallsByExactCoincidenceChange: (Boolean) -> Unit,
    notifyBlockedCallsByPrefix: Boolean,
    onNotifyBlockedCallsByPrefixChange: (Boolean) -> Unit,
    notifySuggestionsFromContacts: Boolean,
    onNotifySuggestionsFromContactsChange: (Boolean) -> Unit,
) {
    Text(
        text = stringResource(R.string.phone_app_behavior),
        style = MaterialTheme.typography.bodyLarge
    )

    Spacer(Modifier.height(12.dp))

    SwitchRow(
        title = stringResource(R.string.skip_call_log_title),
        description = stringResource(R.string.skip_call_log_description),
        checked = skipCallLog,
        onToggle = { onSkipCallLogChange(!skipCallLog) }
    )

    Spacer(Modifier.height(12.dp))

    SwitchRow(
        title = stringResource(R.string.silence_missed_call_notification_title),
        description = stringResource(R.string.silence_missed_call_notification_description),
        checked = skipMissedCallNotification,
        onToggle = { onSkipMissedCallNotificationChange(!skipMissedCallNotification) }
    )

    Spacer(Modifier.height(12.dp))

    SwitchRow(
        title = stringResource(R.string.silence_instead_of_hangup_title),
        description = stringResource(R.string.silence_instead_of_hangup_description),
        checked = silenceInsteadOfHangup,
        onToggle = { onSilenceInsteadOfHangupChange(!silenceInsteadOfHangup) }
    )

    Spacer(Modifier.height(12.dp))

    Text(
        text = stringResource(R.string.app_notifications),
        style = MaterialTheme.typography.bodyLarge
    )

    Spacer(Modifier.height(12.dp))

    SwitchRow(
        title = stringResource(R.string.notify_blocked_calls_by_exact),
        description = stringResource(R.string.notify_blocked_calls_by_exact_description),
        checked = notifyBlockedCallsByExactCoincidence,
        onToggle = { onNotifyBlockedCallsByExactCoincidenceChange(!notifyBlockedCallsByExactCoincidence) }
    )

    Spacer(Modifier.height(12.dp))

    SwitchRow(
        title = stringResource(R.string.notify_blocked_calls_by_prefix),
        description = stringResource(R.string.notify_blocked_calls_by_prefix_description),
        checked = notifyBlockedCallsByPrefix,
        onToggle = { onNotifyBlockedCallsByPrefixChange(!notifyBlockedCallsByPrefix) }
    )

    Spacer(Modifier.height(12.dp))

    SwitchRow(
        title = stringResource(R.string.notify_suggestions_from_contacts),
        description = stringResource(R.string.notify_suggestions_from_contacts_description),
        checked = notifySuggestionsFromContacts,
        onToggle = { onNotifySuggestionsFromContactsChange(!notifySuggestionsFromContacts) }
    )
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.width(24.dp))

        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}
