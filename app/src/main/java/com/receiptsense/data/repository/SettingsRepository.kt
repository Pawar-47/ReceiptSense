package com.receiptsense.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.receiptsense.domain.model.AppSettings
import com.receiptsense.domain.model.ThemeMode
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * User settings. Kept out of Room because they are a single small document, and included
 * in portable backups explicitly rather than implicitly.
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            // A settings file the device could not read is never worth a crash: the defaults
            // are shown instead, and the next write replaces the damaged file.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[Keys.USER_NAME] = next.userName
            prefs[Keys.ONBOARDING_COMPLETE] = next.onboardingComplete
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.HIGH_CONTRAST] = next.highContrast
            prefs[Keys.COMFORTABLE_SPACING] = next.comfortableSpacing
            prefs[Keys.APP_LOCK] = next.appLockEnabled
            prefs[Keys.CURRENCY] = next.defaultCurrency
            prefs[Keys.DEFAULT_RETURN_DAYS] = next.defaultReturnDays
            prefs[Keys.DEFAULT_WARRANTY_MONTHS] = next.defaultWarrantyMonths
            prefs[Keys.REMINDER_OFFSETS] = next.reminderOffsets.joinToString(",")
            prefs[Keys.REMINDER_HOUR] = next.reminderHour
            prefs[Keys.REMINDER_MINUTE] = next.reminderMinute
            prefs[Keys.NOTIFICATIONS] = next.notificationsEnabled
            prefs[Keys.PRO_ENTITLED] = next.proEntitled
            prefs[Keys.OCR_USES] = next.ocrUsesLifetime
            val lastBackup = next.lastBackupAtEpochMilli
            if (lastBackup != null) prefs[Keys.LAST_BACKUP] = lastBackup else {
                prefs.remove(Keys.LAST_BACKUP)
            }
        }
    }

    suspend fun setPro(entitled: Boolean) = update { it.copy(proEntitled = entitled) }

    suspend fun recordOcrUse() = update { it.copy(ocrUsesLifetime = it.ocrUsesLifetime + 1) }

    suspend fun markBackup(epochMilli: Long) = update { it.copy(lastBackupAtEpochMilli = epochMilli) }

    suspend fun completeOnboarding(name: String) =
        update { it.copy(onboardingComplete = true, userName = name.trim()) }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        userName = this[Keys.USER_NAME] ?: "",
        onboardingComplete = this[Keys.ONBOARDING_COMPLETE] ?: false,
        themeMode = runCatching { ThemeMode.valueOf(this[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM),
        highContrast = this[Keys.HIGH_CONTRAST] ?: false,
        comfortableSpacing = this[Keys.COMFORTABLE_SPACING] ?: false,
        appLockEnabled = this[Keys.APP_LOCK] ?: false,
        // A restored backup or a damaged file can carry anything; these are the values the
        // rest of the app trusts, so each is read back into range here.
        defaultCurrency = SettingsRange.currency(this[Keys.CURRENCY]),
        defaultReturnDays = SettingsRange.returnDays(this[Keys.DEFAULT_RETURN_DAYS]),
        defaultWarrantyMonths = SettingsRange.warrantyMonths(this[Keys.DEFAULT_WARRANTY_MONTHS]),
        reminderOffsets = SettingsRange.offsets(this[Keys.REMINDER_OFFSETS]),
        reminderHour = SettingsRange.hour(this[Keys.REMINDER_HOUR]),
        reminderMinute = SettingsRange.minute(this[Keys.REMINDER_MINUTE]),
        notificationsEnabled = this[Keys.NOTIFICATIONS] ?: true,
        proEntitled = this[Keys.PRO_ENTITLED] ?: false,
        ocrUsesLifetime = this[Keys.OCR_USES] ?: 0,
        lastBackupAtEpochMilli = this[Keys.LAST_BACKUP],
    )

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val COMFORTABLE_SPACING = booleanPreferencesKey("comfortable_spacing")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val CURRENCY = stringPreferencesKey("default_currency")
        val DEFAULT_RETURN_DAYS = intPreferencesKey("default_return_days")
        val DEFAULT_WARRANTY_MONTHS = intPreferencesKey("default_warranty_months")
        val REMINDER_OFFSETS = stringPreferencesKey("reminder_offsets")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val PRO_ENTITLED = booleanPreferencesKey("pro_entitled")
        val OCR_USES = intPreferencesKey("ocr_uses_lifetime")
        val LAST_BACKUP = longPreferencesKey("last_backup_at")
    }
}

/**
 * The range every stored setting is read back into. A restored backup or a damaged file can
 * carry anything, and these are the values the rest of the app trusts: a currency a lookup
 * accepts, a return window and a warranty length that are real, reminder offsets that point at
 * a real day before the deadline, and a time of day that exists. The defaults are the same ones
 * a fresh install starts with.
 */
internal object SettingsRange {

    private val DefaultOffsets = listOf(7, 3, 1, 0)

    fun currency(raw: String?): String =
        (raw ?: "USD")
            .trim()
            .uppercase()
            .takeIf { code -> code.length == 3 && code.all { character -> character.isLetter() } }
            ?: "USD"

    fun returnDays(raw: Int?): Int = (raw ?: 30).coerceIn(0, 365)

    fun warrantyMonths(raw: Int?): Int = (raw ?: 12).coerceIn(0, 120)

    fun offsets(raw: String?): List<Int> =
        (raw ?: DefaultOffsets.joinToString(","))
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..365 }
            .distinct()
            .sortedDescending()
            .ifEmpty { DefaultOffsets }

    fun hour(raw: Int?): Int = (raw ?: 9).coerceIn(0, 23)

    fun minute(raw: Int?): Int = (raw ?: 0).coerceIn(0, 59)
}
