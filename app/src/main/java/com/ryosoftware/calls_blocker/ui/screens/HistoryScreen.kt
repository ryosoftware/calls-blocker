package com.ryosoftware.calls_blocker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.ryosoftware.calls_blocker.data.db.HistoryEntry
import com.ryosoftware.calls_blocker.ui.components.DeletingDialog
import com.ryosoftware.calls_blocker.ui.rememberCallPhoneNumber
import com.ryosoftware.calls_blocker.ui.screens.history.ActionConfirmDialog
import com.ryosoftware.calls_blocker.ui.screens.history.BlockHiddenDialog
import com.ryosoftware.calls_blocker.ui.screens.history.DeleteEntryDialog
import com.ryosoftware.calls_blocker.ui.screens.history.DeleteSelectedEntriesDialog
import com.ryosoftware.calls_blocker.ui.screens.history.HistoryAction
import com.ryosoftware.calls_blocker.ui.screens.history.HistoryList
import com.ryosoftware.calls_blocker.ui.screens.history.UnblockHiddenDialog
import com.ryosoftware.calls_blocker.viewmodel.HistoryViewModel

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel = hiltViewModel(),
    onMultiSelect: (count: Int, allSelected: Boolean, onClose: () -> Unit, onSelectAll: () -> Unit, onDelete: () -> Unit) -> Unit
) {
    val history by viewModel.history.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val blockedPhoneNumbers by viewModel.blockedPhoneNumbers.collectAsState()
    val allowedPhoneNumbers by viewModel.allowedPhoneNumbers.collectAsState()
    val isDeleting by viewModel.isDeleting.collectAsState()
    val blockHidden by viewModel.blockHidden.collectAsState()
    val onCall = rememberCallPhoneNumber()

    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<Pair<HistoryAction, String>?>(null) }
    var entryToDelete by remember { mutableStateOf<HistoryEntry?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showBlockHiddenConfirm by remember { mutableStateOf(false) }
    var showUnblockHiddenConfirm by remember { mutableStateOf(false) }

    val multiSelect = selectedIds.isNotEmpty()
    val allSelected = multiSelect && selectedIds.size == history.size

    LaunchedEffect(Unit) {
        viewModel.refreshBlockHidden()
    }

    BackHandler(enabled = multiSelect) {
        selectedIds = emptySet()
    }

    LaunchedEffect(selectedIds, history.size) {
        if (multiSelect) {
            onMultiSelect(
                selectedIds.size,
                allSelected,
                { selectedIds = emptySet() },
                { selectedIds = history.map { it.id }.toSet() },
                { showDeleteConfirm = true }
            )
        } else {
            onMultiSelect(0, false, {}, {}, {})
        }
    }

    HistoryList(
        history = history,
        hasMore = hasMore,
        isLoading = isLoading,
        searchQuery = searchQuery,
        selectedIds = selectedIds,
        blockedPhoneNumbers = blockedPhoneNumbers,
        allowedPhoneNumbers = allowedPhoneNumbers,
        blockHidden = blockHidden,
        getCountryName = viewModel::getCountryName,
        onSearchQueryChange = {
            searchQuery = it
            viewModel.setSearchQuery(it)
        },
        onLoadMore = viewModel::loadMore,
        onToggleSelection = { id ->
            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        },
        onBlockHidden = { showBlockHiddenConfirm = true },
        onUnblockHidden = { showUnblockHiddenConfirm = true },
        onBlock = { pendingAction = HistoryAction.BLOCK to it },
        onUnblock = { pendingAction = HistoryAction.UNBLOCK to it },
        onAllow = { pendingAction = HistoryAction.ALLOW to it },
        onUnallow = { pendingAction = HistoryAction.UNALLOW to it },
        onDeleteEntry = { entryToDelete = it },
        onCall = onCall,
    )

    if (showDeleteConfirm) {
        DeleteSelectedEntriesDialog(
            selectedEntries = history.filter { it.id in selectedIds },
            onConfirm = {
                val ids = selectedIds.toList()
                showDeleteConfirm = false
                viewModel.removeEntries(ids)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (isDeleting) {
        DeletingDialog()
    }

    pendingAction?.let { (action, phoneNumber) ->
        ActionConfirmDialog(
            phoneNumber = phoneNumber,
            action = action,
            onConfirm = {
                when (action) {
                    HistoryAction.BLOCK -> viewModel.blockNumber(phoneNumber)
                    HistoryAction.UNBLOCK -> viewModel.unblockNumber(phoneNumber)
                    HistoryAction.ALLOW -> viewModel.allowNumber(phoneNumber)
                    HistoryAction.UNALLOW -> viewModel.unallowNumber(phoneNumber)
                }
                pendingAction = null
            },
            onDismiss = { pendingAction = null },
        )
    }

    entryToDelete?.let { entry ->
        DeleteEntryDialog(
            entry = entry,
            isBlocked = entry.phoneNumber in blockedPhoneNumbers,
            isAllowed = entry.phoneNumber in allowedPhoneNumbers,
            loadSameNumberCount = viewModel::countByPhoneNumber,
            onConfirm = { deleteAllForNumber, alsoRemoveFromNumbers ->
                viewModel.removeEntry(entry, deleteAllForNumber, alsoRemoveFromNumbers)
                entryToDelete = null
            },
            onDismiss = { entryToDelete = null },
        )
    }

    if (showBlockHiddenConfirm) {
        BlockHiddenDialog(
            onConfirm = {
                viewModel.updateBlockHidden(true)
                showBlockHiddenConfirm = false
            },
            onDismiss = { showBlockHiddenConfirm = false },
        )
    }

    if (showUnblockHiddenConfirm) {
        UnblockHiddenDialog(
            onConfirm = {
                viewModel.updateBlockHidden(false)
                showUnblockHiddenConfirm = false
            },
            onDismiss = { showUnblockHiddenConfirm = false },
        )
    }
}
