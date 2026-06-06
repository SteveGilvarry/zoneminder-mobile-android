package com.zoneminder.mobile.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MissionControlColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF00D4FF),
    secondary = Color(0xFF13F2A2),
    tertiary = Color(0xFFFFB020),
    background = Color(0xFF05070C),
    surface = Color(0xFF101824),
    error = Color(0xFFFF4966),
    onPrimary = Color(0xFF00131A),
    onSecondary = Color(0xFF001A10),
    onBackground = Color(0xFFE8F1FF),
    onSurface = Color(0xFFE8F1FF),
)

@Composable
fun MissionControlTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MissionControlColors,
        content = content,
    )
}
