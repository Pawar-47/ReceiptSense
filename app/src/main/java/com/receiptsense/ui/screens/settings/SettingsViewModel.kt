package com.receiptsense.ui.screens.settings

import android.app.KeyguardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.repository.DeadlineRepository
import com.receiptsense.data.repository.SettingsRepository
import com.receiptsense.domain.model.AppSettings
import com.receiptsense.domain.model.ThemeMode
import com.receiptsense.domain.security.AppLockSession
import com.receiptsense.notifications.AlarmScheduler
import com.receiptsense.notifications.NotificationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val deadlineRepository: DeadlineRepository,
    private val alarmScheduler: AlarmScheduler,
    private val notificationHelper: NotificationHelper,
    private val appLockSession: AppLockSession,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    /** Whether the device has a screen lock for the app lock to defer to. */
    data class AppLockState(
        val deviceSecure: Boolean = true,
        val error: String? = null,
    )

    data class SystemAccessState(
        val notificationsAllowed: Boolean = true,
        val exactAlarmsAllowed: Boolean = true,
    )

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    private val _appLock = MutableStateFlow(AppLockState(deviceSecure = isDeviceSecure()))
    val appLock: StateFlow<AppLockState> = _appLock.asStateFlow()

    private val _systemAccess = MutableStateFlow(
        SystemAccessState(
            notificationsAllowed = notificationHelper.canPost(),
            exactAlarmsAllowed = alarmScheduler.canScheduleExact(),
        ),
    )
    val systemAccess: StateFlow<SystemAccessState> = _systemAccess.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun isDeviceSecure(): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return false
        return keyguard.isDeviceSecure
    }

    fun refreshSystemAccess() {
        _appLock.value = _appLock.value.copy(deviceSecure = isDeviceSecure())
        _systemAccess.value = SystemAccessState(
            notificationsAllowed = notificationHelper.canPost(),
            exactAlarmsAllowed = alarmScheduler.canScheduleExact(),
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.update { it.copy(themeMode = mode) } }
    }

    fun setHighContrast(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.update { it.copy(highContrast = enabled) } }
    }

    fun setComfortableSpacing(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.update { it.copy(comfortableSpacing = enabled) } }
    }

    fun saveUserNameDraft(name: String) {
        viewModelScope.launch { settingsRepository.update { it.copy(userName = name) } }
    }

    fun commitUserName(name: String) {
        val cleaned = name.trim()
        viewModelScope.launch { settingsRepository.update { it.copy(userName = cleaned) } }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { settingsRepository.update { it.copy(defaultCurrency = code) } }
    }

    fun setDefaultReturnDays(days: Int) {
        viewModelScope.launch { settingsRepository.update { it.copy(defaultReturnDays = days.coerceIn(0, 365)) } }
    }

    fun setDefaultWarrantyMonths(months: Int) {
        viewModelScope.launch { settingsRepository.update { it.copy(defaultWarrantyMonths = months.coerceIn(0, 120)) } }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(notificationsEnabled = enabled) }
            deadlineRepository.rescheduleAll()
        }
    }

    fun setReminderOffsets(offsets: List<Int>) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(reminderOffsets = offsets.sortedDescending()) }
            deadlineRepository.rescheduleAll()
        }
    }

    /** "30 days before" and a custom number of days are the same setting. */
    fun addReminderOffset(days: Int) {
        if (days !in 0..365) return
        viewModelScope.launch {
            val current = settingsRepository.current()
            val next = (current.reminderOffsets + days).distinct()
            settingsRepository.update { it.copy(reminderOffsets = next.sortedDescending()) }
            deadlineRepository.rescheduleAll()
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(reminderHour = hour.coerceIn(0, 23), reminderMinute = minute.coerceIn(0, 59))
            }
            deadlineRepository.rescheduleAll()
        }
    }

    /**
     * The app lock defers to the device's own credential check, so it can only be turned on
     * when the device has one. Turning it on keeps this session open — the vault is locked
     * again when the app goes to the background, and on every launch.
     */
    fun setAppLock(enabled: Boolean) {
        if (enabled && !isDeviceSecure()) {
            _appLock.value = AppLockState(
                deviceSecure = false,
                error = "ReceiptSense uses your device screen lock. Set a PIN, pattern or " +
                    "password in Android's own settings first, then turn this on.",
            )
            return
        }
        _appLock.value = AppLockState(deviceSecure = true)
        if (enabled) appLockSession.unlock() else appLockSession.lock()
        viewModelScope.launch { settingsRepository.update { it.copy(appLockEnabled = enabled) } }
    }

    fun dismissAppLockMessage() {
        _appLock.value = _appLock.value.copy(error = null)
    }

    fun rescheduleEverything() {
        viewModelScope.launch {
            deadlineRepository.rescheduleAll()
            _feedbackMessage.value = "Reminder schedule rebuilt for all active deadlines."
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
