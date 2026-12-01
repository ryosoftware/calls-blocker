package com.ryosoftware.calls_blocker.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.Country
import com.ryosoftware.calls_blocker.data.CountryNameProvider
import com.ryosoftware.calls_blocker.data.SettingsManager
import com.ryosoftware.calls_blocker.data.db.Action
import com.ryosoftware.calls_blocker.data.db.Type
import com.ryosoftware.calls_blocker.data.db.NumberDao
import com.ryosoftware.calls_blocker.data.db.HistoryEntry
import com.ryosoftware.calls_blocker.data.db.Reason.Companion.toString
import com.ryosoftware.calls_blocker.data.repository.HistoryRepository
import com.ryosoftware.calls_blocker.data.repository.NumberRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repo: HistoryRepository,
    numberDao: NumberDao,
    private val numberRepository: NumberRepository,
    private val countryNameProvider: CountryNameProvider,
    private val settingsManager: SettingsManager,
) : ViewModel() {
    companion object {
        private const val PAGE_SIZE = 100
    }

    private val _blockHidden = MutableStateFlow(settingsManager.blockHidden)
    val blockHidden: StateFlow<Boolean> = _blockHidden.asStateFlow()

    fun updateBlockHidden(value: Boolean) {
        settingsManager.blockHidden = value
        _blockHidden.value = value
    }

    fun refreshBlockHidden() {
        _blockHidden.value = settingsManager.blockHidden
    }

    private val searchQuery = MutableStateFlow("")
    private val loadedCount = MutableStateFlow(PAGE_SIZE)

    private val matchingCount: StateFlow<Int> = searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) repo.countAll() else repo.countSearch(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val history: StateFlow<List<HistoryEntry>> = combine(searchQuery, loadedCount, matchingCount) { query, limit, _ ->
        query to limit
    }
        .mapLatest { (query, limit) ->
            val entries = if (query.isBlank()) {
                repo.getFirst(limit)
            } else {
                repo.searchFirst(query, limit)
            }
            _isLoading.value = false
            entries
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasMore: StateFlow<Boolean> = combine(matchingCount, loadedCount) { total, limit ->
        total > limit
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val blockedPhoneNumbers: StateFlow<Set<String>> = numberDao.getPhoneNumbers(Action.BLOCK)
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val allowedPhoneNumbers: StateFlow<Set<String>> = numberDao.getPhoneNumbers(Action.ALLOW)
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _isDeleting = MutableStateFlow(false)
    val isDeleting: StateFlow<Boolean> = _isDeleting.asStateFlow()

    fun setSearchQuery(query: String) {
        if (searchQuery.value == query) return

        _isLoading.value = true
        loadedCount.value = PAGE_SIZE
        searchQuery.value = query
    }

    fun loadMore() {
        _isLoading.value = true
        loadedCount.value += PAGE_SIZE
    }

    fun removeEntries(ids: List<Long>) {
        viewModelScope.launch {
            _isDeleting.value = true
            try {
                repo.removeEntries(ids)
            } finally {
                _isDeleting.value = false
            }
        }
    }

    fun removeEntry(entry: HistoryEntry, deleteAllFromNumber: Boolean, alsoRemoveFromNumbers: Boolean) {
        viewModelScope.launch {
            _isDeleting.value = true
            try {
                if (deleteAllFromNumber) {
                    repo.removeByPhoneNumber(entry.phoneNumber)
                }
                else {
                    repo.remove(entry)
                }

                if (alsoRemoveFromNumbers) {
                    numberRepository.removeByPhoneNumber(entry.phoneNumber)
                }
            } finally {
                _isDeleting.value = false
            }
        }
    }

    fun blockNumber(phoneNumber: String) {
        viewModelScope.launch {
            numberRepository.add(phoneNumber, "", Action.BLOCK, Type.EXACT_COINCIDENCE)
        }
    }

    fun unblockNumber(phoneNumber: String) {
        viewModelScope.launch {
            numberRepository.removeByPhoneNumber(phoneNumber)
        }
    }

    fun allowNumber(phoneNumber: String) {
        viewModelScope.launch {
            numberRepository.add(phoneNumber, "", Action.ALLOW, Type.EXACT_COINCIDENCE)
        }
    }

    fun unallowNumber(phoneNumber: String) {
        viewModelScope.launch {
            numberRepository.removeByPhoneNumber(phoneNumber)
        }
    }

    suspend fun countByPhoneNumber(phoneNumber: String): Int =
        repo.countByPhoneNumber(phoneNumber)

    fun getCountryName(country: Country): String =
        countryNameProvider.get(country)

    suspend fun exportCsv(context: Context, uri: Uri) {
        withContext(Dispatchers.IO) {
            val entries = repo.getAllList()

            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.bufferedWriter().use { writer ->
                    val headers = listOf(context.getString(R.string.csv_column_phone_number), context.getString(R.string.csv_column_date), context.getString(R.string.csv_column_reason))
                    writer.write(headers.joinToString(",") + "\n")
                    val dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM, Locale.getDefault())
                    for (entry in entries) {
                        val date = dateFormat.format(Date(entry.timeStamp))
                        val reason = entry.reason.toString(context)
                        val escapedPhone = entry.phoneNumber.replace("\"", "\"\"")
                        writer.write("\"$escapedPhone\",$date,$reason\n")
                    }
                }
            }
        }
    }
}
