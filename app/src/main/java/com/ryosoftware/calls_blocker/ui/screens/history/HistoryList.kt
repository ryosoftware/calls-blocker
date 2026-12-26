package com.ryosoftware.calls_blocker.ui.screens.history

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.Country
import com.ryosoftware.calls_blocker.data.db.HistoryEntry
import com.ryosoftware.calls_blocker.data.db.Reason
import com.ryosoftware.calls_blocker.ui.theme.EmptyState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

private sealed interface HistoryHeader {
    data object Today : HistoryHeader
    data object Yesterday : HistoryHeader
    data object ThisWeek : HistoryHeader
    data object ThisMonth : HistoryHeader
    data class Month(val year: Int, val month: Int) : HistoryHeader
}

private sealed interface HistoryListItem {
    data class Header(val header: HistoryHeader, val callsCount: Int, val blockedCallsCount: Int) : HistoryListItem
    data class Entry(val entry: HistoryEntry) : HistoryListItem
}

private fun getHistoryHeader(timestamp: Long, today: LocalDate): HistoryHeader {
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    if (date == today) return HistoryHeader.Today
    if (date == today.minusDays(1)) return HistoryHeader.Yesterday

    val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val startOfWeek = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    val endOfWeek = startOfWeek.plusDays(6)

    if (date in startOfWeek..endOfWeek) return HistoryHeader.ThisWeek

    if (date.year == today.year && date.month == today.month) return HistoryHeader.ThisMonth

    return HistoryHeader.Month(date.year, date.monthValue)
}

