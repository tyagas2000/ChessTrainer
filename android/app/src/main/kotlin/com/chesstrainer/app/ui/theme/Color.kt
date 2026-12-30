package com.chesstrainer.app.ui.theme

import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val key: String, val label: String) {
    OLED("OLED", "OLED Siyah"),
    CHARCOAL("CHARCOAL", "Koyu (Kömür)");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OLED
    }
}

enum class BoardTheme(
    val key: String,
    val label: String,
    val lightSquare: Color,
    val darkSquare: Color,
    val lastMoveLight: Color,
    val lastMoveDark: Color,
    val selected: Color,
) {
    CHESS_GREEN(
        key = "CHESS_GREEN",
        label = "Chess.com Yeşil",
        lightSquare = Color(0xFFEBECD0),
        darkSquare = Color(0xFF739552),
        lastMoveLight = Color(0xFFF5F682),
        lastMoveDark = Color(0xFFB9CA43),
        selected = Color(0xFFBACB44),
    ),
    CLASSIC_WOOD(
        key = "CLASSIC_WOOD",
        label = "Klasik Ahşap",
        lightSquare = Color(0xFFF0D9B5),
        darkSquare = Color(0xFFB58863),
        lastMoveLight = Color(0xFFF7EC74),
        lastMoveDark = Color(0xFFDACA4E),
        selected = Color(0xFFCCBA48),
    ),
    TOURNAMENT_BLUE(
        key = "TOURNAMENT_BLUE",
        label = "Turnuva Mavi",
        lightSquare = Color(0xFFDEE3E6),
        darkSquare = Color(0xFF8CA2AD),
        lastMoveLight = Color(0xFF9AC5DB),
        lastMoveDark = Color(0xFF6B9BB5),
        selected = Color(0xFF5C8BB0),
    ),
    OLED_MINIMAL(
        key = "OLED_MINIMAL",
        label = "OLED Minimal",
        lightSquare = Color(0xFF2A2A2E),
        darkSquare = Color(0xFF141416),
        lastMoveLight = Color(0xFF4F6B36),
        lastMoveDark = Color(0xFF395026),
        selected = Color(0xFF81B64C),
    );

    companion object {
        fun fromKey(key: String?): BoardTheme =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CHESS_GREEN
    }
}

// Chess.com restrained accent palette (no neon greens)
val ChessGreen = Color(0xFF81B64C)
val ChessGreenDark = Color(0xFF5D8A34)
val ChessGreenContainer = Color(0xFF213114)

// OLED True Black theme
val OledBackground = Color(0xFF000000)
val OledSurface = Color(0xFF0E0E10)
val OledSurfaceVariant = Color(0xFF18181B)
val OledBorder = Color(0xFF222226)
val OledNavBar = Color(0xFF000000)

// Charcoal Dark theme (classic Chess.com dark)
val CharcoalBackground = Color(0xFF1A1917)
val CharcoalSurface = Color(0xFF262421)
val CharcoalSurfaceVariant = Color(0xFF312E2B)
val CharcoalBorder = Color(0xFF3E3B37)
val CharcoalNavBar = Color(0xFF161513)

// Keep legacy symbol alias mapped cleanly to Chess.com green
val EmeraldPrimary = ChessGreen

val TextPrimary = Color(0xFFF2F1EF)
val TextSecondary = Color(0xFF9E9C9A)
val NavInactive = Color(0xFF7A7876)

val AmberWarning = Color(0xFFF7C631)
val CoralError = Color(0xFFCA3431)

// Classic Chess.com tournament board palette (defaults)
val BoardLightSquare = Color(0xFFEBECD0)
val BoardDarkSquare = Color(0xFF739552)
val BoardLastMoveLight = Color(0xFFF5F682)
val BoardLastMoveDark = Color(0xFFB9CA43)
val BoardSelected = Color(0xFFBACB44)
val BoardHint = Color(0xFF5C8BB0)
val BoardCheck = Color(0xFFE05252)
