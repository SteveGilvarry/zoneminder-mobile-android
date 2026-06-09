package com.zoneminder.mobile.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/**
 * Mission Control brand tokens — the Android counterpart of the iOS `ZM` design system. Same brand
 * (dark void surfaces, cyan = live, emerald/amber/crimson status semantics, monospaced telemetry)
 * expressed through Material 3, not a pixel clone of iOS.
 */
object Zm {
    // Surfaces
    val void = Color(0xFF05070C)
    val voidHi = Color(0xFF0A0F16)
    val surface = Color(0xFF0E141C)
    val surfaceHi = Color(0xFF141B26)
    val hairline = Color(0xFF1C2733)

    // Text
    val text = Color(0xFFEAF2FA)
    val muted = Color(0xFF93A4B8)
    val faint = Color(0xFF5C6B80)

    // Accents / status
    val cyan = Color(0xFF00D9FF)     // live
    val emerald = Color(0xFF33D399)  // ok / recording
    val amber = Color(0xFFFAB020)    // warn
    val crimson = Color(0xFFFF4D5E)  // alarm

    val mono = FontFamily.Monospace
}

private val MissionControlColors: ColorScheme = darkColorScheme(
    primary = Zm.cyan,
    onPrimary = Color(0xFF00131A),
    secondary = Zm.emerald,
    onSecondary = Color(0xFF001A10),
    tertiary = Zm.amber,
    background = Zm.void,
    onBackground = Zm.text,
    surface = Zm.surface,
    onSurface = Zm.text,
    surfaceVariant = Zm.surfaceHi,
    onSurfaceVariant = Zm.muted,
    outline = Zm.hairline,
    error = Zm.crimson,
)

@Composable
fun MissionControlTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MissionControlColors,
        content = content,
    )
}
