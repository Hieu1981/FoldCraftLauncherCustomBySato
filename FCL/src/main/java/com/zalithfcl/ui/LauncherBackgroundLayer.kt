package com.zalithfcl.ui

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tungsten.fclauncher.utils.FCLPath
import java.io.File

/**
 * Renders the user's custom image background (lt.png / dk.png) or looping live video
 * background (live.mp4) behind the Zalith 2 Compose UI, with adjustable blur, overlay
 * opacity, and live video volume. Automatically pauses video when entering a game.
 */
@Composable
fun LauncherBackgroundLayer(
    darkTheme: Boolean,
    bgVersion: Int,
    blurDp: Int,
    overlayOpacity: Int,
    videoVolume: Int
) {
    val videoFile = remember(bgVersion) { File(FCLPath.LIVE_BACKGROUND_PATH).takeIf { it.exists() } }
    val imageFile = remember(darkTheme, bgVersion) {
        val primary = File(if (darkTheme) FCLPath.DK_BACKGROUND_PATH else FCLPath.LT_BACKGROUND_PATH)
        val fallback = File(if (darkTheme) FCLPath.LT_BACKGROUND_PATH else FCLPath.DK_BACKGROUND_PATH)
        when {
            primary.exists() -> primary
            fallback.exists() -> fallback
            else -> null
        }
    }

    val mediaModifier = if (blurDp > 0) {
        Modifier.fillMaxSize().blur(blurDp.dp)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (videoFile != null) {
            val lifecycleOwner = LocalLifecycleOwner.current
            var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
            var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> runCatching { videoViewRef?.pause() }
                        Lifecycle.Event.ON_RESUME -> runCatching {
                            val vol = (videoVolume.coerceIn(0, 100)) / 100f
                            playerRef?.setVolume(vol, vol)
                            videoViewRef?.start()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    runCatching { videoViewRef?.stopPlayback() }
                    playerRef = null
                    videoViewRef = null
                }
            }

            AndroidView(
                modifier = mediaModifier,
                factory = { ctx ->
                    VideoView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                        videoViewRef = this
                        setVideoPath(videoFile.absolutePath)
                        setOnPreparedListener { mp ->
                            playerRef = mp
                            mp.isLooping = true
                            val vol = (videoVolume.coerceIn(0, 100)) / 100f
                            mp.setVolume(vol, vol)
                            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                            start()
                        }
                        setOnErrorListener { _, _, _ ->
                            playerRef = null
                            true
                        }
                    }
                },
                update = { view ->
                    val vol = (videoVolume.coerceIn(0, 100)) / 100f
                    playerRef?.setVolume(vol, vol)
                    if (view.tag != bgVersion) {
                        view.tag = bgVersion
                        view.setVideoPath(videoFile.absolutePath)
                        view.start()
                    }
                }
            )
        } else if (imageFile != null) {
            val bitmap = remember(imageFile.absolutePath, imageFile.lastModified(), bgVersion) {
                runCatching { BitmapFactory.decodeFile(imageFile.absolutePath)?.asImageBitmap() }.getOrNull()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = mediaModifier
                )
            }
        }

        val scrimAlpha = if (videoFile != null || imageFile != null) {
            (overlayOpacity.coerceIn(0, 100)) / 100f
        } else {
            1f
        }
        val baseBg = if (darkTheme) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surface
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(baseBg.copy(alpha = scrimAlpha))
        )
    }
}
