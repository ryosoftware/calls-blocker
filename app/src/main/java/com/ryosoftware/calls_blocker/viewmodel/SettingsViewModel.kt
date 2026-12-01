package com.ryosoftware.calls_blocker.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.ryosoftware.calls_blocker.data.BackupManager
import com.ryosoftware.calls_blocker.data.ContactGroup
import com.ryosoftware.calls_blocker.data.Country
import com.ryosoftware.calls_blocker.data.CountryNameProvider
import com.ryosoftware.calls_blocker.data.SettingsManager
import com.ryosoftware.calls_blocker.data.db.NumberDao
import com.ryosoftware.calls_blocker.data.fetchContactGroups
import com.ryosoftware.calls_blocker.data.db.Action
import com.ryosoftware.calls_blocker.data.db.Direction
import com.ryosoftware.calls_blocker.data.db.Type
import com.ryosoftware.calls_blocker.data.importexport.CommaSeparatedImporter
import com.ryosoftware.calls_blocker.data.importexport.ImportOptions
import com.ryosoftware.calls_blocker.data.importexport.ImportResult
import com.ryosoftware.calls_blocker.data.importexport.ImportStatus
import com.ryosoftware.calls_blocker.data.db.ScheduleRule
import com.ryosoftware.calls_blocker.data.repository.HistoryRepository
import com.ryosoftware.calls_blocker.data.repository.NumberRepository
import com.ryosoftware.calls_blocker.data.repository.ScheduleRuleRepository
import com.ryosoftware.calls_blocker.service.callsblocker.Logic
import com.ryosoftware.calls_blocker.data.db.Reason
import com.ryosoftware.calls_blocker.service.callsblocker.DIRECTION_PARAM
import com.ryosoftware.calls_blocker.service.callsblocker.PostServiceWorker
import com.ryosoftware.calls_blocker.service.callsblocker.REASON_PARAM
import com.ryosoftware.calls_blocker.service.callsblocker.TESTING_PURPOSES_PARAM
import com.ryosoftware.calls_blocker.service.callsblocker.TIME_PARAM
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

