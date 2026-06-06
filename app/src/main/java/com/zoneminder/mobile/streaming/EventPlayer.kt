package com.zoneminder.mobile.streaming

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import android.content.Context

/**
 * Builds an ExoPlayer for recorded event playback.
 *
 * - Progressive MP4 (`/api/v3/events/{id}/video`) is served with HTTP Range support, so a
 *   [ProgressiveMediaSource] over a [DefaultHttpDataSource] gives reliable seeking.
 * - HLS (`/api/v3/events/{id}/stream/playlist.m3u8`) is used when the backend recommends it
 *   (e.g. HEVC sources that do not play directly).
 *
 * The event video URL already carries `?token=`; we still attach the Bearer header so child
 * resources (HLS segments) are authenticated the same way as the live player.
 */
@OptIn(UnstableApi::class)
fun buildEventPlayer(
    context: Context,
    url: String,
    accessToken: String,
    useHls: Boolean,
    autoPlay: Boolean = true,
): ExoPlayer {
    val dataSourceFactory = DefaultHttpDataSource.Factory()
        .setDefaultRequestProperties(mapOf("Authorization" to "Bearer $accessToken"))
        .setAllowCrossProtocolRedirects(true)
    val mediaSource = if (useHls) {
        HlsMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(url))
    } else {
        ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(url))
    }
    return ExoPlayer.Builder(context).build().apply {
        setMediaSource(mediaSource)
        playWhenReady = autoPlay
        prepare()
    }
}
