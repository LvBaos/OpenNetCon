package com.lvbao.opennetcon.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF00283D),
    secondary = Color(0xFF34D399),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE6EDF7),
    surface = Color(0xFF0B1220),
    onSurface = Color(0xFFE6EDF7),
    surfaceVariant = Color(0xFF16233A),
    onSurfaceVariant = Color(0xFF9FB0C8),
    surfaceContainer = Color(0xFF101A2D),
    surfaceContainerHigh = Color(0xFF16233A),
    surfaceContainerHighest = Color(0xFF1B2A44),
    secondaryContainer = Color(0xFF1E3A5F),
    onSecondaryContainer = Color(0xFFD6E8FF),
    error = Color(0xFFF87171)
)

private val Light = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = Color.White,
    secondary = Color(0xFF047857),
    background = Color(0xFFF5F8FC),
    onBackground = Color(0xFF0B1220),
    surface = Color(0xFFF5F8FC),
    onSurface = Color(0xFF0B1220),
    surfaceVariant = Color(0xFFE3EBF6),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainer = Color(0xFFEAF0F8),
    surfaceContainerHigh = Color(0xFFE3EBF6),
    surfaceContainerHighest = Color(0xFFDCE6F3),
    secondaryContainer = Color(0xFFCFE4FA),
    onSecondaryContainer = Color(0xFF0B1220),
    error = Color(0xFFB91C1C)
)

@Composable
fun OpenNetConTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content
    )
}
