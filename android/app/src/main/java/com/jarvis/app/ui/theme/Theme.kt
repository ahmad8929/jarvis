package com.jarvis.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Purple900  = Color(0xFF4C1D95)
val Purple800  = Color(0xFF5B21B6)
val Purple700  = Color(0xFF6D28D9)
val Purple600  = Color(0xFF7C3AED)
val Purple500  = Color(0xFF8B5CF6)
val Purple400  = Color(0xFFA78BFA)
val Purple200  = Color(0xFFDDD6FE)
val Purple100  = Color(0xFFEDE9FE)

val BgDeep     = Color(0xFF0D0916)
val SurfaceDeep = Color(0xFF130D20)
val SurfaceCard = Color(0xFF1C1535)
val SurfaceVar  = Color(0xFF211A3A)

private val MySupportColors = darkColorScheme(
    primary                = Purple600,
    onPrimary              = Color(0xFFFFFFFF),
    primaryContainer       = Purple800,
    onPrimaryContainer     = Purple100,
    secondary              = Purple500,
    onSecondary            = Color(0xFFFFFFFF),
    secondaryContainer     = Purple900,
    onSecondaryContainer   = Purple200,
    tertiary               = Color(0xFFF472B6),
    onTertiary             = Color(0xFF4A0030),
    tertiaryContainer      = Color(0xFF831843),
    onTertiaryContainer    = Color(0xFFFCE7F3),
    background             = BgDeep,
    onBackground           = Color(0xFFF5F3FF),
    surface                = SurfaceDeep,
    onSurface              = Color(0xFFF5F3FF),
    surfaceVariant         = SurfaceVar,
    onSurfaceVariant       = Color(0xFFBBB0E0),
    outline                = Color(0xFF4A3880),
    outlineVariant         = Color(0xFF2D2050),
    error                  = Color(0xFFEF4444),
    onError                = Color(0xFF7F1D1D),
    errorContainer         = Color(0xFF991B1B),
    onErrorContainer       = Color(0xFFFEE2E2),
    inverseSurface         = Color(0xFFF5F3FF),
    inverseOnSurface       = BgDeep,
    inversePrimary         = Purple800,
    scrim                  = Color(0xFF000000),
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MySupportColors,
        typography  = JarvisTypography,
        content     = content
    )
}
