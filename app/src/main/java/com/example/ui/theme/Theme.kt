package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.model.ThemePreference

@Immutable
data class WhiskerBoardColors(
    val tileCovered: Color,
    val tileCoveredBevel: Color,
    val tileCoveredBorder: Color,
    val tileRevealed: Color,
    val tileFlagged: Color,
    val tileBorder: Color,
    val trayBackground: Color,
    val cluePalette: List<Color>,
    val hintHighlight: Color,
    val goldPaw: Color,
    val yarnAccent: Color,
    val isDark: Boolean
)

val LocalWhiskerBoardColors = staticCompositionLocalOf {
    WhiskerBoardColors(
        tileCovered = TileCoveredLight,
        tileCoveredBevel = TileCoveredBevelLight,
        tileCoveredBorder = Color(0xFFF6ECDD),
        tileRevealed = TileRevealedLight,
        tileFlagged = TileFlaggedLight,
        tileBorder = WarmOutline,
        trayBackground = Color(0xFFF3E7D5),
        cluePalette = listOf(
            Color.Transparent,
            Color(0xFF3E6E8A), // 1 - Slate Blue
            Color(0xFF4B7F5E), // 2 - Forest Sage
            Color(0xFFC86D4A), // 3 - Terracotta
            Color(0xFF6B5391), // 4 - Plum
            Color(0xFFB54848), // 5 - Crimson
            Color(0xFF2E7E7E), // 6 - Deep Teal
            Color(0xFF4A3D34), // 7 - Espresso
            Color(0xFF242424)  // 8 - Charcoal
        ),
        hintHighlight = Color(0xFFE5A437),
        goldPaw = Color(0xFFD9952C),
        yarnAccent = Color(0xFFC86D4A),
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = TerracottaDark,
    secondary = MatchaSecondary,
    onSecondary = Color.White,
    secondaryContainer = MatchaContainer,
    onSecondaryContainer = Color(0xFF204535),
    tertiary = HoneyTertiary,
    onTertiary = Color.White,
    tertiaryContainer = HoneyContainer,
    onTertiaryContainer = Color(0xFF5A3B08),
    background = CreamBackground,
    onBackground = EspressoOnBg,
    surface = ParchmentSurface,
    onSurface = EspressoOnBg,
    surfaceVariant = OatSurfaceVariant,
    onSurfaceVariant = CocoaMuted,
    outline = WarmOutline,
    outlineVariant = Color(0xFFE9DEC9),
    error = BerryError,
    onError = Color.White,
    errorContainer = BerryContainer,
    onErrorContainer = Color(0xFF691A1A)
)

private val DarkColorScheme = darkColorScheme(
    primary = ApricotPrimary,
    onPrimary = Color(0xFF3B1A0D),
    primaryContainer = ApricotContainer,
    onPrimaryContainer = Color(0xFFFFDBC9),
    secondary = MintSecondary,
    onSecondary = Color(0xFF103021),
    secondaryContainer = MintContainer,
    onSecondaryContainer = Color(0xFFCDE9DA),
    tertiary = SoftHoneyTertiary,
    onTertiary = Color(0xFF3D2A05),
    tertiaryContainer = SoftHoneyContainer,
    onTertiaryContainer = Color(0xFFFFE5B8),
    background = NightBackground,
    onBackground = LinenOnBg,
    surface = MochaSurface,
    onSurface = LinenOnBg,
    surfaceVariant = CocoaSurfaceVariant,
    onSurfaceVariant = TaupeMuted,
    outline = NightOutline,
    outlineVariant = Color(0xFF3D322B),
    error = SoftBerryError,
    onError = Color(0xFF4A0E0E),
    errorContainer = DarkBerryContainer,
    onErrorContainer = Color(0xFFFFD6D6)
)

private val WhiskerShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun WhiskerGridTheme(
    themePreference: ThemePreference = ThemePreference.LIGHT,
    colorBlindMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    val cluePalette = when {
        colorBlindMode && !isDark -> listOf(
            Color.Transparent,
            Color(0xFF005AB5), // High-contrast Okabe-Ito Blue
            Color(0xFFDC3220), // Vermilion
            Color(0xFF117733), // Deep Green
            Color(0xFF882255), // Wine
            Color(0xFFB36200), // Burnt Orange
            Color(0xFF332288), // Indigo
            Color(0xFF000000),
            Color(0xFF000000)
        )
        colorBlindMode && isDark -> listOf(
            Color.Transparent,
            Color(0xFF88CCEE),
            Color(0xFFFFB000),
            Color(0xFF44AA99),
            Color(0xFFDDCC77),
            Color(0xFFEE6677),
            Color(0xFFCCBB44),
            Color(0xFFFFFFFF),
            Color(0xFFFFFFFF)
        )
        isDark -> listOf(
            Color.Transparent,
            Color(0xFF8EC5E8),
            Color(0xFF8BC8A3),
            Color(0xFFF09D78),
            Color(0xFFC6ACE8),
            Color(0xFFF28B8B),
            Color(0xFF7FD1CE),
            Color(0xFFEDE2D6),
            Color(0xFFFFFFFF)
        )
        else -> listOf(
            Color.Transparent,
            Color(0xFF2D6689),
            Color(0xFF3B7A54),
            Color(0xFFBA5631),
            Color(0xFF6B4E99),
            Color(0xFFB03A3A),
            Color(0xFF207575),
            Color(0xFF43362E),
            Color(0xFF1C1613)
        )
    }

    val boardColors = WhiskerBoardColors(
        tileCovered = if (isDark) TileCoveredDark else TileCoveredLight,
        tileCoveredBevel = if (isDark) TileCoveredBevelDark else TileCoveredBevelLight,
        tileCoveredBorder = if (isDark) Color(0xFF53453B) else Color(0xFFF6ECDD),
        tileRevealed = if (isDark) TileRevealedDark else TileRevealedLight,
        tileFlagged = if (isDark) TileFlaggedDark else TileFlaggedLight,
        tileBorder = if (isDark) NightOutline else WarmOutline,
        trayBackground = if (isDark) Color(0xFF231C18) else Color(0xFFF3E7D5),
        cluePalette = cluePalette,
        hintHighlight = if (isDark) Color(0xFFF0C060) else Color(0xFFE09A27),
        goldPaw = if (isDark) Color(0xFFF0B84D) else Color(0xFFD68F21),
        yarnAccent = if (isDark) ApricotPrimary else TerracottaPrimary,
        isDark = isDark
    )

    CompositionLocalProvider(LocalWhiskerBoardColors provides boardColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WhiskerTypography,
            shapes = WhiskerShapes,
            content = content
        )
    }
}

object WhiskerTheme {
    val boardColors: WhiskerBoardColors
        @Composable get() = LocalWhiskerBoardColors.current
}
