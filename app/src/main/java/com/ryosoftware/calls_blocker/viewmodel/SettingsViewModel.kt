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

data class SettingsUiState(
    val isLoggingToFile: Boolean,
    val blockUnknown: Boolean,
    val blockHidden: Boolean,
    val blockAll: Boolean,
    val blockAllUntil: Long,
    val blockWhenDnd: Boolean,
    val blockWhenDndPaused: Boolean,
    val blockWhenDndOnlyAlarmsOrSilent: Boolean,
    val scheduleBlockingPausedUntil: Long,
    val blockInternational: Boolean,
    val allowedCountryIsos: String,
    val contactsPermissionRequested: Boolean,
    val callsLogPermissionRequested: Boolean,
    val notificationsPermissionRequested: Boolean,
    val skipCallLog: Boolean,
    val skipMissedCallNotification: Boolean,
    val silenceInsteadOfHangup: Boolean,
    val defaultCountryIso: String,
    val blockGroups: Boolean,
    val blockedGroupIds: String,
    val blockRepeated: Boolean,
    val repeatedCallCount: Int,
    val repeatedCallWindowMinutes: Int,
    val allowRepeated: Boolean,
    val allowRepeatedCallCount: Int,
    val allowRepeatedCallWindowMinutes: Int,
    val blockNotCalled: Boolean,
    val notCalledWindowDays: Int,
    val blockRejected: Boolean,
    val rejectedWindowDays: Int,
    val historyRetentionDays: Int,
    val notifyBlockedCallsByExactCoincidence: Boolean,
    val notifyBlockedCallsByPrefix: Boolean,
    val notifySuggestionsFromContacts: Boolean,
    val findMyPhoneEnabled: Boolean,
    val findMyPhonePhoneNumbers: String,
    val findMyPhoneCallCount: Int,
    val findMyPhoneWindowMinutes: Int,
    val findMyPhoneRingtoneUri: String,
    val findMyPhoneVibrationPattern: String,
)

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

    private val _uiState = MutableStateFlow(snapshot())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private fun snapshot() = SettingsUiState(
        isLoggingToFile = settingsManager.isLoggingToFile,
        blockUnknown = settingsManager.blockUnknown,
        blockHidden = settingsManager.blockHidden,
        blockAll = settingsManager.blockAll,
        blockAllUntil = settingsManager.blockAllUntil,
        blockWhenDnd = settingsManager.blockWhenDnd,
        blockWhenDndPaused = settingsManager.blockWhenDndPaused,
        blockWhenDndOnlyAlarmsOrSilent = settingsManager.blockWhenDndOnlyAlarmsOrSilent,
        scheduleBlockingPausedUntil = settingsManager.scheduleBlockingPausedUntil,
        blockInternational = settingsManager.blockInternational,
        allowedCountryIsos = settingsManager.allowedCountryIsos,
        contactsPermissionRequested = settingsManager.contactsPermissionRequested,
        callsLogPermissionRequested = settingsManager.callsLogPermissionRequested,
        notificationsPermissionRequested = settingsManager.notificationsPermissionRequested,
        skipCallLog = settingsManager.skipCallLog,
        skipMissedCallNotification = settingsManager.skipMissedCallNotification,
        silenceInsteadOfHangup = settingsManager.silenceInsteadOfHangup,
        defaultCountryIso = settingsManager.defaultCountryIso,
        blockGroups = settingsManager.blockGroups,
        blockedGroupIds = settingsManager.blockedGroupIds,
        blockRepeated = settingsManager.blockRepeated,
        repeatedCallCount = settingsManager.repeatedCallCount,
        repeatedCallWindowMinutes = settingsManager.repeatedCallWindowMinutes,
        allowRepeated = settingsManager.allowRepeated,
        allowRepeatedCallCount = settingsManager.allowRepeatedCallCount,
        allowRepeatedCallWindowMinutes = settingsManager.allowRepeatedCallWindowMinutes,
        blockNotCalled = settingsManager.blockNotCalled,
        notCalledWindowDays = settingsManager.notCalledWindowDays,
        blockRejected = settingsManager.blockRejected,
        rejectedWindowDays = settingsManager.rejectedWindowDays,
        historyRetentionDays = settingsManager.historyRetentionDays,
        notifyBlockedCallsByExactCoincidence = settingsManager.notifyBlockedCallsByExactCoincidence,
        notifyBlockedCallsByPrefix = settingsManager.notifyBlockedCallsByPrefix,
        notifySuggestionsFromContacts = settingsManager.notifySuggestionsFromContacts,
        findMyPhoneEnabled = settingsManager.findMyPhoneEnabled,
        findMyPhonePhoneNumbers = settingsManager.findMyPhonePhoneNumbers,
        findMyPhoneCallCount = settingsManager.findMyPhoneCallCount,
        findMyPhoneWindowMinutes = settingsManager.findMyPhoneWindowMinutes,
        findMyPhoneRingtoneUri = settingsManager.findMyPhoneRingtoneUri,
        findMyPhoneVibrationPattern = settingsManager.findMyPhoneVibrationPattern,
    )

    fun refreshUiState() {
        _uiState.value = snapshot()
    }

    fun updateIsLoggingToFile(value: Boolean) {
        settingsManager.isLoggingToFile = value
        refreshUiState()
    }

    fun updateSkipCallLog(value: Boolean) {
        settingsManager.skipCallLog = value
        refreshUiState()
    }

    fun updateSkipMissedCallNotification(value: Boolean) {
        settingsManager.skipMissedCallNotification = value
        refreshUiState()
    }

    fun updateSilenceInsteadOfHangup(value: Boolean) {
        settingsManager.silenceInsteadOfHangup = value
        refreshUiState()
    }

    fun updateDefaultCountryIso(value: String) {
        settingsManager.defaultCountryIso = value
        refreshUiState()
    }

    fun updateNotifyBlockedCallsByExactCoincidence(value: Boolean) {
        settingsManager.notifyBlockedCallsByExactCoincidence = value
        refreshUiState()
    }

    fun updateNotifyBlockedCallsByPrefix(value: Boolean) {
        settingsManager.notifyBlockedCallsByPrefix = value
        refreshUiState()
    }

    fun updateNotifySuggestionsFromContacts(value: Boolean) {
        settingsManager.notifySuggestionsFromContacts = value
        refreshUiState()
    }

    fun updateFindMyPhoneEnabled(value: Boolean) {
        settingsManager.findMyPhoneEnabled = value
        refreshUiState()
    }

    fun updateFindMyPhonePhoneNumbers(value: String) {
        settingsManager.findMyPhonePhoneNumbers = value
        refreshUiState()
    }

    fun updateFindMyPhoneCallCount(value: Int) {
        settingsManager.findMyPhoneCallCount = value
        refreshUiState()
    }

    fun updateFindMyPhoneWindowMinutes(value: Int) {
        settingsManager.findMyPhoneWindowMinutes = value
        refreshUiState()
    }

    fun updateFindMyPhoneRingtoneUri(value: String) {
        settingsManager.findMyPhoneRingtoneUri = value
        refreshUiState()
    }

    fun updateFindMyPhoneVibrationPattern(value: String) {
        settingsManager.findMyPhoneVibrationPattern = value
        refreshUiState()
    }

    fun updateContactsPermissionRequested(value: Boolean) {
        settingsManager.contactsPermissionRequested = value
        refreshUiState()
    }

    fun updateCallsLogPermissionRequested(value: Boolean) {
        settingsManager.callsLogPermissionRequested = value
        refreshUiState()
    }

    fun updateNotificationsPermissionRequested(value: Boolean) {
        settingsManager.notificationsPermissionRequested = value
        refreshUiState()
    }

    fun onBlockAllChanged(blockAll: Boolean, blockAllUntil: Long? = null) {
        settingsManager.blockAll = blockAll
        if (blockAllUntil != null) {
            settingsManager.blockAllUntil = blockAllUntil
        }
        refreshUiState()
    }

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
        refreshUiState()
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
