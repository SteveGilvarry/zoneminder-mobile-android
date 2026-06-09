package com.zoneminder.mobile.streaming

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource

@OptIn(UnstableApi::class)
@Composable
fun HlsPlayer(
    playlistUrl: String,
    accessToken: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    rotationDegrees: Float = 0f,
    fill: Boolean = false,
) {
    val context = LocalContext.current
    val player = remember(playlistUrl, accessToken) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("Authorization" to "Bearer $accessToken"))
        val mediaSource = HlsMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(playlistUrl))
        ExoPlayer.Builder(context).build().apply {
            setMediaSource(mediaSource)
            playWhenReady = autoPlay
            prepare()
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    // Video content is rotated per the camera's orientation; live views carry no controls.
    CameraVideo(player = player, rotationDegrees = rotationDegrees, modifier = modifier, fill = fill)
}
