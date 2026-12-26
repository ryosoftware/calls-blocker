package com.ryosoftware.calls_blocker.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.ryosoftware.calls_blocker.Main.Companion.hasReadCallLogPermission
import com.ryosoftware.calls_blocker.data.CountryNameProvider
import com.ryosoftware.calls_blocker.data.db.Action
import com.ryosoftware.calls_blocker.data.db.Number
import com.ryosoftware.calls_blocker.data.db.Type
import com.ryosoftware.calls_blocker.ui.components.DeletingDialog
import com.ryosoftware.calls_blocker.ui.rememberCallPhoneNumber
import com.ryosoftware.calls_blocker.ui.screens.numbers.DeleteSelectedNumbersDialog
import com.ryosoftware.calls_blocker.ui.screens.numbers.EditDescriptionDialog
import com.ryosoftware.calls_blocker.ui.screens.numbers.NumbersFab
import com.ryosoftware.calls_blocker.ui.screens.numbers.NumbersList
import com.ryosoftware.calls_blocker.ui.screens.numbers.RemoveNumberDialog
import com.ryosoftware.calls_blocker.viewmodel.NumbersViewModel
import kotlinx.coroutines.launch

@Composable
fun NumbersListScreen(
    viewModel: NumbersViewModel = hiltViewModel(),
    countryNameProvider: CountryNameProvider,
    onMultiSelect: (Int, Boolean, () -> Unit, () -> Unit, () -> Unit) -> Unit = { _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onCall = rememberCallPhoneNumber()
    val blockedNumbersCount by viewModel.blockedNumbersCount.collectAsState()
    val allowedNumbersCount by viewModel.allowedNumbersCount.collectAsState()
    val manualBlocks by viewModel.incomingExactBlocks.collectAsState()
    val prefixBlocks by viewModel.incomingPrefixBlocks.collectAsState()
    val allowedExact by viewModel.incomingExactAllows.collectAsState()
    val allowedPrefix by viewModel.incomingPrefixAllows.collectAsState()
    val addNumberError by viewModel.addNumberError.collectAsState()
    val findMyPhoneNumbers by viewModel.findMyPhoneNumbers.collectAsState()
    val defaultCountryIso by viewModel.defaultCountryIso.collectAsState()
    val isDeleting by viewModel.isDeleting.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showCallLogPicker by remember { mutableStateOf(false) }
    var speedDialExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingEditDescription by remember { mutableStateOf<Number?>(null) }
    var pendingRemoveEntry by remember { mutableStateOf<Number?>(null) }

    val blockedExactNumbers = remember(manualBlocks) {
        manualBlocks.filter { it.type == Type.EXACT_COINCIDENCE }.map { it.phoneNumber }.toSet()
    }
    val allowedExactNumbers = remember(allowedExact) {
        allowedExact.filter { it.type == Type.EXACT_COINCIDENCE }.map { it.phoneNumber }.toSet()
    }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showCallLogPicker = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshFromSettings()
    }

    LaunchedEffect(isDeleting) {
        if (!isDeleting && selectedIds.isNotEmpty()) {
            selectedIds = emptySet()
        }
    }

    val filteredManual = remember(searchQuery, manualBlocks) {
        if (searchQuery.isBlank()) manualBlocks
        else manualBlocks.filter { it.phoneNumber.contains(searchQuery) || it.description.contains(searchQuery, ignoreCase = true) }
    }
    val filteredPrefix = remember(searchQuery, prefixBlocks) {
        if (searchQuery.isBlank()) prefixBlocks
        else prefixBlocks.filter { it.phoneNumber.contains(searchQuery) || it.description.contains(searchQuery, ignoreCase = true) }
    }
    val filteredAllowedExact = remember(searchQuery, allowedExact) {
        if (searchQuery.isBlank()) allowedExact
        else allowedExact.filter { it.phoneNumber.contains(searchQuery) || it.description.contains(searchQuery, ignoreCase = true) }
    }
    val filteredAllowedPrefix = remember(searchQuery, allowedPrefix) {
        if (searchQuery.isBlank()) allowedPrefix
        else allowedPrefix.filter { it.phoneNumber.contains(searchQuery) || it.description.contains(searchQuery, ignoreCase = true) }
    }

    val allFiltered = remember(searchQuery, filteredManual, filteredPrefix, filteredAllowedExact, filteredAllowedPrefix) {
        (filteredManual + filteredPrefix + filteredAllowedExact + filteredAllowedPrefix)
            .sortedBy { it.phoneNumber }
    }
    val multiSelect = selectedIds.isNotEmpty()
    val allSelected = multiSelect && selectedIds.size == allFiltered.size

    BackHandler(enabled = speedDialExpanded) {
        speedDialExpanded = false
    }

    LaunchedEffect(selectedIds, allFiltered.size) {
        if (multiSelect) {
            onMultiSelect(
                selectedIds.size,
                allSelected,
                { selectedIds = emptySet() },
                { selectedIds = allFiltered.map { it.id }.toSet() },
                { showDeleteConfirm = true }
            )
        } else {
            onMultiSelect(0, false, {}, {}, {})
        }
    }

    Scaffold(
        floatingActionButton = {
            NumbersFab(
                expanded = speedDialExpanded,
                onExpandedChange = { speedDialExpanded = it },
                onAddManually = {
                    speedDialExpanded = false
                    showAddDialog = true
                },
                onAddFromCallLog = {
                    speedDialExpanded = false
                    if (context.hasReadCallLogPermission()) {
                        showCallLogPicker = true
                    } else {
                        callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
                    }
                },
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            NumbersList(
                numbers = allFiltered,
                blockedNumbersCount = blockedNumbersCount,
                allowedNumbersCount = allowedNumbersCount,
                searchQuery = searchQuery,
                selectedIds = selectedIds,
                findMyPhoneNumbers = findMyPhoneNumbers,
                contentPadding = padding,
                getCountryName = viewModel::getCountryName,
                onSearchQueryChange = { searchQuery = it },
                onToggleSelection = { id ->
                    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                },
                onEditDescription = { pendingEditDescription = it },
                onRemove = { pendingRemoveEntry = it },
                onCall = onCall,
            )
        }
    }

    if (showDeleteConfirm) {
        DeleteSelectedNumbersDialog(
            selectedNumbers = allFiltered.filter { it.id in selectedIds },
            onConfirm = {
                val ids = selectedIds.toList()
                showDeleteConfirm = false
                viewModel.removeEntries(ids)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    pendingRemoveEntry?.let { entry ->
        RemoveNumberDialog(
            entry = entry,
            onConfirm = {
                pendingRemoveEntry = null
                viewModel.removeNumber(entry)
            },
            onDismiss = { pendingRemoveEntry = null },
        )
    }

    pendingEditDescription?.let { entry ->
        EditDescriptionDialog(
            entry = entry,
            onSave = { description ->
                viewModel.updateDescription(entry.copy(description = description))
                pendingEditDescription = null
            },
            onDismiss = { pendingEditDescription = null },
        )
    }

    if (isDeleting) {
        DeletingDialog()
    }

    if (showCallLogPicker) {
        CallLogPickerDialog(
            countryNameProvider = countryNameProvider,
            blockedNumbers = blockedExactNumbers,
            allowedNumbers = allowedExactNumbers,
            defaultCountryIso = defaultCountryIso,
            onMultiSelect = { entries, action ->
                if (entries.isNotEmpty()) {
                    val phoneNumbers = entries.map { it.phoneNumber }.distinct()
                    scope.launch {
                        phoneNumbers.forEach { phoneNumber ->
                            when (action) {
                                "block" -> viewModel.addNumber(phoneNumber, "", Action.BLOCK, Type.EXACT_COINCIDENCE)
                                "allow" -> viewModel.addNumber(phoneNumber, "", Action.ALLOW, Type.EXACT_COINCIDENCE)
                            }
                        }
                    }
                }
                showCallLogPicker = false
            },
            onDismiss = { showCallLogPicker = false },
            onRequestCallLogPermission = {
                callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
            }
        )
    }

    if (showAddDialog) {
        AddNumberDialog(
            getCountryName = viewModel::getCountryName,
            defaultCountryIso = defaultCountryIso,
            showBlockType = true,
            showActionSelector = true,
            addNumberError = addNumberError,
            onDismiss = {
                viewModel.clearAddNumberError()
                showAddDialog = false
            },
            onConfirm = { number, description, action, type ->
                scope.launch {
                    if (viewModel.addNumber(number, description, action, type)) {
                        showAddDialog = false
                    }
                }
            }
        )
    }
}
