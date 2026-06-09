package com.zoneminder.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zoneminder.mobile.ui.theme.Zm

/** Small solid status dot. */
@Composable
fun StatusDot(color: Color, size: Int = 8, modifier: Modifier = Modifier) {
    Box(modifier.size(size.dp).clip(CircleShape).background(color))
}

/** Uppercase, letter-spaced monospaced chip — operator-console affordance. */
@Composable
fun Chip(text: String, color: Color = Zm.muted, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text.uppercase(),
            color = color,
            fontFamily = Zm.mono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.5.sp,
        )
    }
}

/** Pulse-free "LIVE" badge with a cyan dot. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(Zm.cyan, size = 6)
        Spacer(Modifier.width(4.dp))
        Text("LIVE", color = Color.White, fontFamily = Zm.mono, fontWeight = FontWeight.Bold, fontSize = 9.sp)
    }
}

/** Uppercase section header with a hairline rule. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title.uppercase(),
            color = Zm.muted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Zm.hairline))
    }
}

/** Recording-state color, matching the iOS semantics. */
fun recordColor(state: String): Color = when (state) {
    "None" -> Zm.faint
    "Always", "Mocord", "Modect", "Record" -> Zm.emerald
    else -> Zm.amber
}

/**
 * Friendly error text — never dump raw backend JSON at the operator. Mirrors the iOS `friendly`
 * mapping (HTTP code → short message; auth → sign-in; otherwise a network hint).
 */
fun friendlyError(raw: String?): String {
    val msg = raw.orEmpty()
    val http = Regex("HTTP\\s*(\\d{3})").find(msg)?.groupValues?.get(1)
    return when {
        msg.isBlank() -> "Something went wrong"
        Regex("\\b(401|unauthor|forbidden|sign.?in)", RegexOption.IGNORE_CASE).containsMatchIn(msg) ->
            "Sign-in failed — check credentials"
        http != null -> "Server error ($http)"
        Regex("(timeout|unreachable|failed to connect|ConnectException|UnknownHost)", RegexOption.IGNORE_CASE)
            .containsMatchIn(msg) -> "Network error — is the server reachable?"
        // Avoid leaking JSON / stack text: if it looks structured, generalize it.
        msg.trimStart().startsWith("{") || msg.length > 120 -> "Request failed"
        else -> msg
    }
}
