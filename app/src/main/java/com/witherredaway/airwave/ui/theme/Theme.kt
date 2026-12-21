package com.witherredaway.airwave.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AirWaveDarkColors = darkColorScheme(
    primary = Color(0xFFFFAB00),
    onPrimary = Color(0xFF1F1400),
    primaryContainer = Color(0xFF4D3200),
    onPrimaryContainer = Color(0xFFFFE082),
    secondary = Color(0xFFFF5252),
    onSecondary = Color(0xFF2B0000),
    secondaryContainer = Color(0xFF5C1515),
    onSecondaryContainer = Color(0xFFFFDAD6),
    tertiary = Color(0xFF00E5FF),
    background = Color(0xFF06070A),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF0E1117),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF171C26),
    onSurfaceVariant = Color(0xFF9EA7B8),
    outline = Color(0xFF2B3344)
)

@Composable
fun AirWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AirWaveDarkColors,
        content = content
    )
}
