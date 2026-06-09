package com.zoneminder.mobile.streaming

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.zoneminder.mobile.R

/**
 * Renders a [Player]'s video rotated by a camera's orientation, with no transport controls. The
 * video content rotates — never any UI chrome — so rotated cameras don't end up with sideways
 * controls (callers draw their own upright controls). Android analog of the iOS CameraLayerPlayer.
 *
 * For quarter turns (90/270) the inner PlayerView is given swapped width/height so that after the
 * rotation it fills the box with correct aspect. [fill] crops to fill (no letterbox) for the wall.
 */
@OptIn(UnstableApi::class)
@Composable
fun CameraVideo(
    player: Player,
    rotationDegrees: Float,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    BoxWithConstraints(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val normalized = ((rotationDegrees % 360f) + 360f) % 360f
        val quarter = normalized % 180f != 0f
        // Pre-rotation size: for quarter turns the PlayerView is laid out at the SWAPPED dimensions
        // (wider/taller than the cell) so that after a 90° rotation it fills the cell. Must use
        // `required*` — plain width()/height() get clamped to the parent's constraints, which would
        // shrink the view to a square and leave the video small with black on all sides.
        val innerModifier = if (quarter) Modifier.requiredWidth(maxHeight).requiredHeight(maxWidth)
                            else Modifier.fillMaxSize()
        AndroidView(
            modifier = innerModifier.rotate(rotationDegrees),
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.zm_player_view, null) as PlayerView).apply {
                    // inflate(..., null) drops the XML's match_parent params — set them so the
                    // PlayerView fills the space AndroidView gives it (else the video shrinks,
                    // leaving black on all sides).
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    resizeMode = if (fill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                 else AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            update = { it.player = player },
        )
    }
}
