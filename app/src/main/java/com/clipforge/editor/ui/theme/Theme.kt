package com.clipforge.editor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Design tokens taken from the reference recording (dark UI, cyan accent). */
object CF {
    val Bg = Color(0xFF000000)
    val Panel = Color(0xFF1C1C1F)
    val PanelHigh = Color(0xFF2A2A2E)
    val Accent = Color(0xFF21E1DC)
    val Gem = Color(0xFF29C5E6)
    val TextPrimary = Color.White
    val TextSecondary = Color(0xFF8E8E93)
    val TextClip = Color(0xFFF2994A)
    val HeroTop = Color(0xFF4F7AE0)
    val HeroMid = Color(0xFF2B3F8A)
    val Danger = Color(0xFFFF4D4F)
}

@Composable
fun ClipForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = CF.Accent,
            onPrimary = Color.Black,
            background = CF.Bg,
            onBackground = Color.White,
            surface = CF.Panel,
            onSurface = Color.White,
            surfaceVariant = CF.PanelHigh,
            onSurfaceVariant = CF.TextSecondary,
        ),
        content = { Surface(color = CF.Bg, contentColor = Color.White, content = content) },
    )
}
