package com.chesstrainer.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val OledColorScheme = darkColorScheme(
    primary = ChessGreen,
    onPrimary = OledBackground,
    primaryContainer = ChessGreenContainer,
    onPrimaryContainer = TextPrimary,
    secondary = ChessGreenDark,
    onSecondary = TextPrimary,
    background = OledBackground,
    onBackground = TextPrimary,
    surface = OledSurface,
    onSurface = TextPrimary,
    surfaceVariant = OledSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = OledBorder,
    outlineVariant = OledBorder,
    error = CoralError,
    onError = TextPrimary,
)

private val CharcoalColorScheme = darkColorScheme(
    primary = ChessGreen,
    onPrimary = CharcoalBackground,
    primaryContainer = ChessGreenContainer,
    onPrimaryContainer = TextPrimary,
    secondary = ChessGreenDark,
    onSecondary = TextPrimary,
    background = CharcoalBackground,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = CharcoalBorder,
    outlineVariant = CharcoalBorder,
    error = CoralError,
    onError = TextPrimary,
)

@Composable
fun ChessTrainerTheme(
    themeMode: AppThemeMode = AppThemeMode.OLED,
    content: @Composable () -> Unit,
) {
    val colors = when (themeMode) {
        AppThemeMode.OLED -> OledColorScheme
        AppThemeMode.CHARCOAL -> CharcoalColorScheme
    }
    MaterialTheme(
        colorScheme = colors,
        typography = Typography,
        content = content,
    )
}
