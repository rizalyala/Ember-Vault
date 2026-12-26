package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.storage.AppThemeMode

private val EmberLightColorScheme = lightColorScheme(
    primary = LightEmberPalette.primary,
    onPrimary = LightEmberPalette.onPrimary,
    primaryContainer = LightEmberPalette.primaryContainer,
    onPrimaryContainer = LightEmberPalette.primaryInk,
    secondary = LightEmberPalette.secondary,
    onSecondary = LightEmberPalette.onPrimary,
    secondaryContainer = LightEmberPalette.secondaryContainer,
    onSecondaryContainer = LightEmberPalette.inkPrimary,
    tertiary = LightEmberPalette.success,
    onTertiary = LightEmberPalette.onPrimary,
    tertiaryContainer = LightEmberPalette.successContainer,
    onTertiaryContainer = LightEmberPalette.inkPrimary,
    background = LightEmberPalette.canvas,
    onBackground = LightEmberPalette.inkPrimary,
    surface = LightEmberPalette.sidebar,
    onSurface = LightEmberPalette.inkPrimary,
    surfaceVariant = LightEmberPalette.card,
    onSurfaceVariant = LightEmberPalette.inkSecondary,
    surfaceContainerLowest = LightEmberPalette.elevated,
    surfaceContainerLow = LightEmberPalette.canvas,
    surfaceContainer = LightEmberPalette.sidebar,
    surfaceContainerHigh = LightEmberPalette.card,
    surfaceContainerHighest = LightEmberPalette.card,
    outline = LightEmberPalette.outlineStrong,
    outlineVariant = LightEmberPalette.hairline,
    error = LightEmberPalette.error,
    onError = LightEmberPalette.onPrimary,
    errorContainer = LightEmberPalette.errorContainer,
    onErrorContainer = LightEmberPalette.inkPrimary
)

private val EmberDarkColorScheme = darkColorScheme(
    primary = DarkEmberPalette.primary,
    onPrimary = DarkEmberPalette.onPrimary,
    primaryContainer = DarkEmberPalette.primaryContainer,
    onPrimaryContainer = DarkEmberPalette.primaryInk,
    secondary = DarkEmberPalette.secondary,
    onSecondary = DarkEmberPalette.onPrimary,
    secondaryContainer = DarkEmberPalette.secondaryContainer,
    onSecondaryContainer = DarkEmberPalette.inkPrimary,
    tertiary = DarkEmberPalette.success,
    onTertiary = DarkEmberPalette.onPrimary,
    tertiaryContainer = DarkEmberPalette.successContainer,
    onTertiaryContainer = DarkEmberPalette.inkPrimary,
    background = DarkEmberPalette.canvas,
    onBackground = DarkEmberPalette.inkPrimary,
    surface = DarkEmberPalette.sidebar,
    onSurface = DarkEmberPalette.inkPrimary,
    surfaceVariant = DarkEmberPalette.card,
    onSurfaceVariant = DarkEmberPalette.inkSecondary,
    surfaceContainerLowest = DarkEmberPalette.elevated,
    surfaceContainerLow = DarkEmberPalette.canvas,
    surfaceContainer = DarkEmberPalette.sidebar,
    surfaceContainerHigh = DarkEmberPalette.card,
    surfaceContainerHighest = DarkEmberPalette.card,
    outline = DarkEmberPalette.outlineStrong,
    outlineVariant = DarkEmberPalette.hairline,
    error = DarkEmberPalette.error,
    onError = DarkEmberPalette.onPrimary,
    errorContainer = DarkEmberPalette.errorContainer,
    onErrorContainer = DarkEmberPalette.inkPrimary
)

val EmberShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun EmberVaultTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val palette = if (useDark) DarkEmberPalette else LightEmberPalette
    val colorScheme = if (useDark) EmberDarkColorScheme else EmberLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalEmberPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = EmberShapes,
            content = content
        )
    }
}
