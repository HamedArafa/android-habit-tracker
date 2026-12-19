package com.example.habittracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The palette of 008: green builds, gold marks what is built. Emerald (primary) is for what can be done, gold
 * (tertiary) only for what is done, and the rest is parchment, paper, ink and moss (008 R10 to R13).
 */
internal val LightColors = lightColorScheme(
    primary = Color(0xFF1F4A36), // emerald
    onPrimary = Color(0xFFFFFDF8),
    primaryContainer = Color(0xFFDCE9DF), // sage
    onPrimaryContainer = Color(0xFF1F4A36),
    secondary = Color(0xFF33735A),
    onSecondary = Color(0xFFFFFDF8),
    tertiary = Color(0xFFC0913A), // gold
    onTertiary = Color(0xFF2B1F07),
    background = Color(0xFFF6F2E9), // parchment
    onBackground = Color(0xFF18241E), // ink
    surface = Color(0xFFF6F2E9),
    onSurface = Color(0xFF18241E),
    surfaceVariant = Color(0xFFE7E0D0),
    onSurfaceVariant = Color(0xFF59645D), // moss
    surfaceContainerLowest = Color(0xFFFFFDF8), // paper
    surfaceContainerLow = Color(0xFFFBF8F1),
    surfaceContainer = Color(0xFFFFFDF8),
    surfaceContainerHigh = Color(0xFFEFE9DC), // quiet tile
    surfaceContainerHighest = Color(0xFFE7E0D0),
    outline = Color(0xFF857D6C),
    outlineVariant = Color(0xFFE3DAC7), // line
    inverseSurface = Color(0xFF1F2B25),
    inverseOnSurface = Color(0xFFF1EBDD),
    inversePrimary = Color(0xFFE4BF6A), // "Undo" and "Unlock" on the dark snackbar
    error = Color(0xFFA63D2A), // terracotta
    onError = Color(0xFFFFFDF8),
    errorContainer = Color(0xFFF6DED6),
    onErrorContainer = Color(0xFF5A1A0E),
    scrim = Color(0xFF18241E),
)

/** A deep green-black, not grey; gold stays gold and emerald turns mint (008 R12). */
internal val DarkColors = darkColorScheme(
    primary = Color(0xFF8CC5A6), // mint
    onPrimary = Color(0xFF0E2419),
    primaryContainer = Color(0xFF1F3D2F),
    onPrimaryContainer = Color(0xFFCDE8D7),
    secondary = Color(0xFF6FA98A),
    onSecondary = Color(0xFF0E2419),
    tertiary = Color(0xFFE0B85E),
    onTertiary = Color(0xFF22180A),
    background = Color(0xFF0F1B16),
    onBackground = Color(0xFFECE5D3),
    surface = Color(0xFF0F1B16),
    onSurface = Color(0xFFECE5D3),
    surfaceVariant = Color(0xFF25382F),
    onSurfaceVariant = Color(0xFFA7B1A9),
    surfaceContainerLowest = Color(0xFF15241D),
    surfaceContainerLow = Color(0xFF13201A),
    surfaceContainer = Color(0xFF15241D),
    surfaceContainerHigh = Color(0xFF1C2D25),
    surfaceContainerHighest = Color(0xFF25382F),
    outline = Color(0xFF7F8C84),
    outlineVariant = Color(0xFF2A3D33),
    inverseSurface = Color(0xFFECE5D3),
    inverseOnSurface = Color(0xFF1C2A23),
    inversePrimary = Color(0xFF1F4A36),
    error = Color(0xFFE8907A),
    onError = Color(0xFF3D0F06),
    errorContainer = Color(0xFF6B2414),
    onErrorContainer = Color(0xFFF8D9CF),
    scrim = Color(0xFF000000),
)

/** What the colour scheme has no role for: the grid's gold box, its locked days and its lines (008 R11, R18, R23). */
@Immutable
data class GridColors(
    /** A ticked box: a vertical gradient from [goldTop] to [goldBottom] with a 1 dp [goldEdge]. */
    val goldTop: Color,
    val goldBottom: Color,
    val goldEdge: Color,
    /** The outline of an open box on a locked day. */
    val locked: Color,
    /** Between two days. */
    val dayLine: Color,
    /** Above the bar "Editing older days". */
    val barLine: Color,
    /** The date of a day still to come: quiet, but readable. */
    val futureText: Color,
)

internal val LightGridColors = GridColors(
    goldTop = Color(0xFFDDB45A),
    goldBottom = Color(0xFFC0913A),
    goldEdge = Color(0xFF8F6822),
    locked = Color(0xFF948B7A),
    dayLine = Color(0xFFEFE8DA),
    barLine = Color(0xFFC9DCCF),
    futureText = Color(0xFF7A7566),
)

/** In the dark theme the gold is flat (008, Notes for the engineer). */
internal val DarkGridColors = GridColors(
    goldTop = Color(0xFFE0B85E),
    goldBottom = Color(0xFFE0B85E),
    goldEdge = Color(0xFFE0B85E),
    locked = Color(0xFF627268),
    dayLine = Color(0xFF22342B),
    barLine = Color(0xFF2A3D33),
    futureText = Color(0xFF7F8C84),
)

val LocalGridColors = staticCompositionLocalOf { LightGridColors }

@Composable
fun HabitTrackerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme: ColorScheme = if (dark) DarkColors else LightColors
    CompositionLocalProvider(LocalGridColors provides if (dark) DarkGridColors else LightGridColors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
