package com.haitech.find.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme =
    lightColorScheme(
        primary = NavyDark,
        onPrimary = CardBackground,
        primaryContainer = NavySurface,
        onPrimaryContainer = CardBackground,
        secondary = EmeraldPrimary,
        onSecondary = CardBackground,
        secondaryContainer = EmeraldLight,
        onSecondaryContainer = NavyDark,
        background = SlateBackground,
        onBackground = TextPrimary,
        surface = CardBackground,
        onSurface = TextPrimary,
        error = ErrorRed,
        onError = CardBackground,
        errorContainer = ErrorRedLight,
        onErrorContainer = ErrorRed,
        outline = DividerColor,
    )

private val DarkColorScheme =
    darkColorScheme(
        primary = EmeraldPrimary,
        onPrimary = NavyDark,
        primaryContainer = NavySurface,
        onPrimaryContainer = CardBackground,
        secondary = EmeraldLight,
        onSecondary = NavyDark,
        background = NavyDark,
        onBackground = SlateBackground,
        surface = NavySurface,
        onSurface = SlateBackground,
        error = ErrorRed,
        onError = CardBackground,
        outline = NavyLight,
    )

@Composable
fun FinDTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FinDTypography,
        shapes = FinDShapes,
        content = content,
    )
}
