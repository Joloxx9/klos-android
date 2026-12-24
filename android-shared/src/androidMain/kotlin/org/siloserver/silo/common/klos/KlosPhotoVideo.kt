package org.siloserver.silo.common.klos

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * The short clip of a Live or Motion Photo, laid over its still. Muted, no
 * controls; plays from the start whenever [playing] turns true and reports
 * [onEnded] so the still comes back.
 */
@OptIn(UnstableApi::class)
@Composable
fun KlosMotionVideo(
    url: String,
    playing: Boolean,
    onEnded: () -> Unit,
    modifier: Modifier = Modifier,
    crop: Boolean = false,
) {
    val context = LocalContext.current
    val latestOnEnded = rememberUpdatedState(onEnded)
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_OFF
            setMediaItem(MediaItem.fromUri(url))
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) latestOnEnded.value()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player, playing) {
        if (playing) {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.seekTo(0)
            player.playWhenReady = true
        } else {
            player.playWhenReady = false
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setKeepContentOnPlayerReset(true)
                resizeMode = if (crop) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                this.player = player
            }
        },
        update = { view -> if (view.player !== player) view.player = player },
    )
}

/** A video from a photo library, with the standard Media3 controls. [playing] starts and pauses it from outside. */
@OptIn(UnstableApi::class)
@Composable
fun KlosPhotoVideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    playing: Boolean = true,
) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
        }
    }
    LaunchedEffect(player, playing) {
        if (playing && player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.playWhenReady = playing
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                setShowNextButton(false)
                setShowPreviousButton(false)
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                this.player = player
            }
        },
        update = { view -> if (view.player !== player) view.player = player },
    )
}
