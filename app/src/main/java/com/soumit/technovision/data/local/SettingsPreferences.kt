package com.soumit.technovision.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode {
            return entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: SYSTEM
        }
    }
}

@Singleton
class SettingsPreferences @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name))
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(
        prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
    )
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _oledBlack = MutableStateFlow(
        prefs.getBoolean(KEY_OLED_BLACK, false)
    )
    val oledBlack: StateFlow<Boolean> = _oledBlack.asStateFlow()

    private val _showEmailInDashboard = MutableStateFlow(loadInitialShowEmailInDashboard())
    val showEmailInDashboard: StateFlow<Boolean> = _showEmailInDashboard.asStateFlow()

    private fun loadInitialShowEmailInDashboard(): Boolean {
        if (!prefs.getBoolean(KEY_SHOW_EMAIL_DEFAULT_MIGRATED, false)) {
            prefs.edit {
                putBoolean(KEY_SHOW_EMAIL_IN_DASHBOARD, true)
                putBoolean(KEY_SHOW_EMAIL_DEFAULT_MIGRATED, true)
            }
            return true
        }
        return prefs.getBoolean(KEY_SHOW_EMAIL_IN_DASHBOARD, true)
    }

    private val _showBirthdayMonthView = MutableStateFlow(
        prefs.getBoolean(KEY_SHOW_BIRTHDAY_MONTH_VIEW, false)
    )
    val showBirthdayMonthView: StateFlow<Boolean> = _showBirthdayMonthView.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DYNAMIC_COLOR, enabled) }
        _dynamicColor.value = enabled
    }

    fun setOledBlack(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_OLED_BLACK, enabled) }
        _oledBlack.value = enabled
    }

    fun setShowEmailInDashboard(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SHOW_EMAIL_IN_DASHBOARD, enabled) }
        _showEmailInDashboard.value = enabled
    }

    fun setShowBirthdayMonthView(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SHOW_BIRTHDAY_MONTH_VIEW, enabled) }
        _showBirthdayMonthView.value = enabled
    }

    fun getCachedUserRole(userId: String): String? {
        val cachedUid = prefs.getString(KEY_CACHED_UID, null)
        return if (cachedUid == userId) prefs.getString(KEY_CACHED_ROLE, null) else null
    }

    fun getCachedUserName(userId: String): String? {
        val cachedUid = prefs.getString(KEY_CACHED_UID, null)
        return if (cachedUid == userId) prefs.getString(KEY_CACHED_NAME, null) else null
    }

    fun setCachedUserRole(userId: String, role: String) {
        val previousUid = prefs.getString(KEY_CACHED_UID, null)
        prefs.edit {
            if (previousUid != userId) {
                remove(KEY_CACHED_NAME)
            }
            putString(KEY_CACHED_UID, userId)
            putString(KEY_CACHED_ROLE, role)
        }
    }

    fun setCachedUserName(userId: String, name: String) {
        val previousUid = prefs.getString(KEY_CACHED_UID, null)
        prefs.edit {
            if (previousUid != userId) {
                remove(KEY_CACHED_ROLE)
            }
            putString(KEY_CACHED_UID, userId)
            putString(KEY_CACHED_NAME, name)
        }
    }

    fun clearCachedUser() {
        prefs.edit {
            remove(KEY_CACHED_UID)
            remove(KEY_CACHED_ROLE)
            remove(KEY_CACHED_NAME)
        }
    }

    companion object {
        private const val PREFS_NAME = "technovision_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_OLED_BLACK = "oled_black"
        private const val KEY_SHOW_EMAIL_IN_DASHBOARD = "show_email_in_dashboard"
        private const val KEY_SHOW_EMAIL_DEFAULT_MIGRATED = "show_email_default_migrated_v1"
        private const val KEY_SHOW_BIRTHDAY_MONTH_VIEW = "show_birthday_month_view"
        private const val KEY_CACHED_UID = "cached_user_uid"
        private const val KEY_CACHED_ROLE = "cached_user_role"
        private const val KEY_CACHED_NAME = "cached_user_name"
    }
}