sealed interface BackupEvent {
    data object Success : BackupEvent
    data object ExportSuccess : BackupEvent
    data object RestoreSuccess : BackupEvent
    data class Error(val message: String) : BackupEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsManager: SettingsManager,
    private val backupManager: BackupManager,
    @param:ApplicationContext private val context: Context,
    private val countryNameProvider: CountryNameProvider,
    private val scheduleRuleRepository: ScheduleRuleRepository,
    private val numberRepository: NumberRepository,
    private val historyRepository: HistoryRepository,
    private val numberDao: NumberDao,
    val logger: com.ryosoftware.calls_blocker.Logger,
) : ViewModel() {

    companion object {
        private const val ROLE_SERVICE = "role"
        private const val ROLE_CALL_SCREENING = "android.app.role.CALL_SCREENING"
    }

    val scheduleRules: StateFlow<List<ScheduleRule>> = scheduleRuleRepository.rules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isScreeningEnabled = MutableStateFlow(false)
    val isScreeningEnabled: StateFlow<Boolean> = _isScreeningEnabled.asStateFlow()

    private val _backupEvent = MutableSharedFlow<BackupEvent>()
    val backupEvent: SharedFlow<BackupEvent> = _backupEvent.asSharedFlow()

    @Inject
    lateinit var callScreeningLogic: Logic

    var isLoggingToFile by settingsManager::isLoggingToFile
    var blockUnknown by settingsManager::blockUnknown
    var blockHidden by settingsManager::blockHidden
    var blockAll by settingsManager::blockAll

    var blockAllUntil by settingsManager::blockAllUntil
    var blockWhenDnd by settingsManager::blockWhenDnd
    var blockWhenDndPaused by settingsManager::blockWhenDndPaused
    var blockWhenDndOnlyAlarmsOrSilent by settingsManager::blockWhenDndOnlyAlarmsOrSilent
    var scheduleBlockingPausedUntil by settingsManager::scheduleBlockingPausedUntil
    var blockInternational by settingsManager::blockInternational
    var allowedCountryIsos by settingsManager::allowedCountryIsos
    var contactsPermissionRequested by settingsManager::contactsPermissionRequested
    var callsLogPermissionRequested by settingsManager::callsLogPermissionRequested
    var notificationsPermissionRequested by settingsManager::notificationsPermissionRequested
    var skipCallLog by settingsManager::skipCallLog
    var skipMissedCallNotification by settingsManager::skipMissedCallNotification
    var silenceInsteadOfHangup by settingsManager::silenceInsteadOfHangup
    var defaultCountryIso by settingsManager::defaultCountryIso

    fun checkScreeningStatus() {
        viewModelScope.launch {
            _isScreeningEnabled.value = isRoleHeld()
        }
    }

    fun createRequestRoleIntent(): Intent? {
        val roleManager = context.getSystemService(ROLE_SERVICE) as? android.app.role.RoleManager
        return roleManager?.createRequestRoleIntent(ROLE_CALL_SCREENING)
    }

    private fun isRoleHeld(): Boolean {
        val roleManager = context.getSystemService(ROLE_SERVICE) as? android.app.role.RoleManager
        return roleManager?.isRoleHeld(ROLE_CALL_SCREENING) == true
    }

    var blockGroups by settingsManager::blockGroups
    var blockedGroupIds by settingsManager::blockedGroupIds
    var blockRepeated by settingsManager::blockRepeated
    var repeatedCallCount by settingsManager::repeatedCallCount
    var repeatedCallWindowMinutes by settingsManager::repeatedCallWindowMinutes
    var allowRepeated by settingsManager::allowRepeated
    var allowRepeatedCallCount by settingsManager::allowRepeatedCallCount
    var allowRepeatedCallWindowMinutes by settingsManager::allowRepeatedCallWindowMinutes
    var blockNotCalled by settingsManager::blockNotCalled
    var notCalledWindowDays by settingsManager::notCalledWindowDays
    var blockRejected by settingsManager::blockRejected
    var rejectedWindowDays by settingsManager::rejectedWindowDays
    var historyRetentionDays by settingsManager::historyRetentionDays

    fun updateHistoryRetentionDays(days: Int) {
        settingsManager.historyRetentionDays = days
        viewModelScope.launch {
            historyRepository.prune(days)
        }
    }
    var notifyBlockedCallsByExactCoincidence by settingsManager::notifyBlockedCallsByExactCoincidence
    var notifyBlockedCallsByPrefix by settingsManager::notifyBlockedCallsByPrefix
    var notifySuggestionsFromContacts by settingsManager::notifySuggestionsFromContacts
    var findMyPhoneEnabled by settingsManager::findMyPhoneEnabled
    var findMyPhonePhoneNumbers by settingsManager::findMyPhonePhoneNumbers
    var findMyPhoneCallCount by settingsManager::findMyPhoneCallCount
    var findMyPhoneWindowMinutes by settingsManager::findMyPhoneWindowMinutes
    var findMyPhoneRingtoneUri by settingsManager::findMyPhoneRingtoneUri
    var findMyPhoneVibrationPattern by settingsManager::findMyPhoneVibrationPattern

    fun isInScheduleBlock(): Boolean = scheduleRuleRepository.isInScheduleBlock()

    fun isDndActive(): Boolean = settingsManager.isDndActive()

    fun shouldBlockDueToDnd(): Boolean = settingsManager.shouldBlockDueToDnd()

    fun shouldBlockDueToSchedule(): Boolean =
        settingsManager.shouldBlockDueToSchedule(scheduleRuleRepository.isInScheduleBlock())

    fun isScheduleRuleActive(rule: ScheduleRule): Boolean =
        scheduleRuleRepository.isRuleActive(rule) && !settingsManager.isScheduleBlockingPaused()

    fun getContactGroups(): List<ContactGroup> = fetchContactGroups(context, context.contentResolver)

    fun getCountryName(country: Country): String =
        countryNameProvider.get(country)

    fun backup(uri: Uri) {
        viewModelScope.launch {
            backupManager.backup(uri)
                .onSuccess { _backupEvent.emit(BackupEvent.Success) }
                .onFailure { _backupEvent.emit(BackupEvent.Error(it.message ?: "Unknown error")) }
        }
    }

    fun restore(uri: Uri) {
        viewModelScope.launch {
            backupManager.restore(uri)
                .onSuccess {
                    numberRepository.refresh()
                    historyRepository.prune(settingsManager.historyRetentionDays)
                    _backupEvent.emit(BackupEvent.RestoreSuccess)
                }
                .onFailure { _backupEvent.emit(BackupEvent.Error(it.message ?: "Unknown error")) }
        }
    }

    fun addScheduleRule(rule: ScheduleRule) {
        viewModelScope.launch { scheduleRuleRepository.add(rule) }
    }

    fun updateScheduleRule(rule: ScheduleRule) {
        viewModelScope.launch { scheduleRuleRepository.update(rule) }
    }

    fun removeScheduleRule(rule: ScheduleRule) {
        viewModelScope.launch { scheduleRuleRepository.remove(rule) }
    }

    suspend fun getPhoneNumberBlockReason(phoneNumber: String): Reason? {
        val (normalizedPhoneNumber, reason) = callScreeningLogic.isCallBlocked(phoneNumber = phoneNumber, testingPurposes = true)

        val isAllowed = (reason in listOf(
            Reason.NONE,
            Reason.WHITELISTED_NUMBER,
            Reason.WHITELISTED_PREFIX,
            Reason.ALLOWED_REPEATED_CALL
        ))

        return if (isAllowed) null else reason
    }

    fun exportBlockedNumbers(uri: Uri) {
        viewModelScope.launch {
            val numbers = numberDao.getAllList()
            CommaSeparatedImporter(logger).export(context, uri, numbers)
            _backupEvent.emit(BackupEvent.ExportSuccess)
        }
    }

    suspend fun countImportEntries(uri: Uri): Int {
        return CommaSeparatedImporter(logger).countEntries(context, uri)
    }

    suspend fun importNumbers(uri: Uri, options: ImportOptions): ImportResult {
        val result = CommaSeparatedImporter(logger).import(context, uri, defaultCountryIso, options)
        val allNumbers = numberDao.getAllList()
        val existingBlockedExact = allNumbers.filter { it.action == Action.BLOCK && it.type == Type.EXACT_COINCIDENCE }.map { it.phoneNumber }.toSet()
        val existingBlockedPrefix = allNumbers.filter { it.action == Action.BLOCK && it.type == Type.PREFIX }.map { it.phoneNumber }.toSet()
        val existingAllowedExact = allNumbers.filter { it.action == Action.ALLOW && it.type == Type.EXACT_COINCIDENCE }.map { it.phoneNumber }.toSet()
        val existingAllowedPrefix = allNumbers.filter { it.action == Action.ALLOW && it.type == Type.PREFIX }.map { it.phoneNumber }.toSet()
        return result.copy(
            entries = result.entries.map { entry ->
                if (entry.status == ImportStatus.New) {
                    val isPrefix = entry.type == Type.PREFIX
                    val inBlocked = if (isPrefix) entry.number in existingBlockedPrefix else entry.number in existingBlockedExact
                    val inAllowed = if (isPrefix) entry.number in existingAllowedPrefix else entry.number in existingAllowedExact
                    when {
                        inBlocked -> entry.copy(status = ImportStatus.AlreadyBlocked)
                        inAllowed -> entry.copy(status = ImportStatus.AlreadyAllowed)
                        else -> entry
                    }
                } else entry
            }
        )
    }

    fun testFindMyPhone() {
        val workerData = workDataOf(
            REASON_PARAM to Reason.FIND_MY_PHONE.code,
            DIRECTION_PARAM to Direction.INCOMING.code,
            TIME_PARAM to System.currentTimeMillis(),
            TESTING_PURPOSES_PARAM to true
        )

        val request = OneTimeWorkRequestBuilder<PostServiceWorker>()
            .setInputData(workerData)
            .setInitialDelay(5, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueue(request)
    }
}
