package com.eatsoon.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "eatsoon_settings")

enum class ExpiryInputMode(val value: String) {
    KEYBOARD("keyboard"),
    PICKER("picker");

    companion object {
        fun from(value: String?): ExpiryInputMode =
            entries.firstOrNull { it.value == value } ?: KEYBOARD
    }
}

enum class HeaderLayoutMode(val value: String) {
    GRID("grid"),
    SEGMENTED("segmented");

    companion object {
        fun from(value: String?): HeaderLayoutMode =
            entries.firstOrNull { it.value == value } ?: GRID
    }
}

enum class ThemeMode(val value: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun from(value: String?): ThemeMode =
            entries.firstOrNull { it.value == value } ?: SYSTEM
    }
}

data class UserSettings(
    val expiryInputMode: ExpiryInputMode = ExpiryInputMode.KEYBOARD,
    val headerLayoutMode: HeaderLayoutMode = HeaderLayoutMode.GRID,
    val weeklyDigestEnabled: Boolean = true,
    /** ISO day of week: 1 = Monday ... 7 = Sunday (default 7 = Sunday) */
    val weeklyDigestDay: Int = 7,
    val weeklyDigestHour: Int = 10,
    val weeklyDigestMinute: Int = 0,
    val sameMonthEscalationEnabled: Boolean = true,
    /** ISO day of week: default 3 = Wednesday */
    val escalationDay: Int = 3,
    val cameraScannerEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastBackupAt: String? = null
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val EXPIRY_INPUT_MODE = stringPreferencesKey("expiry_input_mode")
        val HEADER_LAYOUT_MODE = stringPreferencesKey("header_layout_mode")
        val WEEKLY_DIGEST_ENABLED = booleanPreferencesKey("weekly_digest_enabled")
        val WEEKLY_DIGEST_DAY = intPreferencesKey("weekly_digest_day")
        val WEEKLY_DIGEST_HOUR = intPreferencesKey("weekly_digest_hour")
        val WEEKLY_DIGEST_MINUTE = intPreferencesKey("weekly_digest_minute")
        val SAME_MONTH_ESCALATION = booleanPreferencesKey("same_month_escalation_enabled")
        val ESCALATION_DAY = intPreferencesKey("escalation_day")
        val CAMERA_SCANNER_ENABLED = booleanPreferencesKey("camera_scanner_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_BACKUP_AT = stringPreferencesKey("last_backup_at")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            expiryInputMode = ExpiryInputMode.from(prefs[Keys.EXPIRY_INPUT_MODE]),
            headerLayoutMode = HeaderLayoutMode.from(prefs[Keys.HEADER_LAYOUT_MODE]),
            weeklyDigestEnabled = prefs[Keys.WEEKLY_DIGEST_ENABLED] ?: true,
            weeklyDigestDay = prefs[Keys.WEEKLY_DIGEST_DAY] ?: 7,
            weeklyDigestHour = prefs[Keys.WEEKLY_DIGEST_HOUR] ?: 10,
            weeklyDigestMinute = prefs[Keys.WEEKLY_DIGEST_MINUTE] ?: 0,
            sameMonthEscalationEnabled = prefs[Keys.SAME_MONTH_ESCALATION] ?: true,
            escalationDay = prefs[Keys.ESCALATION_DAY] ?: 3,
            cameraScannerEnabled = prefs[Keys.CAMERA_SCANNER_ENABLED] ?: false,
            themeMode = ThemeMode.from(prefs[Keys.THEME_MODE]),
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT]
        )
    }

    suspend fun getCurrent(): UserSettings = settingsFlow.first()

    suspend fun setExpiryInputMode(mode: ExpiryInputMode) {
        context.dataStore.edit { it[Keys.EXPIRY_INPUT_MODE] = mode.value }
    }

    suspend fun setHeaderLayoutMode(mode: HeaderLayoutMode) {
        context.dataStore.edit { it[Keys.HEADER_LAYOUT_MODE] = mode.value }
    }

    suspend fun setWeeklyDigestEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WEEKLY_DIGEST_ENABLED] = enabled }
    }

    suspend fun setWeeklyDigestSchedule(dayOfWeek: Int, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.WEEKLY_DIGEST_DAY] = dayOfWeek.coerceIn(1, 7)
            it[Keys.WEEKLY_DIGEST_HOUR] = hour.coerceIn(0, 23)
            it[Keys.WEEKLY_DIGEST_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSameMonthEscalationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAME_MONTH_ESCALATION] = enabled }
    }

    suspend fun setEscalationDay(dayOfWeek: Int) {
        context.dataStore.edit { it[Keys.ESCALATION_DAY] = dayOfWeek.coerceIn(1, 7) }
    }

    suspend fun setCameraScannerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CAMERA_SCANNER_ENABLED] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.value }
    }

    suspend fun setLastBackupAt(isoTimestamp: String) {
        context.dataStore.edit { it[Keys.LAST_BACKUP_AT] = isoTimestamp }
    }

    suspend fun applyImported(
        expiryInputMode: String,
        headerLayoutMode: String,
        weeklyDigestEnabled: Boolean,
        weeklyDigestDay: Int,
        weeklyDigestHour: Int,
        weeklyDigestMinute: Int,
        sameMonthEscalationEnabled: Boolean,
        escalationDay: Int,
        cameraScannerEnabled: Boolean,
        themeMode: String
    ) {
        context.dataStore.edit {
            it[Keys.EXPIRY_INPUT_MODE] = ExpiryInputMode.from(expiryInputMode).value
            it[Keys.HEADER_LAYOUT_MODE] = HeaderLayoutMode.from(headerLayoutMode).value
            it[Keys.WEEKLY_DIGEST_ENABLED] = weeklyDigestEnabled
            it[Keys.WEEKLY_DIGEST_DAY] = weeklyDigestDay.coerceIn(1, 7)
            it[Keys.WEEKLY_DIGEST_HOUR] = weeklyDigestHour.coerceIn(0, 23)
            it[Keys.WEEKLY_DIGEST_MINUTE] = weeklyDigestMinute.coerceIn(0, 59)
            it[Keys.SAME_MONTH_ESCALATION] = sameMonthEscalationEnabled
            it[Keys.ESCALATION_DAY] = escalationDay.coerceIn(1, 7)
            it[Keys.CAMERA_SCANNER_ENABLED] = cameraScannerEnabled
            it[Keys.THEME_MODE] = ThemeMode.from(themeMode).value
        }
    }
}
