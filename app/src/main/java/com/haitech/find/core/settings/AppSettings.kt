package com.haitech.find.core.settings

import androidx.compose.runtime.staticCompositionLocalOf

/** Chế độ giao diện người dùng chọn trong màn Cài đặt. */
enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
}

/** Ngôn ngữ ứng dụng. `tag` khớp với thư mục resource: `values` (vi) và `values-en` (en). */
enum class AppLanguage(val tag: String) {
    VIETNAMESE("vi"),
    ENGLISH("en"),
}

/** Cấu hình hiển thị hiện hành của ứng dụng. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.VIETNAMESE,
    val appLockEnabled: Boolean = true,
)

/**
 * Quy đổi [ThemeMode] sang cờ `darkTheme` thực tế.
 * `SYSTEM` bám theo cài đặt hệ điều hành của thiết bị.
 */
fun AppSettings.isDarkMode(systemInDark: Boolean): Boolean =
    when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemInDark
    }

/**
 * Trạng thái cài đặt + hành động đổi, cung cấp xuống toàn bộ cây Compose qua [LocalAppSettings].
 * Nhờ vậy tầng UI đọc/đổi giao diện & ngôn ngữ mà KHÔNG cần chạm vào ViewModel nghiệp vụ.
 */
data class AppSettingsState(
    val themeMode: ThemeMode,
    val language: AppLanguage,
    val appLockEnabled: Boolean,
    val onThemeModeChange: (ThemeMode) -> Unit,
    val onLanguageChange: (AppLanguage) -> Unit,
    val onAppLockEnabledChange: (Boolean) -> Unit,
)

/** Mặc định no-op để Preview/Composable tách rời không crash. */
val LocalAppSettings =
    staticCompositionLocalOf {
        AppSettingsState(
            themeMode = ThemeMode.SYSTEM,
            language = AppLanguage.VIETNAMESE,
            appLockEnabled = true,
            onThemeModeChange = {},
            onLanguageChange = {},
            onAppLockEnabledChange = {},
        )
    }
