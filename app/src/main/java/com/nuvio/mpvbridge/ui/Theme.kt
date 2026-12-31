package com.nuvio.mpvbridge.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ValidColor = Color(0xFF9ECE6A)
val WarnColor = Color(0xFFE0AF68)
val MutedColor = Color(0xFF8B98A9)

private val BridgeColors = darkColorScheme(
    primary = Color(0xFF7AA2F7),
    onPrimary = Color(0xFF0B1220),
    secondary = Color(0xFF9ECE6A),
    onSecondary = Color(0xFF0B1220),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF161B22),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1C2330),
    onSurfaceVariant = Color(0xFF9AA7B8),
    error = Color(0xFFF7768E),
    onError = Color(0xFF1A0B0E),
    outline = Color(0xFF2D3748)
)

@Composable
fun NuvioBridgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = BridgeColors, content = content)
}
