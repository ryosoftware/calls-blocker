package com.ryosoftware.calls_blocker.data

import android.app.role.RoleManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.content.edit
import com.ryosoftware.calls_blocker.BuildConfig
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.db.Reason
import kotlin.reflect.KProperty

fun String.toVibrationPattern(): LongArray =
    split(",")
        .map { it.trim().toLong() }
        .toLongArray()

class SettingsManager(private val context: Context) {
    companion object {
        private const val PREFS_NAME = "calls_blocker_settings"
        private const val KEY_DEFAULT_COUNTRY_ISO = "default-country-iso"
        private const val KEY_BLOCK_UNKNOWN = "block-unknown"
        private const val KEY_BLOCK_HIDDEN = "block-hidden"
        private const val KEY_BLOCK_ALL = "block-all"
        private const val KEY_BLOCK_ALL_UNTIL = "block-all-until"
        private const val KEY_BLOCK_DND = "block-dnd"
        private const val KEY_BLOCK_DND_PAUSED = "block-dnd-paused"
        private const val KEY_BLOCK_DND_ONLY_ALARMS_OR_SILENT = "block-dnd-only-alarms-or-silent"
        private const val KEY_SCHEDULE_BLOCKING_PAUSED_UNTIL = "schedule-blocking-paused-until"
        private const val KEY_TILE_DISABLED_CAUSES = "tile-disabled-causes"
        private const val KEY_BLOCK_GROUPS = "block-groups"
        private const val KEY_BLOCKED_GROUP_IDS = "blocked-group-ids"
        private const val KEY_BLOCK_INTERNATIONAL = "block-international"
        private const val KEY_ALLOWED_COUNTRY_ISOS = "allowed-country-isos"
        private const val KEY_BLOCK_NOT_CALLED = "block-not-called"
        private const val KEY_BLOCK_NOT_CALLED_WINDOW_DAYS = "block-not-called-window-days"
        private const val KEY_BLOCK_REJECTED = "block-rejected"
        private const val KEY_BLOCK_REJECTED_WINDOW_DAYS = "block-rejected-window-days"
        private const val KEY_NOTIFY_BLOCKED_BY_EXACT = "notify-blocked-by-exact"
        private const val KEY_NOTIFY_BLOCKED_BY_PREFIX = "notify-blocked-by-prefix"
        private const val KEY_NOTIFY_SUGGESTIONS_FROM_CONTACTS = "notify-suggestions-from-contacts"
        private const val KEY_BLOCK_REPEATED = "block-repeated"
        private const val KEY_BLOCK_REPEATED_CALL_COUNT = "block-repeated-count"
        private const val KEY_BLOCK_REPEATED_CALL_WINDOW_MINUTES = "block-repeated-window-minutes"
        private const val KEY_ALLOW_REPEATED = "allow-repeated"
        private const val KEY_ALLOW_REPEATED_CALL_COUNT = "allow-repeated-count"
        private const val KEY_ALLOW_REPEATED_CALL_WINDOW_MINUTES = "allow-repeated-window-minutes"
        private const val KEY_SKIP_CALL_LOG = "skip-call-log"
        private const val KEY_SKIP_MISSED_CALL_NOTIFICATION = "skip-missed-call-notification"
        private const val KEY_SILENCE_INSTEAD_OF_HANGUP = "silence-instead-of-hangup"
        private const val KEY_CONTACTS_PERMISSION_REQUESTED = "contacts-permission-requested"
        private const val KEY_CALLS_LOG_PERMISSION_REQUESTED = "calls-log-permission-requested"
        private const val KEY_NOTIFICATIONS_PERMISSION_REQUESTED = "notifications-permission-requested"
        private const val KEY_FIND_MY_PHONE_ENABLED = "find-my-phone-enabled"
        private const val KEY_FIND_MY_PHONE_NUMBERS = "find-my-phone-numbers"
        private const val KEY_FIND_MY_PHONE_CALL_COUNT = "find-my-phone-call-count"
        private const val KEY_FIND_MY_PHONE_WINDOW_MINUTES = "find-my-phone-window-minutes"
        private const val KEY_FIND_MY_PHONE_RINGTONE_URI = "find-my-phone-ringtone-uri"

        private const val KEY_FIND_MY_PHONE_VIBRATION_PATTERN = "find-my-phone-vibration-pattern"
        private const val KEY_LOGGING_TO_FILE_ENABLED = "logging-to-file"
        private const val KEY_DIALOG_DISMISSED = "screening-dialog-dismissed"
        private const val KEY_LAST_ACTIVE_TAB = "last-active-tab"
        private const val KEY_START_TAB = "start-tab"
        private const val KEY_HISTORY_RETENTION_DAYS = "history-retention-days"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun exportPrefs(): Map<String, Any?> = prefs.all

    fun importPrefs(settings: Map<String, Any?>) {
        prefs.edit {
            for ((key, value) in settings) {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is String -> putString(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    else -> {} // ignore nulls or unsupported types
                }
            }
            apply()
        }
    }

    private class BooleanDelegate(
        private val prefs: SharedPreferences,
        private val key: String,
        private val default: Boolean
    ) {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = prefs.getBoolean(key, default)
        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            prefs.edit { putBoolean(key, value) }
        }
    }

