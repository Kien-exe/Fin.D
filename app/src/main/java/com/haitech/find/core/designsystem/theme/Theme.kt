package com.haitech.find.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Ánh xạ bộ token Neo-Brutalism [FinDColors] sang [ColorScheme] của Material 3.
 *
 * Lưu ý: các token đặc thù (bóng cứng, hero card Navy/Cobalt, màu chấm nền) KHÔNG có chỗ trong
 * ColorScheme nên được truyền riêng qua [LocalFinDColors].
 */
private fun finDColorScheme(
    finD: FinDColors,
    dark: Boolean,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = finD.primary,
        onPrimary = finD.onPrimary,
        primaryContainer = finD.heroBg,
        onPrimaryContainer = finD.onPrimary,
        secondary = finD.success,
        onSecondary = finD.onPrimary,
        secondaryContainer = finD.accentMint,
        onSecondaryContainer = finD.text,
        tertiary = finD.accentBlue,
        onTertiary = finD.text,
        background = finD.bg,
        onBackground = finD.text,
        surface = finD.surface,
        onSurface = finD.text,
        surfaceVariant = finD.surfaceAlt,
        onSurfaceVariant = finD.textMuted,
        outline = finD.border,
        outlineVariant = finD.border.copy(alpha = 0.4f),
        error = finD.error,
        onError = finD.onPrimary,
        errorContainer = finD.errorBg,
        onErrorContainer = finD.error,
        inverseSurface = finD.text,
        inverseOnSurface = finD.bg,
    )
}

@Composable
fun FinDTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val finDColors = if (darkTheme) DarkFinDColors else LightFinDColors
    val colorScheme = finDColorScheme(finDColors, darkTheme)
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val bgArgb = finDColors.bg.toArgb()
            window.statusBarColor = bgArgb
            window.navigationBarColor = bgArgb
            // Tắt lớp phủ tương phản của hệ thống để Navigation Bar đồng màu nền sáng/tối.
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalFinDColors provides finDColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FinDTypography,
            shapes = FinDShapes,
            content = content,
        )
    }
}
