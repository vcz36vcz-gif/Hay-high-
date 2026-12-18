package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class ForgeThemeMode(val label: String, val subtitle: String) {
    DARK_STUDIO("Dark Hardware Studio", "Obsidian slate with cyan & amber accents"),
    DAYLIGHT_WORKSTATION("Daylight Workstation", "Crisp paper surfaces with cobalt contrast"),
    HIGH_CONTRAST_TERMINAL("Terminal Console", "Pure black phosphor green monospace")
}

private val StudioDarkScheme = darkColorScheme(
    primary = StudioPrimary,
    onPrimary = StudioOnPrimary,
    secondary = StudioSecondary,
    onSecondary = StudioOnSecondary,
    tertiary = StudioTertiary,
    background = StudioBackground,
    onBackground = StudioOnSurface,
    surface = StudioSurface,
    onSurface = StudioOnSurface,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = StudioOnSurfaceVariant,
    outline = StudioOutline,
    error = StudioError
)

private val DaylightLightScheme = lightColorScheme(
    primary = DaylightPrimary,
    onPrimary = DaylightOnPrimary,
    secondary = DaylightSecondary,
    onSecondary = DaylightOnSecondary,
    tertiary = DaylightTertiary,
    background = DaylightBackground,
    onBackground = DaylightOnSurface,
    surface = DaylightSurface,
    onSurface = DaylightOnSurface,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = DaylightOnSurfaceVariant,
    outline = DaylightOutline,
    error = DaylightError
)

private val TerminalDarkScheme = darkColorScheme(
    primary = TerminalPrimary,
    onPrimary = TerminalOnPrimary,
    secondary = TerminalSecondary,
    onSecondary = TerminalOnSecondary,
    tertiary = TerminalTertiary,
    background = TerminalBackground,
    onBackground = TerminalOnSurface,
    surface = TerminalSurface,
    onSurface = TerminalOnSurface,
    surfaceVariant = TerminalSurfaceVariant,
    onSurfaceVariant = TerminalOnSurfaceVariant,
    outline = TerminalOutline,
    error = TerminalError
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

private val TerminalShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp)
)

@Composable
fun LocalForgeTheme(
    themeMode: ForgeThemeMode = ForgeThemeMode.DARK_STUDIO,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ForgeThemeMode.DARK_STUDIO -> StudioDarkScheme
        ForgeThemeMode.DAYLIGHT_WORKSTATION -> DaylightLightScheme
        ForgeThemeMode.HIGH_CONTRAST_TERMINAL -> TerminalDarkScheme
    }
    val typography = buildForgeTypography(
        terminalMode = themeMode == ForgeThemeMode.HIGH_CONTRAST_TERMINAL
    )
    val shapes = if (themeMode == ForgeThemeMode.HIGH_CONTRAST_TERMINAL) {
        TerminalShapes
    } else {
        StudioShapes
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = shapes,
        content = content
    )
}
