package com.makmirza.addon.ui

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val MakmirzaDarkColors = darkColorScheme(
    primary = Color(0xFFD4AF37),
    onPrimary = Color.Black,
    secondary = Color(0xFF38BDF8),
    onSecondary = Color.Black,
    background = Color(0xFF060A14),
    onBackground = Color.White,
    surface = Color(0xFF0E1525),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1A2438),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0x66FFFFFF),
    outlineVariant = Color(0x33FFFFFF)
)

private val MakmirzaSelectionColors = TextSelectionColors(
    handleColor = Color(0xFFD4AF37),
    backgroundColor = Color(0x55D4AF37)
)

@Composable
fun MakmirzaDarkTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MakmirzaDarkColors) {
        CompositionLocalProvider(
            LocalContentColor provides Color.White,
            LocalTextSelectionColors provides MakmirzaSelectionColors,
            content = content
        )
    }
}
