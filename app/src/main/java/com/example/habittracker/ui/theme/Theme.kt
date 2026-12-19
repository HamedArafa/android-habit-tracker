package com.example.habittracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The palette of the 002 design canvas: warm paper background, white cards, one green accent
 * (002 R8). The canvas is light only; the dark scheme keeps the same hues and contrast roles.
 */
private val Light = lightColorScheme(
    primary = Color(0xFF2F6B4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBE1),
    onPrimaryContainer = Color(0xFF1F4A36),
    secondary = Color(0xFF6E9A83),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F5F0),
    onBackground = Color(0xFF1C1B19),
    surface = Color(0xFFF7F5F0),
    onSurface = Color(0xFF1C1B19),
    surfaceVariant = Color(0xFFE8E4DC),
    onSurfaceVariant = Color(0xFF5F5B53),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF4F1EB),
    surfaceContainerHighest = Color(0xFFE8E4DC),
    outline = Color(0xFF8C867B),
    outlineVariant = Color(0xFFE6E1D8),
    inverseSurface = Color(0xFF2B2A27),
    inverseOnSurface = Color(0xFFF4F1EA),
    inversePrimary = Color(0xFFA9D8BE),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    scrim = Color(0xFF1C1B19),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8CC5A6),
    onPrimary = Color(0xFF0F2A1D),
    primaryContainer = Color(0xFF2A4A3A),
    onPrimaryContainer = Color(0xFFCDE8D7),
    secondary = Color(0xFF6E9A83),
    onSecondary = Color(0xFF0F2A1D),
    background = Color(0xFF1A1917),
    onBackground = Color(0xFFEDEAE3),
    surface = Color(0xFF1A1917),
    onSurface = Color(0xFFEDEAE3),
    surfaceVariant = Color(0xFF3A3833),
    onSurfaceVariant = Color(0xFFB5AFA4),
    surfaceContainerLowest = Color(0xFF24231F),
    surfaceContainerLow = Color(0xFF201F1C),
    surfaceContainer = Color(0xFF24231F),
    surfaceContainerHigh = Color(0xFF2C2B27),
    surfaceContainerHighest = Color(0xFF3A3833),
    outline = Color(0xFF8C867B),
    outlineVariant = Color(0xFF3A3833),
    inverseSurface = Color(0xFFEDEAE3),
    inverseOnSurface = Color(0xFF2B2A27),
    inversePrimary = Color(0xFF2F6B4F),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    scrim = Color(0xFF000000),
)

@Composable
fun HabitTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
