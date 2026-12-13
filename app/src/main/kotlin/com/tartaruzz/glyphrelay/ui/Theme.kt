package com.tartaruzz.glyphrelay.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Midnight Pro color roles. Screens use these instead of literal colors. */
internal data class Tokens(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val header: Color,
    val border: Color,
    val iconTile: Color,
    val selectedTab: Color,
    val primary: Color,
    val onPrimary: Color,
    val text: Color,
    val accentText: Color,
    val secondary: Color,
    val replacement: Color,
    val error: Color,
)

internal val MidnightDark = Tokens(
    dark = true,
    background = Color(0xFF101318), surface = Color(0xFF1D232D), header = Color(0xFF252D38),
    border = Color(0xFF2C3440), iconTile = Color(0xFF242B3E), selectedTab = Color(0xFF303B56),
    primary = Color(0xFF9DAFFF), onPrimary = Color(0xFF101318), text = Color(0xFFF1F3F8),
    accentText = Color(0xFFC4D0FF), secondary = Color(0xFFA5ABBA), replacement = Color(0xFFD8DDE6),
    error = Color(0xFFFFB4AB),
)

internal val MidnightLight = Tokens(
    dark = false,
    background = Color(0xFFF7F8FC), surface = Color(0xFFFFFFFF), header = Color(0xFFE9EDF6),
    border = Color(0xFFE5E9F2), iconTile = Color(0xFFE0E6FA), selectedTab = Color(0xFFDDE4FA),
    primary = Color(0xFF5266BA), onPrimary = Color(0xFFFFFFFF), text = Color(0xFF172033),
    accentText = Color(0xFF4359A6), secondary = Color(0xFF536078), replacement = Color(0xFF334057),
    error = Color(0xFFB3261E),
)

internal val LocalTokens = staticCompositionLocalOf { MidnightDark }

@Composable
internal fun GlyphRelayTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val t = if (dark) MidnightDark else MidnightLight
    val base = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = t.primary, onPrimary = t.onPrimary, secondary = t.primary, onSecondary = t.onPrimary,
            primaryContainer = t.selectedTab, onPrimaryContainer = t.accentText,
            secondaryContainer = t.selectedTab, onSecondaryContainer = t.accentText,
            background = t.background, onBackground = t.text, surface = t.background, onSurface = t.text,
            surfaceVariant = t.header, onSurfaceVariant = t.secondary,
            surfaceContainerLowest = t.surface, surfaceContainerLow = t.surface, surfaceContainer = t.surface,
            surfaceContainerHigh = t.surface, surfaceContainerHighest = t.header,
            outline = t.secondary, outlineVariant = t.border, error = t.error,
            inverseSurface = t.header, inverseOnSurface = t.text, inversePrimary = t.accentText,
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(10.dp), large = RoundedCornerShape(12.dp),
            extraLarge = RoundedCornerShape(12.dp),
        ),
    ) {
        CompositionLocalProvider(LocalTokens provides t, content = content)
    }
}
