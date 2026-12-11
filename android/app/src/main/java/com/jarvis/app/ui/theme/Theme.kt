package com.jarvis.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JarvisDarkColors = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF003544),
    primaryContainer = Color(0xFF004D61),
    onPrimaryContainer = Color(0xFF9EEFFF),
    secondary = Color(0xFF80DEEA),
    onSecondary = Color(0xFF00363D),
    background = Color(0xFF0A0E14),
    onBackground = Color(0xFFE0E6ED),
    surface = Color(0xFF0D1117),
    onSurface = Color(0xFFE0E6ED),
    surfaceVariant = Color(0xFF161B22),
    onSurfaceVariant = Color(0xFFB0BAC6),
    outline = Color(0xFF2D3748),
    error = Color(0xFFFF5252),
    onError = Color(0xFF690005),
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisDarkColors,
        typography = JarvisTypography,
        content = content
    )
}
