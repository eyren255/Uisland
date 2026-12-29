package com.uisland.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object OledColors {
    val Black = Color(0xFF000000)
    val Surface = Color(0xFF0F1115)
    val SurfaceElevated = Color(0xFF161920)
    val Border = Color(0xFF232833)
    val Accent = Color(0xFF38BDF8)
    val AccentSoft = Color(0x2638BDF8)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF8B95A7)
    val Green = Color(0xFF22C55E)
    val Red = Color(0xFFEF4444)
}

private val OledScheme = darkColorScheme(
    primary = OledColors.Accent,
    background = OledColors.Black,
    surface = OledColors.Surface,
    surfaceVariant = OledColors.SurfaceElevated,
    onPrimary = OledColors.Black,
    onBackground = OledColors.TextPrimary,
    onSurface = OledColors.TextPrimary,
    onSurfaceVariant = OledColors.TextSecondary,
    outline = OledColors.Border,
)

@Composable
fun UislandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledScheme,
        content = content,
    )
}
