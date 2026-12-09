package com.lelexyz.motion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0E0F14)
val SurfaceDark = Color(0xFF171923)
val SurfaceElevated = Color(0xFF212432)
val AccentMint = Color(0xFF00E5A3)
val AccentViolet = Color(0xFF6C5CE7)
val TextPrimary = Color(0xFFF4F6FA)
val TextMuted = Color(0xFF9AA3B2)
val DangerRed = Color(0xFFFF5C7A)

private val DarkColors = darkColorScheme(
    primary = AccentMint,
    onPrimary = Color(0xFF071A14),
    secondary = AccentViolet,
    onSecondary = Color.White,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextMuted,
    error = DangerRed
)

@Composable
fun LeleMotionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
