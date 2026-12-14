package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NightwayDarkColorScheme = darkColorScheme(
    primary = HeadlightAmber,
    onPrimary = MidnightVoid,
    primaryContainer = DashboardSlate,
    onPrimaryContainer = HeadlightAmber,
    secondary = PhosphorGreen,
    onSecondary = MidnightVoid,
    secondaryContainer = NightAsphalt,
    onSecondaryContainer = PhosphorGreen,
    tertiary = NeonCyan,
    onTertiary = MidnightVoid,
    background = MidnightVoid,
    onBackground = MoonSilver,
    surface = NightAsphalt,
    onSurface = MoonSilver,
    surfaceVariant = DashboardSlate,
    onSurfaceVariant = MutedSlate,
    outline = DashboardBorder,
    error = TaillightRed,
    onError = MidnightVoid,
)

@Composable
fun NightwayTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NightwayDarkColorScheme,
        typography = NightwayTypography,
        content = content,
    )
}
