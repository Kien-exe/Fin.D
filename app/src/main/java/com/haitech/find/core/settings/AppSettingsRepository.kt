package com.haitech.find.core.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lưu trữ cài đặt hiển thị (giao diện + ngôn ngữ) bằng SharedPreferences — đồng nhất với
 * cách dự án đang lưu cấu hình bảo mật ở `AppLockOverlay`.
 *
 * Expose [settings] dưới dạng [StateFlow] để UI cập nhật ngay khi người dùng bấm đổi,
 * không cần reload Activity.
 */
@Singleton
class AppSettingsRepository
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        private val _settings = MutableStateFlow(load())
        val settings: StateFlow<AppSettings> = _settings.asStateFlow()

        fun setThemeMode(mode: ThemeMode) {
            prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
            _settings.update { it.copy(themeMode = mode) }
        }

        fun setLanguage(language: AppLanguage) {
            prefs.edit().putString(KEY_LANGUAGE, language.name).apply()
            _settings.update { it.copy(language = language) }
        }

        fun setAppLockEnabled(enabled: Boolean) {
            prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply()
            _settings.update { it.copy(appLockEnabled = enabled) }
        }

        private fun load(): AppSettings {
            val themeMode =
                prefs.getString(KEY_THEME_MODE, null)
                    ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
                    ?: ThemeMode.SYSTEM
            val language =
                prefs.getString(KEY_LANGUAGE, null)
                    ?.let { stored -> AppLanguage.entries.firstOrNull { it.name == stored } }
                    ?: AppLanguage.VIETNAMESE
            return AppSettings(
                themeMode = themeMode,
                language = language,
                appLockEnabled = prefs.getBoolean(KEY_APP_LOCK_ENABLED, true),
            )
        }

        private companion object {
            const val PREFS_NAME = "find_app_settings"
            const val KEY_THEME_MODE = "theme_mode"
            const val KEY_LANGUAGE = "language"
            const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        }
    }
