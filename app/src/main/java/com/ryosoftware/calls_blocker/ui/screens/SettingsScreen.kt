package com.ryosoftware.calls_blocker.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryosoftware.calls_blocker.BuildConfig
import com.ryosoftware.calls_blocker.Main.Companion.hasPostNotificationsPermission
import com.ryosoftware.calls_blocker.Main.Companion.hasReadCallLogPermission
import com.ryosoftware.calls_blocker.Main.Companion.hasReadContactsPermission
import com.ryosoftware.calls_blocker.Main.Companion.hasReadPhoneStatePermission
import com.ryosoftware.calls_blocker.Main.Companion.isIgnoringBatteryOptimizations
import com.ryosoftware.calls_blocker.Main.Companion.requestIgnoreBatteryOptimizationsPermission
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.countries
import com.ryosoftware.calls_blocker.data.importexport.ImportOptions
import com.ryosoftware.calls_blocker.data.importexport.ImportResult
import com.ryosoftware.calls_blocker.data.db.Reason
import com.ryosoftware.calls_blocker.data.db.Reason.Companion.toString
import com.ryosoftware.calls_blocker.ui.screens.settings.CallScreeningStatusCard
import com.ryosoftware.calls_blocker.ui.screens.settings.FindMyPhoneSection
import com.ryosoftware.calls_blocker.viewmodel.BackupEvent
import com.ryosoftware.calls_blocker.viewmodel.SettingsViewModel
import com.ryosoftware.calls_blocker.service.BlockAllTileService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateToDebugLog: () -> Unit = {},
    onNavigateToCallBlockingRules: () -> Unit = {},
    onImportReady: (ImportResult) -> Unit = {},
    onRestartApp: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var skipCallLog by remember { mutableStateOf(viewModel.skipCallLog) }
    var skipMissedCallNotification by remember { mutableStateOf(viewModel.skipMissedCallNotification) }
    var silenceInsteadOfHangup by remember { mutableStateOf(viewModel.silenceInsteadOfHangup) }
    var defaultCountryIso by remember { mutableStateOf(viewModel.defaultCountryIso) }
    var notifyBlockedCallsByExactCoincidence by remember { mutableStateOf(viewModel.notifyBlockedCallsByExactCoincidence) }
    var notifyBlockedCallsByPrefix by remember { mutableStateOf(viewModel.notifyBlockedCallsByPrefix) }
    var notifySuggestionsFromContacts by remember { mutableStateOf(viewModel.notifySuggestionsFromContacts) }
    val screeningEnabled by viewModel.isScreeningEnabled.collectAsState()
    var showDefaultCountryDialog by remember { mutableStateOf(false) }
    var isLoggingToFile by remember { mutableStateOf(viewModel.isLoggingToFile) }
    var findMyPhoneEnabled by remember { mutableStateOf(viewModel.findMyPhoneEnabled) }
    var findMyPhonePhoneNumbers by remember { mutableStateOf(viewModel.findMyPhonePhoneNumbers) }
    var findMyPhoneCallCount by remember { mutableIntStateOf(viewModel.findMyPhoneCallCount) }
    var findMyPhoneWindowMinutes by remember { mutableIntStateOf(viewModel.findMyPhoneWindowMinutes) }
    var findMyPhoneRingtoneUri by remember { mutableStateOf(viewModel.findMyPhoneRingtoneUri) }
    var findMyPhoneVibrationPattern by remember { mutableStateOf(viewModel.findMyPhoneVibrationPattern) }
    var historyRetentionDays by remember { mutableIntStateOf(viewModel.historyRetentionDays) }
    var showHistoryRetentionDialog by remember { mutableStateOf(false) }
    var hasRequestedContacts by remember { mutableStateOf(viewModel.contactsPermissionRequested) }
    var showReadContactsPermissionRationale by remember { mutableStateOf(false) }
    var hasRequestedCallsLog by remember { mutableStateOf(viewModel.callsLogPermissionRequested) }
    var showReadCallLogRationale by remember { mutableStateOf(false) }
    var hasRequestedNotifications by remember { mutableStateOf(false) }
    var showPostNotificationsRationale by remember { mutableStateOf(false) }
    var hasRequestedPhoneState by remember { mutableStateOf(false) }
    var showReadPhoneStateRationale by remember { mutableStateOf(false) }
    var permissionCheckTrigger by remember { mutableIntStateOf(0) }
    var pendingFindMyPhoneToggle by remember { mutableStateOf<Boolean?>(null) }
    var errorDialogMessage by remember { mutableStateOf<String?>(null) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showTestScreeningDialog by remember { mutableStateOf(false) }
    var testScreeningResult by remember { mutableStateOf<Pair<String, Reason?>?>(null) }
    var showImportNumbersOptionsDialog by remember { mutableStateOf(false) }
    var pendingImportNumbersUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportNumbersCount by remember { mutableIntStateOf(0) }
    var importNumbersValidationLevel by remember { mutableIntStateOf(2) }
    var isImportingNumbers by remember { mutableStateOf(false) }
    var blockAll by remember { mutableStateOf(viewModel.blockAll) }
    var blockAllUntil by remember { mutableLongStateOf(viewModel.blockAllUntil) }
    var dndStateTick by remember { mutableIntStateOf(0) }
    val scheduleRules by viewModel.scheduleRules.collectAsStateWithLifecycle()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay((60_000L - value.mod(60_000)).milliseconds)
        }
    }
    val allCallsBlockedReasonRes = remember(blockAll, blockAllUntil, now, dndStateTick) {
        when {
            blockAll && blockAllUntil > now -> R.string.all_calls_blocked_reason_block_all
            viewModel.shouldBlockDueToDnd() -> R.string.all_calls_blocked_reason_dnd
            viewModel.blockInternational && viewModel.allowedCountryIsos.split(",").none { it.trim().isNotEmpty() } -> R.string.all_calls_blocked_reason_international
            viewModel.shouldBlockDueToSchedule() -> R.string.all_calls_blocked_reason_schedule
            else -> null
        }
    }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == BlockAllTileService.ACTION_BLOCK_ALL_CHANGED) {
                    val newBlockAll = intent.getBooleanExtra(BlockAllTileService.EXTRA_VALUE, false)
                    viewModel.blockAll = newBlockAll
                    blockAll = newBlockAll
                    if (newBlockAll) {
                        val newBlockAllUntil = intent.getLongExtra(BlockAllTileService.EXTRA_UNTIL, Long.MAX_VALUE)
                        viewModel.blockAllUntil = newBlockAllUntil
                        blockAllUntil = newBlockAllUntil
                    }
                    dndStateTick++
                }
            }
        }

        val filter = IntentFilter(BlockAllTileService.ACTION_BLOCK_ALL_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @SuppressLint("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }

        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED) {
                    dndStateTick++
                }
            }
        }

        val filter = IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { viewModel.checkScreeningStatus() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.backup(uri)
        }
    }

    val exportNumbersLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBlockedNumbers(uri)
        }
    }

    val importNumbersLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isImportingNumbers = true
                pendingImportNumbersUri = uri
                pendingImportNumbersCount = viewModel.countImportEntries(uri)
                importNumbersValidationLevel = 2
                isImportingNumbers = false
                showImportNumbersOptionsDialog = true
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showRestoreConfirmDialog = true
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionCheckTrigger++
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { permissionCheckTrigger++ }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingFindMyPhoneToggle != null) {
            findMyPhoneEnabled = pendingFindMyPhoneToggle!!
            viewModel.findMyPhoneEnabled = pendingFindMyPhoneToggle!!
        }
        pendingFindMyPhoneToggle = null
        permissionCheckTrigger++
    }

    val phoneStatePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionCheckTrigger++
        }
    }

    val contactsPermissionGranted = remember(permissionCheckTrigger) {
        context.hasReadContactsPermission()
    }

    val notificationPermissionGranted = remember(permissionCheckTrigger) {
        context.hasPostNotificationsPermission()
    }

    val callLogPermissionGranted = remember(permissionCheckTrigger) {
        context.hasReadCallLogPermission()
    }

    val phoneStatePermissionGranted = remember(permissionCheckTrigger) {
        context.hasReadPhoneStatePermission()
    }

    val batteryOptimizationGranted = remember(permissionCheckTrigger) {
        context.isIgnoringBatteryOptimizations()
    }

    LaunchedEffect(Unit) {
        viewModel.checkScreeningStatus()
    }

    LaunchedEffect(Unit) {
        viewModel.backupEvent.collect { event ->
            when (event) {
                is BackupEvent.Success -> {
                    Toast.makeText(context, R.string.backup_success, Toast.LENGTH_SHORT).show()
                }
                is BackupEvent.ExportSuccess -> {
                    Toast.makeText(context, R.string.backup_export_numbers_success, Toast.LENGTH_SHORT).show()
                }
                is BackupEvent.RestoreSuccess -> {
                    defaultCountryIso = viewModel.defaultCountryIso
                    skipCallLog = viewModel.skipCallLog
                    skipMissedCallNotification = viewModel.skipMissedCallNotification
                    silenceInsteadOfHangup = viewModel.silenceInsteadOfHangup
                    findMyPhoneEnabled = viewModel.findMyPhoneEnabled
                    findMyPhonePhoneNumbers = viewModel.findMyPhonePhoneNumbers
                    findMyPhoneCallCount = viewModel.findMyPhoneCallCount
                    findMyPhoneWindowMinutes = viewModel.findMyPhoneWindowMinutes
                    findMyPhoneRingtoneUri = viewModel.findMyPhoneRingtoneUri
                    findMyPhoneVibrationPattern = viewModel.findMyPhoneVibrationPattern
                    isLoggingToFile = viewModel.isLoggingToFile
                    hasRequestedContacts = viewModel.contactsPermissionRequested
                    hasRequestedCallsLog = viewModel.callsLogPermissionRequested
                    hasRequestedNotifications = viewModel.notificationsPermissionRequested
                    Toast.makeText(context, R.string.backup_restore_success, Toast.LENGTH_SHORT).show()
                }
                is BackupEvent.Error -> {
                    errorDialogMessage = event.message
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.backupEvent.collect { event ->
            if (event == BackupEvent.RestoreSuccess) { onRestartApp() }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionCheckTrigger++
                dndStateTick++
                val callLogGranted = context.hasReadCallLogPermission()
                if (callLogGranted && pendingFindMyPhoneToggle != null) {
                    findMyPhoneEnabled = pendingFindMyPhoneToggle!!
                    viewModel.findMyPhoneEnabled = pendingFindMyPhoneToggle!!
                    pendingFindMyPhoneToggle = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        CallScreeningStatusCard(
            enabled = screeningEnabled,
            onEnable = {
                val intent = viewModel.createRequestRoleIntent()
                if (intent != null) {
                    roleLauncher.launch(intent)
                } else {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    )
                }
            },
            contactsPermissionGranted = contactsPermissionGranted,
            phoneStatePermissionGranted = phoneStatePermissionGranted,
            onRequestContactsPermission = {
                showReadContactsPermissionRationale = true
            },
            onRequestPhoneStatePermission = {
                showReadPhoneStateRationale = true
            }
        )

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.default_country_title),
                    style = MaterialTheme.typography.bodyLarge
                )

                Text(
                    text = stringResource(R.string.default_country_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                val defaultCountry = defaultCountryIso.let { iso ->
                    if (iso.isNotEmpty()) countries.firstOrNull { it.iso == iso }
                    else null
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.height(32.dp),
                    onClick = { showDefaultCountryDialog = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showDefaultCountryDialog = true }) {
                            Text(
                                text = defaultCountry?.let { stringResource(R.string.country_name_and_flag, viewModel.getCountryName(it), it.flag) } ?: stringResource(R.string.default_country_not_set),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.incoming_call_blocking_title),
                    style = MaterialTheme.typography.bodyLarge
                )

                Text(
                    text = stringResource(R.string.incoming_call_blocking_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { onNavigateToCallBlockingRules() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.incoming_call_blocking_button))
                }

                allCallsBlockedReasonRes?.let { resId ->
                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.test_screening_title),
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(Modifier.height(12.dp))

                val needsContactsPermission =
                    (viewModel.blockUnknown || viewModel.blockGroups) && !contactsPermissionGranted
                val needsCallLogPermission =
                    (viewModel.blockNotCalled || viewModel.blockRejected || viewModel.blockRepeated || viewModel.allowRepeated) && !callLogPermissionGranted
                val lines = mutableListOf(stringResource(R.string.test_screening_description))
                if (scheduleRules.isNotEmpty()) lines.add(stringResource(R.string.test_screening_description_addon_scheduler))
                if (needsContactsPermission || needsCallLogPermission) lines.add(stringResource(R.string.test_screening_description_addon_permissions))
                if (findMyPhoneEnabled) lines.add(stringResource(R.string.test_screening_description_addon_find_my_phone))

                Text(
                    text = lines.joinToString("\n\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))

                OutlinedButton(
                    onClick = { showTestScreeningDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.test_screening_button))
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.blocking_options_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.phone_app_behavior),
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            skipCallLog = !skipCallLog
                            viewModel.skipCallLog = skipCallLog
                        },
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.skip_call_log_title),
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = stringResource(R.string.skip_call_log_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(24.dp))

                    Switch(
                        checked = skipCallLog,
                        onCheckedChange = null
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            skipMissedCallNotification = !skipMissedCallNotification
                            viewModel.skipMissedCallNotification = skipMissedCallNotification
                        },
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.silence_missed_call_notification_title),
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = stringResource(R.string.silence_missed_call_notification_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(24.dp))

                    Switch(
                        checked = skipMissedCallNotification,
                        onCheckedChange = null
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            silenceInsteadOfHangup = !silenceInsteadOfHangup
                            viewModel.silenceInsteadOfHangup = silenceInsteadOfHangup
                        },
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.silence_instead_of_hangup_title),
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = stringResource(R.string.silence_instead_of_hangup_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(24.dp))

                    Switch(
                        checked = silenceInsteadOfHangup,
                        onCheckedChange = null
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.app_notifications),
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            notifyBlockedCallsByExactCoincidence =
                                !notifyBlockedCallsByExactCoincidence
                            viewModel.notifyBlockedCallsByExactCoincidence =
                                notifyBlockedCallsByExactCoincidence
                        },
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.notify_blocked_calls_by_exact),
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = stringResource(R.string.notify_blocked_calls_by_exact_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(24.dp))

                    Switch(
                        checked = notifyBlockedCallsByExactCoincidence,
                        onCheckedChange = null
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            notifyBlockedCallsByPrefix = !notifyBlockedCallsByPrefix
                            viewModel.notifyBlockedCallsByPrefix = notifyBlockedCallsByPrefix
                        },
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.notify_blocked_calls_by_prefix),
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = stringResource(R.string.notify_blocked_calls_by_prefix_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(24.dp))

                    Switch(
                        checked = notifyBlockedCallsByPrefix,
                        onCheckedChange = null
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            notifySuggestionsFromContacts = !notifySuggestionsFromContacts
                            viewModel.notifySuggestionsFromContacts = notifySuggestionsFromContacts
                        },
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.notify_suggestions_from_contacts),
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = stringResource(R.string.notify_suggestions_from_contacts_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(24.dp))

                    Switch(
                        checked = notifySuggestionsFromContacts,
                        onCheckedChange = null
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        FindMyPhoneSection(
            findMyPhoneEnabled = findMyPhoneEnabled,
            onFindMyPhoneEnabledChange = { enabled ->
                if (enabled && !callLogPermissionGranted) {
                    pendingFindMyPhoneToggle = true
                    showReadCallLogRationale = true
                } else {
                    pendingFindMyPhoneToggle = null
                    findMyPhoneEnabled = enabled
                    viewModel.findMyPhoneEnabled = enabled
                }
            },
            findMyPhonePhoneNumbers = findMyPhonePhoneNumbers,
            onFindMyPhonePhoneNumbersChange = { findMyPhonePhoneNumbers = it; viewModel.findMyPhonePhoneNumbers = it },
            findMyPhoneCallCount = findMyPhoneCallCount,
            onFindMyPhoneCallCountChange = { findMyPhoneCallCount = it },
            onFindMyPhoneCallCountChangeFinished = { viewModel.findMyPhoneCallCount = findMyPhoneCallCount },
            findMyPhoneWindowMinutes = findMyPhoneWindowMinutes,
            onFindMyPhoneWindowMinutesChange = { findMyPhoneWindowMinutes = it },
            onFindMyPhoneWindowMinutesChangeFinished = { viewModel.findMyPhoneWindowMinutes = findMyPhoneWindowMinutes },
            findMyPhoneRingtoneUri = findMyPhoneRingtoneUri,
            onFindMyPhoneRingtoneUriChange = { findMyPhoneRingtoneUri = it; viewModel.findMyPhoneRingtoneUri = it },
            findMyPhoneVibrationPattern = findMyPhoneVibrationPattern,
            onFindMyPhoneVibrationPatternChange = { findMyPhoneVibrationPattern = it; viewModel.findMyPhoneVibrationPattern = it },
            callLogPermissionGranted = callLogPermissionGranted,
            onTestFindMyPhone = { viewModel.testFindMyPhone() },
            batteryOptimizationGranted = batteryOptimizationGranted,
            onRequestCallLogPermission = { showReadCallLogRationale = true },
            onRequestBatteryOptimization = { context.requestIgnoreBatteryOptimizationsPermission() },
            getCountryName = viewModel::getCountryName,
            defaultCountryIso = defaultCountryIso,
        )

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.other_options_title),
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showHistoryRetentionDialog = true },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.history_retention_title),
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = stringResource(R.string.history_retention_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(24.dp))

                    Text(
                        text = if (historyRetentionDays == 0) {
                            stringResource(R.string.history_retention_unlimited)
                        } else {
                            pluralStringResource(R.plurals.history_retention_days, historyRetentionDays, historyRetentionDays)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if ((!notificationPermissionGranted) || (!batteryOptimizationGranted)) {
            Spacer(Modifier.height(12.dp))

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
                        onClick = { showPostNotificationsRationale = true },
                        enabled = !notificationPermissionGranted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.permission_notifications))
                    }

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = { context.requestIgnoreBatteryOptimizationsPermission() },
                        enabled = !batteryOptimizationGranted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.permission_battery))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigateToDebugLog() }
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.debug_information),
                    style = MaterialTheme.typography.bodyLarge
                )

                Text(
                    text = if (isLoggingToFile) stringResource(R.string.debug_information_enabled) else stringResource(R.string.debug_information_disabled),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isLoggingToFile) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    @SuppressLint("LocalContextGetResourceValueCall")
                    val url = context.getString(R.string.github_repo)

                    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                }
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.github_repo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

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
                onClick = { importNumbersLauncher.launch(arrayOf("text/*", "*/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.backup_import_numbers))
            }

            OutlinedButton(
                onClick = {
                    val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd--HH-mm-ss"))
                    exportNumbersLauncher.launch("blocked_numbers_$timestamp.txt")
                },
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
                onClick = { importLauncher.launch(arrayOf("application/json")) },
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.backup_import))
            }

            OutlinedButton(
                onClick = {
                    val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd--HH-mm-ss"))
                    exportLauncher.launch("calls_blocker_backup-$timestamp.json")
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.backup_export))
            }
        }

        if (showTestScreeningDialog) {
            AddNumberDialog(
                title = stringResource(R.string.test_screening_title),
                getCountryName = viewModel::getCountryName,
                defaultCountryIso = defaultCountryIso,
                showBlockType = false,
                showDescription = false,
                showActionSelector = false,
                confirmButtonText = stringResource(R.string.test_screening_button),
                onDismiss = { showTestScreeningDialog = false },
                onConfirm = { number, _, _, _ ->
                    scope.launch {
                        val reason = viewModel.getPhoneNumberBlockReason(number)
                        testScreeningResult = number to reason
                        showTestScreeningDialog = false
                    }
                }
            )
        }

        testScreeningResult?.let { (number, reason) ->
            val isBlocked = reason != null
            AlertDialog(
                onDismissRequest = { testScreeningResult = null },
                title = { Text(stringResource(R.string.test_screening_title)) },
                text = {
                    Column {
                        Text(
                            text = if (isBlocked) stringResource(if (reason == Reason.FIND_MY_PHONE) R.string.test_screening_result_blocked_find_by_phone else R.string.test_screening_result_blocked, number, reason.toString(context)!!)
                                   else stringResource(R.string.test_screening_result_not_blocked, number),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { testScreeningResult = null }) {
                        Text(stringResource(R.string.ok))
                    }
                }
            )
        }

    }

    if (showHistoryRetentionDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryRetentionDialog = false },
            title = { Text(stringResource(R.string.history_retention_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 365, 180, 90, 30).forEach { days ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    historyRetentionDays = days
                                    viewModel.updateHistoryRetentionDays(days)
                                    showHistoryRetentionDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = historyRetentionDays == days,
                                onClick = null
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                text = if (days == 0) {
                                    stringResource(R.string.history_retention_unlimited)
                                } else {
                                    pluralStringResource(R.plurals.history_retention_days, days, days)
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryRetentionDialog = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }

    if (showReadContactsPermissionRationale) {
        AlertDialog(
            onDismissRequest = {
                showReadContactsPermissionRationale = false
            },
            title = { Text(stringResource(R.string.permission_read_contacts_rationale_title)) },
            text = { Text(stringResource(R.string.permission_read_contacts_rationale_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showReadContactsPermissionRationale = false
                    val alreadyRequested = hasRequestedContacts
                    hasRequestedContacts = true
                    viewModel.contactsPermissionRequested = true
                    if (alreadyRequested) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = "package:${context.packageName}".toUri()
                            }
                        )
                    } else {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showReadContactsPermissionRationale = false
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showReadCallLogRationale) {
        AlertDialog(
            onDismissRequest = {
                showReadCallLogRationale = false
                pendingFindMyPhoneToggle = null
            },
            title = { Text(stringResource(R.string.permission_call_log_rationale_title)) },
            text = { Text(stringResource(R.string.permission_call_log_rationale_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showReadCallLogRationale = false
                    val alreadyRequested = hasRequestedCallsLog
                    hasRequestedCallsLog = true
                    viewModel.callsLogPermissionRequested = true
                    if (alreadyRequested) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = "package:${context.packageName}".toUri()
                            }
                        )
                    } else {
                        @Suppress("InlinedApi")
                        callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
                    }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showReadCallLogRationale = false
                    pendingFindMyPhoneToggle = null
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showPostNotificationsRationale) {
        AlertDialog(
            onDismissRequest = { showPostNotificationsRationale = false },
            title = { Text(stringResource(R.string.permission_notifications_rationale_title)) },
            text = { Text(stringResource(R.string.permission_notifications_rationale_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showPostNotificationsRationale = false
                    val alreadyRequested = hasRequestedNotifications
                    hasRequestedNotifications = true
                    viewModel.notificationsPermissionRequested = true
                    if (alreadyRequested) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = "package:${context.packageName}".toUri()
                            }
                        )
                    } else {
                        @Suppress("InlinedApi")
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPostNotificationsRationale = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showReadPhoneStateRationale) {
        AlertDialog(
            onDismissRequest = { showReadPhoneStateRationale = false },
            title = { Text(stringResource(R.string.permission_read_phone_state_rationale_title)) },
            text = { Text(stringResource(R.string.permission_read_phone_state_rationale_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showReadPhoneStateRationale = false
                    val alreadyRequested = hasRequestedPhoneState
                    hasRequestedPhoneState = true
                    if (alreadyRequested) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = "package:${context.packageName}".toUri()
                            }
                        )
                    } else {
                        @Suppress("InlinedApi")
                        phoneStatePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                    }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReadPhoneStateRationale = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDefaultCountryDialog) {
        CountryPickerDialog(
            title = stringResource(R.string.default_country_title),
            getCountryName = viewModel::getCountryName,
            mode = CountryPickerMode.Single(
                onSelect = { country ->
                    defaultCountryIso = country.iso
                    viewModel.defaultCountryIso = country.iso
                    showDefaultCountryDialog = false
                }
            ),
            onDismiss = { showDefaultCountryDialog = false },
        )
    }

    if (showRestoreConfirmDialog && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = {
                showRestoreConfirmDialog = false
                pendingRestoreUri = null
            },
            title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.backup_restore_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreUri?.let { uri -> viewModel.restore(uri) }
                    showRestoreConfirmDialog = false
                    pendingRestoreUri = null
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreConfirmDialog = false
                    pendingRestoreUri = null
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (isImportingNumbers) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(stringResource(R.string.processing_data_title)) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.processing_data_message))
                }
            },
            confirmButton = {}
        )
    }

    if (showImportNumbersOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showImportNumbersOptionsDialog = false },
            title = { Text(stringResource(R.string.import_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.import_file_summary,
                        pluralStringResource(R.plurals.numbers, pendingImportNumbersCount, pendingImportNumbersCount)))

                    Spacer(Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.clickable { importNumbersValidationLevel = 0 }
                    ) {
                        RadioButton(
                            selected = importNumbersValidationLevel == 0,
                            onClick = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.import_validation_none))
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.clickable { importNumbersValidationLevel = 1 }
                    ) {
                        RadioButton(
                            selected = importNumbersValidationLevel == 1,
                            onClick = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(stringResource(R.string.force_possible_number))
                            Text(
                                text = stringResource(R.string.force_possible_number_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.clickable { importNumbersValidationLevel = 2 }
                    ) {
                        RadioButton(
                            selected = importNumbersValidationLevel == 2,
                            onClick = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(stringResource(R.string.force_valid_number))
                            Text(
                                text = stringResource(R.string.force_valid_number_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showImportNumbersOptionsDialog = false
                    scope.launch {
                        isImportingNumbers = true
                        val uri = pendingImportNumbersUri ?: return@launch
                        val options = ImportOptions(
                            requirePossibleNumber = importNumbersValidationLevel >= 1,
                            requireValidNumber = importNumbersValidationLevel >= 2,
                        )
                        val result = viewModel.importNumbers(uri, options)
                        onImportReady(result)
                        isImportingNumbers = false
                    }
                }) {
                    Text(stringResource(R.string.import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportNumbersOptionsDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    errorDialogMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorDialogMessage = null },
            title = { Text(stringResource(R.string.error_title)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { errorDialogMessage = null }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}
