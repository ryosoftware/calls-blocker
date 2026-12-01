package com.ryosoftware.calls_blocker.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryosoftware.calls_blocker.Main.Companion.hasReadCallLogPermission
import com.ryosoftware.calls_blocker.Main.Companion.hasReadContactsPermission
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.ContactGroup
import com.ryosoftware.calls_blocker.data.db.ScheduleRule
import com.ryosoftware.calls_blocker.service.BlockAllTileService
import com.ryosoftware.calls_blocker.ui.screens.callblocking.CallLogPermissionRationaleDialog
import com.ryosoftware.calls_blocker.ui.screens.callblocking.ContactsPermissionRationaleDialog
import com.ryosoftware.calls_blocker.ui.screens.callblocking.DndAccessRationaleDialog
import com.ryosoftware.calls_blocker.ui.screens.settings.AllowRepeatedCallsSection
import com.ryosoftware.calls_blocker.ui.screens.settings.BlockingRulesSection
import com.ryosoftware.calls_blocker.ui.screens.settings.CallLogRulesSection
import com.ryosoftware.calls_blocker.ui.screens.settings.ScheduleRulesSection
import com.ryosoftware.calls_blocker.viewmodel.SettingsViewModel

@Composable
fun CallBlockingRulesScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var pendingDndToggle by remember { mutableStateOf<Boolean?>(null) }
    var showDndAccessRationale by remember { mutableStateOf(false) }
    var showCountryDialog by remember { mutableStateOf(false) }
    var showReadContactsPermissionRationale by remember { mutableStateOf(false) }
    var showReadCallLogRationale by remember { mutableStateOf(false) }
    var pendingUnknownToggle by remember { mutableStateOf<Boolean?>(null) }
    var permissionCheckTrigger by remember { mutableIntStateOf(0) }
    var pendingGroupsToggle by remember { mutableStateOf<Boolean?>(null) }
    var pendingBlockRepeatedToggle by remember { mutableStateOf<Boolean?>(null) }
    var pendingBlockNotCalledToggle by remember { mutableStateOf<Boolean?>(null) }
    var pendingBlockRejectedToggle by remember { mutableStateOf<Boolean?>(null) }
    var pendingAllowRepeatedToggle by remember { mutableStateOf<Boolean?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showScheduleRuleDialog by remember { mutableStateOf(false) }
    var editingScheduleRule by remember { mutableStateOf<ScheduleRule?>(null) }
    val scheduleRules by viewModel.scheduleRules.collectAsState()

    var repeatedCallCount by remember { mutableIntStateOf(uiState.repeatedCallCount) }
    var repeatedCallWindowMinutes by remember { mutableIntStateOf(uiState.repeatedCallWindowMinutes) }
    var allowRepeatedCallCount by remember { mutableIntStateOf(uiState.allowRepeatedCallCount) }
    var allowRepeatedWindowMinutes by remember { mutableIntStateOf(uiState.allowRepeatedCallWindowMinutes) }
    var notCalledWindowDays by remember { mutableIntStateOf(uiState.notCalledWindowDays) }
    var rejectedWindowDays by remember { mutableIntStateOf(uiState.rejectedWindowDays) }

    LaunchedEffect(uiState.repeatedCallCount) { repeatedCallCount = uiState.repeatedCallCount }
    LaunchedEffect(uiState.repeatedCallWindowMinutes) { repeatedCallWindowMinutes = uiState.repeatedCallWindowMinutes }
    LaunchedEffect(uiState.allowRepeatedCallCount) { allowRepeatedCallCount = uiState.allowRepeatedCallCount }
    LaunchedEffect(uiState.allowRepeatedCallWindowMinutes) { allowRepeatedWindowMinutes = uiState.allowRepeatedCallWindowMinutes }
    LaunchedEffect(uiState.notCalledWindowDays) { notCalledWindowDays = uiState.notCalledWindowDays }
    LaunchedEffect(uiState.rejectedWindowDays) { rejectedWindowDays = uiState.rejectedWindowDays }

    val contactsPermissionGranted = remember(permissionCheckTrigger) {
        context.hasReadContactsPermission()
    }

    val dndAccessGranted = remember(permissionCheckTrigger) {
        context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    }

    val callLogPermissionGranted = remember(permissionCheckTrigger) {
        context.hasReadCallLogPermission()
    }

    val contactGroups by produceState(
        initialValue = emptyList<ContactGroup>(),
        key1 = permissionCheckTrigger,
    ) {
        value = viewModel.getContactGroups()
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingUnknownToggle?.let { viewModel.updateBlockUnknown(it) }
            pendingGroupsToggle?.let { viewModel.updateBlockGroups(it) }
        }
        pendingUnknownToggle = null
        pendingGroupsToggle = null
        permissionCheckTrigger++
    }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingBlockRepeatedToggle?.let { viewModel.updateBlockRepeated(it) }
            pendingBlockNotCalledToggle?.let { viewModel.updateBlockNotCalled(it) }
            pendingBlockRejectedToggle?.let { viewModel.updateBlockRejected(it) }
            pendingAllowRepeatedToggle?.let { viewModel.updateAllowRepeated(it) }
        }
        pendingBlockRepeatedToggle = null
        pendingBlockNotCalledToggle = null
        pendingBlockRejectedToggle = null
        pendingAllowRepeatedToggle = null
        permissionCheckTrigger++
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == BlockAllTileService.ACTION_BLOCK_ALL_CHANGED) {
                    val blockAll = intent.getBooleanExtra(BlockAllTileService.EXTRA_VALUE, false)
                    val blockAllUntil = if (blockAll) {
                        intent.getLongExtra(BlockAllTileService.EXTRA_UNTIL, Long.MAX_VALUE)
                    } else {
                        null
                    }
                    viewModel.onBlockAllChanged(blockAll, blockAllUntil)
                    viewModel.updateBlockWhenDnd(
                        intent.getBooleanExtra(BlockAllTileService.EXTRA_BLOCK_WHEN_DND, viewModel.uiState.value.blockWhenDnd)
                    )
                    viewModel.updateBlockInternational(
                        intent.getBooleanExtra(BlockAllTileService.EXTRA_BLOCK_INTERNATIONAL, viewModel.uiState.value.blockInternational)
                    )
                    permissionCheckTrigger++
                }
            }
        }
        val filter = IntentFilter(BlockAllTileService.ACTION_BLOCK_ALL_CHANGED)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionCheckTrigger++
                viewModel.refreshUiState()
                val dndAccessGranted = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
                if (dndAccessGranted && pendingDndToggle != null) {
                    viewModel.updateBlockWhenDnd(pendingDndToggle!!)
                    pendingDndToggle = null
                }
                val contactsGranted = context.hasReadContactsPermission()
                if (contactsGranted) {
                    pendingUnknownToggle?.let {
                        viewModel.updateBlockUnknown(it)
                        pendingUnknownToggle = null
                    }
                    pendingGroupsToggle?.let {
                        viewModel.updateBlockGroups(it)
                        pendingGroupsToggle = null
                    }
                }
                val callLogGranted = context.hasReadCallLogPermission()
                if (callLogGranted) {
                    pendingBlockRepeatedToggle?.let {
                        viewModel.updateBlockRepeated(it)
                        pendingBlockRepeatedToggle = null
                    }
                    pendingBlockNotCalledToggle?.let {
                        viewModel.updateBlockNotCalled(it)
                        pendingBlockNotCalledToggle = null
                    }
                    pendingBlockRejectedToggle?.let {
                        viewModel.updateBlockRejected(it)
                        pendingBlockRejectedToggle = null
                    }
                    pendingAllowRepeatedToggle?.let {
                        viewModel.updateAllowRepeated(it)
                        pendingAllowRepeatedToggle = null
                    }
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
        AllowRepeatedCallsSection(
            allowRepeated = uiState.allowRepeated,
            onAllowRepeatedChange = { enabled ->
                if (enabled && !callLogPermissionGranted) {
                    pendingAllowRepeatedToggle = true
                    showReadCallLogRationale = true
                } else {
                    pendingAllowRepeatedToggle = null
                    viewModel.updateAllowRepeated(enabled)
                }
            },
            allowRepeatedCallCount = allowRepeatedCallCount,
            onAllowRepeatedCallCountChange = { allowRepeatedCallCount = it },
            onAllowRepeatedCallCountChangeFinished = { viewModel.updateAllowRepeatedCallCount(allowRepeatedCallCount) },
            allowRepeatedWindowMinutes = allowRepeatedWindowMinutes,
            onAllowRepeatedWindowMinutesChange = { allowRepeatedWindowMinutes = it },
            onAllowRepeatedWindowMinutesChangeFinished = { viewModel.updateAllowRepeatedCallWindowMinutes(allowRepeatedWindowMinutes) },
            callLogPermissionGranted = callLogPermissionGranted,
            onRequestCallLogPermission = { showReadCallLogRationale = true },
        )

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.blocking_rules_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        BlockingRulesSection(
            blockAll = uiState.blockAll,
            blockAllUntil = uiState.blockAllUntil,
            onBlockAllChange = { viewModel.onBlockAllChanged(it, Long.MAX_VALUE) },
            blockWhenDnd = uiState.blockWhenDnd,
            onBlockWhenDndChange = { enabled ->
                if (enabled && !dndAccessGranted) {
                    pendingDndToggle = true
                    showDndAccessRationale = true
                } else {
                    pendingDndToggle = null
                    viewModel.updateBlockWhenDnd(enabled)
                }
            },
            blockWhenDndOnlyAlarmsOrSilent = uiState.blockWhenDndOnlyAlarmsOrSilent,
            onBlockWhenDndOnlyAlarmsOrSilentChange = { viewModel.updateBlockWhenDndOnlyAlarmsOrSilent(it) },
            dndAccessGranted = dndAccessGranted,
            onRequestDndAccess = { showDndAccessRationale = true },
            blockUnknown = uiState.blockUnknown,
            onBlockUnknownChange = { enabled ->
                if (enabled && !contactsPermissionGranted) {
                    pendingUnknownToggle = true
                    showReadContactsPermissionRationale = true
                } else {
                    pendingUnknownToggle = null
                    viewModel.updateBlockUnknown(enabled)
                }
            },
            blockHidden = uiState.blockHidden,
            onBlockHiddenChange = { viewModel.updateBlockHidden(it) },
            blockGroups = uiState.blockGroups,
            onBlockGroupsChange = { enabled ->
                if (enabled && !contactsPermissionGranted) {
                    pendingGroupsToggle = true
                    showReadContactsPermissionRationale = true
                } else {
                    pendingGroupsToggle = null
                    viewModel.updateBlockGroups(enabled)
                }
            },
            blockedGroupIds = uiState.blockedGroupIds,
            onBlockedGroupIdsChange = { viewModel.updateBlockedGroupIds(it) },
            blockInternational = uiState.blockInternational,
            onBlockInternationalChange = { enabled ->
                viewModel.updateBlockInternational(enabled)
                if (enabled && uiState.allowedCountryIsos.isEmpty() && uiState.defaultCountryIso.isNotEmpty()) {
                    viewModel.updateAllowedCountryIsos(uiState.defaultCountryIso)
                }
            },
            allowedCountryIsos = uiState.allowedCountryIsos,
            onAllowedCountryIsosChange = { viewModel.updateAllowedCountryIsos(it) },
            contactGroups = contactGroups,
            contactsPermissionGranted = contactsPermissionGranted,
            onRequestContactsPermission = { showReadContactsPermissionRationale = true },
            getCountryName = viewModel::getCountryName,
            onShowGroupDialog = { showGroupDialog = true },
            onShowCountryDialog = { showCountryDialog = true },
        )

        Spacer(Modifier.height(12.dp))

        CallLogRulesSection(
            blockNotCalled = uiState.blockNotCalled,
            onBlockNotCalledChange = { enabled ->
                if (enabled && !callLogPermissionGranted) {
                    pendingBlockNotCalledToggle = true
                    showReadCallLogRationale = true
                } else {
                    pendingBlockNotCalledToggle = null
                    viewModel.updateBlockNotCalled(enabled)
                }
            },
            notCalledWindowDays = notCalledWindowDays,
            onNotCalledWindowDaysChange = { notCalledWindowDays = it },
            onNotCalledWindowDaysChangeFinished = { viewModel.updateNotCalledWindowDays(notCalledWindowDays) },
            blockRejected = uiState.blockRejected,
            onBlockRejectedChange = { enabled ->
                if (enabled && !callLogPermissionGranted) {
                    pendingBlockRejectedToggle = true
                    showReadCallLogRationale = true
                } else {
                    pendingBlockRejectedToggle = null
                    viewModel.updateBlockRejected(enabled)
                }
            },
            rejectedWindowDays = rejectedWindowDays,
            onRejectedWindowDaysChange = { rejectedWindowDays = it },
            onRejectedWindowDaysChangeFinished = { viewModel.updateRejectedWindowDays(rejectedWindowDays) },
            blockRepeated = uiState.blockRepeated,
            onBlockRepeatedChange = { enabled ->
                if (enabled && !callLogPermissionGranted) {
                    pendingBlockRepeatedToggle = true
                    showReadCallLogRationale = true
                } else {
                    pendingBlockRepeatedToggle = null
                    viewModel.updateBlockRepeated(enabled)
                }
            },
            repeatedCallCount = repeatedCallCount,
            onRepeatedCallCountChange = { repeatedCallCount = it },
            onRepeatedCallCountChangeFinished = { viewModel.updateRepeatedCallCount(repeatedCallCount) },
            repeatedCallWindowMinutes = repeatedCallWindowMinutes,
            onRepeatedCallWindowMinutesChange = { repeatedCallWindowMinutes = it },
            onRepeatedCallWindowMinutesChangeFinished = { viewModel.updateRepeatedCallWindowMinutes(repeatedCallWindowMinutes) },
            callLogPermissionGranted = callLogPermissionGranted,
            onRequestCallLogPermission = { showReadCallLogRationale = true },
        )

        Spacer(Modifier.height(12.dp))

        ScheduleRulesSection(
            scheduleRules = scheduleRules,
            isRuleActive = viewModel::isScheduleRuleActive,
            onAddRule = { editingScheduleRule = null; showScheduleRuleDialog = true },
            onEditRule = { editingScheduleRule = it; showScheduleRuleDialog = true },
            onRemoveRule = viewModel::removeScheduleRule,
        )
    }

    if (showDndAccessRationale) {
        DndAccessRationaleDialog(
            onConfirm = {
                showDndAccessRationale = false
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            },
            onDismiss = {
                showDndAccessRationale = false
                pendingDndToggle = null
            },
        )
    }

    if (showReadContactsPermissionRationale) {
        ContactsPermissionRationaleDialog(
            onConfirm = {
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
            },
            onDismiss = {
                showReadContactsPermissionRationale = false
                pendingUnknownToggle = null
                pendingGroupsToggle = null
            },
        )
    }

    if (showReadCallLogRationale) {
        CallLogPermissionRationaleDialog(
            onConfirm = {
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
            },
            onDismiss = {
                showReadCallLogRationale = false
                pendingBlockRepeatedToggle = null
                pendingBlockNotCalledToggle = null
                pendingBlockRejectedToggle = null
                pendingAllowRepeatedToggle = null
            },
        )
    }

    if (showCountryDialog) {
        CountryPickerDialog(
            title = stringResource(R.string.select_allowed_countries),
            getCountryName = viewModel::getCountryName,
            mode = CountryPickerMode.Multi(
                selectedIsos = uiState.allowedCountryIsos.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet(),
                onSave = { isos ->
                    viewModel.updateAllowedCountryIsos(isos.joinToString(","))
                    showCountryDialog = false
                },
                lockedIsos = if (uiState.defaultCountryIso.isNotEmpty()) setOf(uiState.defaultCountryIso) else emptySet()
            ),
            onDismiss = { showCountryDialog = false },
        )
    }

    if (showGroupDialog) {
        GroupSelectionDialog(
            groups = contactGroups,
            selectedIds = uiState.blockedGroupIds.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { it.toLongOrNull() }
                .toSet(),
            onSave = { ids ->
                viewModel.updateBlockedGroupIds(ids.joinToString(","))
                showGroupDialog = false
            },
            onDismiss = { showGroupDialog = false },
        )
    }

    if (showScheduleRuleDialog) {
        ScheduleRuleDialog(
            initialRule = editingScheduleRule,
            onDismiss = {
                showScheduleRuleDialog = false
                editingScheduleRule = null
            },
            onConfirm = { rule ->
                if (editingScheduleRule != null) {
                    viewModel.updateScheduleRule(rule)
                } else {
                    viewModel.addScheduleRule(rule)
                }
                showScheduleRuleDialog = false
                editingScheduleRule = null
            }
        )
    }
}