@SuppressLint("LocalContextResourcesRead")
@Composable
internal fun HistoryList(
    history: List<HistoryEntry>,
    hasMore: Boolean,
    isLoading: Boolean,
    searchQuery: String,
    selectedIds: Set<Long>,
    blockedPhoneNumbers: Set<String>,
    allowedPhoneNumbers: Set<String>,
    blockHidden: Boolean,
    getCountryName: (Country) -> String,
    onSearchQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit,
    onToggleSelection: (Long) -> Unit,
    onBlockHidden: () -> Unit,
    onUnblockHidden: () -> Unit,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onAllow: (String) -> Unit,
    onUnallow: (String) -> Unit,
    onDeleteEntry: (HistoryEntry) -> Unit,
    onCall: (String) -> Unit,
) {
    val monthNames = stringArrayResource(R.array.month_names)
    val today = remember { LocalDate.now() }
    var expandedEntryId by remember { mutableStateOf<Long?>(null) }
    var collapsedHeaders by remember { mutableStateOf(setOf<HistoryHeader>()) }

    val multiSelect = selectedIds.isNotEmpty()

    BackHandler(enabled = expandedEntryId != null) {
        expandedEntryId = null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.search_numbers_hint)) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isLoading && history.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (history.isEmpty()) {
                item {
                    EmptyState(
                        icon = if (searchQuery.isBlank()) Icons.Default.History else Icons.Default.Search,
                        title = stringResource(if (searchQuery.isBlank()) R.string.history_empty else R.string.no_results)
                    )
                }
            } else {
                val groupedItems = buildList {
                    val byHeader = history.groupBy { getHistoryHeader(it.timeStamp, today) }

                    fun addGroup(header: HistoryHeader) {
                        val entries = byHeader[header] ?: return
                        val blockedCallsCount = entries.count {
                            it.reason != Reason.NONE &&
                            it.reason != Reason.WHITELISTED_NUMBER &&
                            it.reason != Reason.WHITELISTED_PREFIX &&
                            it.reason != Reason.ALLOWED_REPEATED_CALL
                        }
                        add(HistoryListItem.Header(header, entries.size, blockedCallsCount))
                        if (header !in collapsedHeaders) {
                            entries.forEach { add(HistoryListItem.Entry(it)) }
                        }
                    }

                    addGroup(HistoryHeader.Today)
                    addGroup(HistoryHeader.Yesterday)
                    addGroup(HistoryHeader.ThisWeek)
                    addGroup(HistoryHeader.ThisMonth)

                    byHeader.keys
                        .filterIsInstance<HistoryHeader.Month>()
                        .sortedByDescending { it.year * 100 + it.month }
                        .forEach { addGroup(it) }
                }

                items(groupedItems, key = {
                    when (it) {
                        is HistoryListItem.Header -> when (val h = it.header) {
                            is HistoryHeader.Today -> "header_today"
                            is HistoryHeader.Yesterday -> "header_yesterday"
                            is HistoryHeader.ThisWeek -> "header_this_week"
                            is HistoryHeader.ThisMonth -> "header_this_month"
                            is HistoryHeader.Month -> "header_month_${h.year}_${h.month}"
                        }
                        is HistoryListItem.Entry -> it.entry.id
                    }
                }) { item ->
                    when (item) {
                        is HistoryListItem.Header -> {
                            val collapsed = item.header in collapsedHeaders
                            val callsString = pluralStringResource(R.plurals.calls, item.callsCount, item.callsCount)
                            val blockedString = when {
                                item.blockedCallsCount == 0 -> stringResource(R.string.no_blocked_calls)
                                item.blockedCallsCount == item.callsCount -> stringResource(R.string.all_calls_blocked)
                                else -> pluralStringResource(R.plurals.blocked_calls, item.blockedCallsCount, item.blockedCallsCount)
                            }
                            val headerText = when (val historyHeader = item.header) {
                                HistoryHeader.Today -> stringResource(R.string.history_header_today, callsString)
                                HistoryHeader.Yesterday -> stringResource(R.string.history_header_yesterday, callsString)
                                HistoryHeader.ThisWeek -> stringResource(R.string.history_header_this_week, callsString)
                                HistoryHeader.ThisMonth -> stringResource(R.string.history_header_this_month, callsString)
                                is HistoryHeader.Month -> {
                                    val monthName = remember(historyHeader.month) { monthNames[historyHeader.month - 1] }
                                    if (historyHeader.year == today.year) {
                                        stringResource(R.string.history_header_month_without_year, callsString, monthName)
                                    } else {
                                        stringResource(R.string.history_header_month_with_year, callsString, monthName, historyHeader.year)
                                    }
                                }
                            }
                            val text = stringResource(R.string.calls_and_blocked_calls, headerText, blockedString)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        collapsedHeaders = if (collapsed) { collapsedHeaders - item.header }
                                                           else { collapsedHeaders + item.header }
                                    }
                                    .padding(top = 16.dp, bottom = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )

                                Spacer(Modifier.width(4.dp))

                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        is HistoryListItem.Entry -> HistoryItem(
                            context = LocalContext.current,
                            entry = item.entry,
                            getCountryName = getCountryName,
                            isBlocked = item.entry.phoneNumber in blockedPhoneNumbers,
                            isAllowed = item.entry.phoneNumber in allowedPhoneNumbers,
                            isSelected = item.entry.id in selectedIds,
                            multiSelect = multiSelect,
                            expanded = expandedEntryId == item.entry.id,
                            blockHidden = blockHidden,
                            onBlockHidden = onBlockHidden,
                            onUnblockHidden = onUnblockHidden,
                            onLongClick = { onToggleSelection(item.entry.id) },
                            onClick = {
                                if (multiSelect) {
                                    onToggleSelection(item.entry.id)
                                } else {
                                    expandedEntryId = if (expandedEntryId == item.entry.id) null else item.entry.id
                                }
                            },
                            onBlock = { onBlock(item.entry.phoneNumber) },
                            onUnblock = { onUnblock(item.entry.phoneNumber) },
                            onAllow = { onAllow(item.entry.phoneNumber) },
                            onUnallow = { onUnallow(item.entry.phoneNumber) },
                            onDelete = { onDeleteEntry(item.entry) },
                            onCall = onCall,
                        )
                    }
                }

                if (hasMore) {
                    item(key = "load_more") {
                        if (isLoading) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        } else {
                            OutlinedButton(
                                onClick = onLoadMore,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.load_more))
                            }
                        }
                    }
                }
            }
        }
    }
}
