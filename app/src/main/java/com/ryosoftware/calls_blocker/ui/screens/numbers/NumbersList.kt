package com.ryosoftware.calls_blocker.ui.screens.numbers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.Country
import com.ryosoftware.calls_blocker.data.db.Number
import com.ryosoftware.calls_blocker.ui.theme.EmptyState

@Composable
internal fun NumbersList(
    numbers: List<Number>,
    blockedNumbersCount: Int,
    allowedNumbersCount: Int,
    searchQuery: String,
    selectedIds: Set<Long>,
    findMyPhoneNumbers: Set<String>,
    contentPadding: PaddingValues,
    getCountryName: (Country) -> String,
    onSearchQueryChange: (String) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onEditDescription: (Number) -> Unit,
    onRemove: (Number) -> Unit,
    onCall: (String) -> Unit,
) {
    val context = LocalContext.current
    val multiSelect = selectedIds.isNotEmpty()
    var expandedCardId by remember { mutableStateOf<Long?>(null) }

    BackHandler(enabled = expandedCardId != null) {
        expandedCardId = null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = 16.dp,
                start = 16.dp,
                end = 16.dp,
                bottom = contentPadding.calculateBottomPadding()
            ),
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

        if (blockedNumbersCount + allowedNumbersCount == 0) {
            item {
                EmptyState(
                    icon = Icons.Default.Block,
                    title = stringResource(R.string.numbers_list_empty)
                )
            }
        } else if (searchQuery.isNotBlank() && numbers.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.Search,
                    title = stringResource(R.string.no_results)
                )
            }
        } else {
            items(numbers, key = { it.id }) { number ->
                NumberItem(
                    context = context,
                    number = number,
                    isFindMyPhoneNumber = number.phoneNumber in findMyPhoneNumbers,
                    isSelected = number.id in selectedIds,
                    multiSelect = multiSelect,
                    expanded = expandedCardId == number.id,
                    getCountryName = getCountryName,
                    onLongClick = { onToggleSelection(number.id) },
                    onClick = {
                        if (multiSelect) {
                            onToggleSelection(number.id)
                        } else {
                            expandedCardId = if (expandedCardId == number.id) null else number.id
                        }
                    },
                    onEditDescription = { onEditDescription(number) },
                    onRemove = { onRemove(number) },
                    onCall = onCall,
                )
            }
        }
    }
}
