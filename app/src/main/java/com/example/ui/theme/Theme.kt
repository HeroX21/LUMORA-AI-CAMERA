package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LumoraDarkColorScheme = darkColorScheme(
    primary = LumoraPrimaryAccent,
    onPrimary = LumoraBackground,
    primaryContainer = LumoraSecondarySurface,
    onPrimaryContainer = LumoraPrimaryText,
    secondary = LumoraSecondaryAccent,
    onSecondary = LumoraBackground,
    secondaryContainer = LumoraSecondarySurface,
    onSecondaryContainer = LumoraSecondaryAccent,
    tertiary = LumoraSuccess,
    onTertiary = LumoraBackground,
    background = LumoraBackground,
    onBackground = LumoraPrimaryText,
    surface = LumoraSurface,
    onSurface = LumoraPrimaryText,
    surfaceVariant = LumoraSecondarySurface,
    onSurfaceVariant = LumoraSecondaryText,
    outline = LumoraElevatedBorder,
    error = LumoraError,
    onError = LumoraPrimaryText
)

@Composable
fun LumoraCameraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LumoraDarkColorScheme,
        typography = Typography,
        content = content
    )
}
