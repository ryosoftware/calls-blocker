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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.ryosoftware.calls_blocker.navigation.Screen
import com.ryosoftware.calls_blocker.ui.screens.settings.BackupSection
import com.ryosoftware.calls_blocker.ui.screens.settings.BehaviorAndNotificationsSection
import com.ryosoftware.calls_blocker.ui.screens.settings.CallScreeningStatusCard
import com.ryosoftware.calls_blocker.ui.screens.settings.FindMyPhoneSection
import com.ryosoftware.calls_blocker.ui.screens.settings.InfoSection
import com.ryosoftware.calls_blocker.ui.screens.settings.OtherOptionsSection
import com.ryosoftware.calls_blocker.ui.screens.settings.PermissionsSection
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
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val screeningEnabled by viewModel.isScreeningEnabled.collectAsState()
    var showDefaultCountryDialog by remember { mutableStateOf(false) }
    var findMyPhoneCallCount by remember { mutableIntStateOf(uiState.findMyPhoneCallCount) }
    var findMyPhoneWindowMinutes by remember { mutableIntStateOf(uiState.findMyPhoneWindowMinutes) }
    var showHistoryRetentionDialog by remember { mutableStateOf(false) }
    var showStartTabDialog by remember { mutableStateOf(false) }
    var showReadContactsPermissionRationale by remember { mutableStateOf(false) }
    var showReadCallLogRationale by remember { mutableStateOf(false) }
    var showPostNotificationsRationale by remember { mutableStateOf(false) }
    var showReadPhoneStateRationale by remember { mutableStateOf(false) }
    var hasRequestedPhoneState by remember { mutableStateOf(false) }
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
    var dndStateTick by remember { mutableIntStateOf(0) }
    val scheduleRules by viewModel.scheduleRules.collectAsStateWithLifecycle()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay((60_000L - value.mod(60_000)).milliseconds)
        }
    }
    val allCallsBlockedReasonRes = remember(uiState.blockAll, uiState.blockAllUntil, now, dndStateTick) {
        when {
            uiState.blockAll && uiState.blockAllUntil > now -> R.string.all_calls_blocked_reason_block_all
            viewModel.shouldBlockDueToDnd() -> R.string.all_calls_blocked_reason_dnd
            uiState.blockInternational && uiState.allowedCountryIsos.split(",").none { it.trim().isNotEmpty() } -> R.string.all_calls_blocked_reason_international
            viewModel.shouldBlockDueToSchedule() -> R.string.all_calls_blocked_reason_schedule
            else -> null
        }
    }

    LaunchedEffect(uiState.findMyPhoneCallCount) {
        findMyPhoneCallCount = uiState.findMyPhoneCallCount
    }

    LaunchedEffect(uiState.findMyPhoneWindowMinutes) {
        findMyPhoneWindowMinutes = uiState.findMyPhoneWindowMinutes
    }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == BlockAllTileService.ACTION_BLOCK_ALL_CHANGED) {
                    val newBlockAll = intent.getBooleanExtra(BlockAllTileService.EXTRA_VALUE, false)
                    val newBlockAllUntil = if (newBlockAll) {
                        intent.getLongExtra(BlockAllTileService.EXTRA_UNTIL, Long.MAX_VALUE)
                    } else {
                        null
                    }
                    viewModel.onBlockAllChanged(newBlockAll, newBlockAllUntil)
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
            viewModel.updateFindMyPhoneEnabled(pendingFindMyPhoneToggle!!)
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
                    viewModel.refreshUiState()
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
                viewModel.refreshUiState()
                val callLogGranted = context.hasReadCallLogPermission()
                if (callLogGranted && pendingFindMyPhoneToggle != null) {
                    viewModel.updateFindMyPhoneEnabled(pendingFindMyPhoneToggle!!)
                    pendingFindMyPhoneToggle = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val startTabOptions = listOf(
        "" to R.string.start_tab_last,
        Screen.BlockList.route to R.string.nav_block_list,
        Screen.History.route to R.string.nav_history,
        Screen.Settings.route to R.string.nav_settings,
    )
    val startTabLabel = stringResource(
        startTabOptions.firstOrNull { it.first == uiState.startTab }?.second
            ?: R.string.start_tab_last
    )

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

                val defaultCountry = uiState.defaultCountryIso.let { iso ->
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
                    (uiState.blockUnknown || uiState.blockGroups) && !contactsPermissionGranted
                val needsCallLogPermission =
                    (uiState.blockNotCalled || uiState.blockRejected || uiState.blockRepeated || uiState.allowRepeated) && !callLogPermissionGranted
                val lines = mutableListOf(stringResource(R.string.test_screening_description))
                if (scheduleRules.isNotEmpty()) lines.add(stringResource(R.string.test_screening_description_addon_scheduler))
                if (needsContactsPermission || needsCallLogPermission) lines.add(stringResource(R.string.test_screening_description_addon_permissions))
                if (uiState.findMyPhoneEnabled) lines.add(stringResource(R.string.test_screening_description_addon_find_my_phone))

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

                BehaviorAndNotificationsSection(
                    skipCallLog = uiState.skipCallLog,
                    onSkipCallLogChange = viewModel::updateSkipCallLog,
                    skipMissedCallNotification = uiState.skipMissedCallNotification,
                    onSkipMissedCallNotificationChange = viewModel::updateSkipMissedCallNotification,
                    silenceInsteadOfHangup = uiState.silenceInsteadOfHangup,
                    onSilenceInsteadOfHangupChange = viewModel::updateSilenceInsteadOfHangup,
                    notifyBlockedCallsByExactCoincidence = uiState.notifyBlockedCallsByExactCoincidence,
                    onNotifyBlockedCallsByExactCoincidenceChange = viewModel::updateNotifyBlockedCallsByExactCoincidence,
                    notifyBlockedCallsByPrefix = uiState.notifyBlockedCallsByPrefix,
                    onNotifyBlockedCallsByPrefixChange = viewModel::updateNotifyBlockedCallsByPrefix,
                    notifySuggestionsFromContacts = uiState.notifySuggestionsFromContacts,
                    onNotifySuggestionsFromContactsChange = viewModel::updateNotifySuggestionsFromContacts,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        FindMyPhoneSection(
            findMyPhoneEnabled = uiState.findMyPhoneEnabled,
            onFindMyPhoneEnabledChange = { enabled ->
                if (enabled && !callLogPermissionGranted) {
                    pendingFindMyPhoneToggle = true
                    showReadCallLogRationale = true
                } else {
                    pendingFindMyPhoneToggle = null
                    viewModel.updateFindMyPhoneEnabled(enabled)
                }
            },
            findMyPhonePhoneNumbers = uiState.findMyPhonePhoneNumbers,
            onFindMyPhonePhoneNumbersChange = { viewModel.updateFindMyPhonePhoneNumbers(it) },
            findMyPhoneCallCount = findMyPhoneCallCount,
            onFindMyPhoneCallCountChange = { findMyPhoneCallCount = it },
            onFindMyPhoneCallCountChangeFinished = { viewModel.updateFindMyPhoneCallCount(findMyPhoneCallCount) },
            findMyPhoneWindowMinutes = findMyPhoneWindowMinutes,
            onFindMyPhoneWindowMinutesChange = { findMyPhoneWindowMinutes = it },
            onFindMyPhoneWindowMinutesChangeFinished = { viewModel.updateFindMyPhoneWindowMinutes(findMyPhoneWindowMinutes) },
            findMyPhoneRingtoneUri = uiState.findMyPhoneRingtoneUri,
            onFindMyPhoneRingtoneUriChange = { viewModel.updateFindMyPhoneRingtoneUri(it) },
            findMyPhoneVibrationPattern = uiState.findMyPhoneVibrationPattern,
            onFindMyPhoneVibrationPatternChange = { viewModel.updateFindMyPhoneVibrationPattern(it) },
            callLogPermissionGranted = callLogPermissionGranted,
            onTestFindMyPhone = { viewModel.testFindMyPhone() },
            batteryOptimizationGranted = batteryOptimizationGranted,
            onRequestCallLogPermission = { showReadCallLogRationale = true },
            onRequestBatteryOptimization = { context.requestIgnoreBatteryOptimizationsPermission() },
            getCountryName = viewModel::getCountryName,
            defaultCountryIso = uiState.defaultCountryIso,
        )

        Spacer(Modifier.height(12.dp))

        OtherOptionsSection(
            historyRetentionDays = uiState.historyRetentionDays,
            onHistoryRetentionClick = { showHistoryRetentionDialog = true },
            startTabLabel = startTabLabel,
            onStartTabClick = { showStartTabDialog = true },
        )

        if ((!notificationPermissionGranted) || (!batteryOptimizationGranted)) {
            Spacer(Modifier.height(12.dp))

            PermissionsSection(
                notificationPermissionGranted = notificationPermissionGranted,
                batteryOptimizationGranted = batteryOptimizationGranted,
                onRequestNotifications = { showPostNotificationsRationale = true },
                onRequestBatteryOptimization = { context.requestIgnoreBatteryOptimizationsPermission() },
            )
        }

        Spacer(Modifier.height(12.dp))

        InfoSection(
            isLoggingToFile = uiState.isLoggingToFile,
            onNavigateToDebugLog = onNavigateToDebugLog,
        )

        Spacer(Modifier.height(12.dp))

        BackupSection(
            onImportNumbers = { importNumbersLauncher.launch(arrayOf("text/*", "*/*")) },
            onExportNumbers = {
                val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd--HH-mm-ss"))
                exportNumbersLauncher.launch("blocked_numbers_$timestamp.txt")
            },
            onImportBackup = { importLauncher.launch(arrayOf("application/json")) },
            onExportBackup = {
                val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd--HH-mm-ss"))
                exportLauncher.launch("calls_blocker_backup-$timestamp.json")
            },
        )

        if (showTestScreeningDialog) {
            AddNumberDialog(
                title = stringResource(R.string.test_screening_title),
                getCountryName = viewModel::getCountryName,
                defaultCountryIso = uiState.defaultCountryIso,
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
                                    viewModel.updateHistoryRetentionDays(days)
                                    showHistoryRetentionDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.historyRetentionDays == days,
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

    if (showStartTabDialog) {
        AlertDialog(
            onDismissRequest = { showStartTabDialog = false },
            title = { Text(stringResource(R.string.start_tab_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    startTabOptions.forEach { (value, labelRes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateStartTab(value)
                                    showStartTabDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.startTab == value,
                                onClick = null
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(stringResource(labelRes))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStartTabDialog = false }) {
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
                    val alreadyRequested = uiState.contactsPermissionRequested
                    viewModel.updateContactsPermissionRequested(true)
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
                    val alreadyRequested = uiState.callsLogPermissionRequested
                    viewModel.updateCallsLogPermissionRequested(true)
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
                    val alreadyRequested = uiState.notificationsPermissionRequested
                    viewModel.updateNotificationsPermissionRequested(true)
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
                    viewModel.updateDefaultCountryIso(country.iso)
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
