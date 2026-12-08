package com.receiptsense.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** Everything the user can configure. Kept in DataStore and included in backups. */
data class AppSettings(
    val userName: String = "",
    val onboardingComplete: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val highContrast: Boolean = false,
    val comfortableSpacing: Boolean = false,
    val appLockEnabled: Boolean = false,
    val defaultCurrency: String = "USD",
    val defaultReturnDays: Int = 30,
    val defaultWarrantyMonths: Int = 12,
    val reminderOffsets: List<Int> = listOf(7, 3, 1, 0),
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val notificationsEnabled: Boolean = true,
    val proEntitled: Boolean = false,
    val ocrUsesLifetime: Int = 0,
    val lastBackupAtEpochMilli: Long? = null,
)