    private class StringDelegate(
        private val prefs: SharedPreferences,
        private val key: String,
        private val default: String
    ) {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): String = prefs.getString(key, default) ?: default
        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            prefs.edit { putString(key, value) }
        }
    }

    private class IntDelegate(
        private val prefs: SharedPreferences,
        private val key: String,
        private val default: Int
    ) {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): Int = prefs.getInt(key, default)
        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            prefs.edit { putInt(key, value) }
        }
    }

    private class LongDelegate(
        private val prefs: SharedPreferences,
        private val key: String,
        private val default: Long
    ) {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): Long = prefs.getLong(key, default)
        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Long) {
            prefs.edit { putLong(key, value) }
        }
    }

    private fun booleanPref(key: String, default: Boolean) = BooleanDelegate(prefs, key, default)
    private fun stringPref(key: String, default: String = "") = StringDelegate(prefs, key, default)
    private fun intPref(key: String, default: Int) = IntDelegate(prefs, key, default)
    private fun longPref(key: String, default: Long) = LongDelegate(prefs, key, default)

    var isLoggingToFile by booleanPref(KEY_LOGGING_TO_FILE_ENABLED, BuildConfig.DEBUG)
    var blockUnknown by booleanPref(KEY_BLOCK_UNKNOWN, false)
    var blockHidden by booleanPref(KEY_BLOCK_HIDDEN, false)
    var blockAll by booleanPref(KEY_BLOCK_ALL, false)
    var blockAllUntil by longPref(KEY_BLOCK_ALL_UNTIL, Long.MAX_VALUE)
    var blockWhenDnd by booleanPref(KEY_BLOCK_DND, false)
    var blockWhenDndPaused by booleanPref(KEY_BLOCK_DND_PAUSED, false)
    var blockWhenDndOnlyAlarmsOrSilent by booleanPref(KEY_BLOCK_DND_ONLY_ALARMS_OR_SILENT, false)
    var scheduleBlockingPausedUntil by longPref(KEY_SCHEDULE_BLOCKING_PAUSED_UNTIL, 0L)
    var tileDisabledCauses by stringPref(KEY_TILE_DISABLED_CAUSES)

    fun temporaryBlockAll(until: Long) {
        blockAllUntil = until
        blockAll = true
    }

    var screeningDialogDismissed by booleanPref(KEY_DIALOG_DISMISSED, false)
    var blockInternational by booleanPref(KEY_BLOCK_INTERNATIONAL, false)
    var allowedCountryIsos by stringPref(KEY_ALLOWED_COUNTRY_ISOS)

    fun getAllowedCountryPhoneCodes(): Set<String> {
        val isos = allowedCountryIsos.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return phoneCodesForIso(isos)
    }

    fun isScreeningActive(): Boolean {
        val roleManager = context.applicationContext.getSystemService(Context.ROLE_SERVICE) as? RoleManager ?: return false
        return roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    fun isDndActive(): Boolean {
        val notificationManager = context.getSystemService(NotificationManager::class.java)

        if (!notificationManager.isNotificationPolicyAccessGranted) {
            return false
        }

        return runCatching {
            val interruptionFilter = notificationManager.currentInterruptionFilter
            interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                interruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        }.getOrDefault(false)
    }

    fun isDndBlockingFilterActive(): Boolean {
        if (!isDndActive()) return false
        if (!blockWhenDndOnlyAlarmsOrSilent) return true

        val interruptionFilter = runCatching {
            context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
        }.getOrDefault(NotificationManager.INTERRUPTION_FILTER_UNKNOWN)

        return interruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE ||
            interruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS
    }

    fun shouldBlockDueToDnd(): Boolean {
        if (!blockWhenDnd) return false
        if (!isDndBlockingFilterActive()) return false

        val dndActive = isDndActive()
        if (blockWhenDndPaused) {
            if (!dndActive) blockWhenDndPaused = false
            return false
        }

        return dndActive
    }

    fun isScheduleBlockingPaused(): Boolean {
        val pausedUntil = scheduleBlockingPausedUntil
        if (pausedUntil <= System.currentTimeMillis()) {
            if (pausedUntil != 0L) scheduleBlockingPausedUntil = 0L
            return false
        }
        return true
    }

    fun shouldBlockDueToSchedule(scheduleActive: Boolean): Boolean {
        if (!scheduleActive) {
            if (scheduleBlockingPausedUntil != 0L) scheduleBlockingPausedUntil = 0L
            return false
        }
        return !isScheduleBlockingPaused()
    }

    fun createRequestRoleIntent(): Intent? {
        val roleManager = context.applicationContext.getSystemService(Context.ROLE_SERVICE) as? RoleManager ?: return null
        return roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
    }

    var lastActiveTab by stringPref(KEY_LAST_ACTIVE_TAB)
    var startTab by stringPref(KEY_START_TAB)
    var contactsPermissionRequested by booleanPref(KEY_CONTACTS_PERMISSION_REQUESTED, false)
    var callsLogPermissionRequested by booleanPref(KEY_CALLS_LOG_PERMISSION_REQUESTED, false)
    var notificationsPermissionRequested by booleanPref(KEY_NOTIFICATIONS_PERMISSION_REQUESTED, false)
    var skipCallLog by booleanPref(KEY_SKIP_CALL_LOG, context.resources.getBoolean(R.bool.skip_call_log_default))
    var skipMissedCallNotification by booleanPref(KEY_SKIP_MISSED_CALL_NOTIFICATION, context.resources.getBoolean(R.bool.skip_missed_call_notification_default))
    var silenceInsteadOfHangup by booleanPref(KEY_SILENCE_INSTEAD_OF_HANGUP, context.resources.getBoolean(R.bool.silence_instead_of_hangup_default))

    var defaultCountryIso by stringPref(KEY_DEFAULT_COUNTRY_ISO)
    var findMyPhoneEnabled by booleanPref(KEY_FIND_MY_PHONE_ENABLED, false)
    var findMyPhonePhoneNumbers by stringPref(KEY_FIND_MY_PHONE_NUMBERS)
    var findMyPhoneCallCount by intPref(KEY_FIND_MY_PHONE_CALL_COUNT, context.resources.getInteger(R.integer.find_my_phone_call_count_default))
    var findMyPhoneWindowMinutes by intPref(KEY_FIND_MY_PHONE_WINDOW_MINUTES, context.resources.getInteger(R.integer.find_my_phone_window_minutes_default))
    var findMyPhoneRingtoneUri by stringPref(KEY_FIND_MY_PHONE_RINGTONE_URI)

    private val defaultFindMyPhoneVibrationPattern by lazy {
        context.resources
            .getIntArray(R.array.find_my_phone_vibration_aggressive)
            .joinToString(",")
    }

    var findMyPhoneVibrationPattern by stringPref(KEY_FIND_MY_PHONE_VIBRATION_PATTERN, defaultFindMyPhoneVibrationPattern)

    var blockGroups by booleanPref(KEY_BLOCK_GROUPS, false)
    var blockedGroupIds by stringPref(KEY_BLOCKED_GROUP_IDS)
    var blockRepeated by booleanPref(KEY_BLOCK_REPEATED, false)
    var repeatedCallCount by intPref(KEY_BLOCK_REPEATED_CALL_COUNT, context.resources.getInteger(R.integer.repeated_call_count_default))
    var repeatedCallWindowMinutes by intPref(KEY_BLOCK_REPEATED_CALL_WINDOW_MINUTES, context.resources.getInteger(R.integer.repeated_call_window_minutes_default))
    var allowRepeated by booleanPref(KEY_ALLOW_REPEATED, false)
    var allowRepeatedCallCount by intPref(KEY_ALLOW_REPEATED_CALL_COUNT, context.resources.getInteger(R.integer.repeated_call_count_default))
    var allowRepeatedCallWindowMinutes by intPref(KEY_ALLOW_REPEATED_CALL_WINDOW_MINUTES, context.resources.getInteger(R.integer.repeated_call_window_minutes_default))
    var blockNotCalled by booleanPref(KEY_BLOCK_NOT_CALLED, false)
    var notCalledWindowDays by intPref(KEY_BLOCK_NOT_CALLED_WINDOW_DAYS, context.resources.getInteger(R.integer.not_called_window_days_default))
    var blockRejected by booleanPref(KEY_BLOCK_REJECTED, false)
    var rejectedWindowDays by intPref(KEY_BLOCK_REJECTED_WINDOW_DAYS, context.resources.getInteger(R.integer.rejected_window_days_default))
    var historyRetentionDays by intPref(KEY_HISTORY_RETENTION_DAYS, context.resources.getInteger(R.integer.history_retention_days_default))
    var notifyBlockedCallsByExactCoincidence by booleanPref(KEY_NOTIFY_BLOCKED_BY_EXACT, context.resources.getBoolean(R.bool.notify_blocked_by_exact_default))
    var notifyBlockedCallsByPrefix by booleanPref(KEY_NOTIFY_BLOCKED_BY_PREFIX, context.resources.getBoolean(R.bool.notify_blocked_by_prefix_default))
    var notifySuggestionsFromContacts by booleanPref(KEY_NOTIFY_SUGGESTIONS_FROM_CONTACTS, context.resources.getBoolean(R.bool.notify_suggestions_from_contacts_default))

    fun shouldNotifyForReason(reason: Reason): Boolean {
        return when (reason) {
            Reason.BLACKLISTED_NUMBER -> notifyBlockedCallsByExactCoincidence
            Reason.BLACKLISTED_PREFIX -> notifyBlockedCallsByPrefix
            else -> true
        }
    }
}
