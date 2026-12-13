package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.ui.PlaybackSession
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.MidnightSurface
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.Locale

private val PlaybackSpeeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(UnstableApi::class)
@Composable
fun CinemaPlayerScreen(
    session: PlaybackSession,
    initialPositionMs: Long,
    okHttpClient: OkHttpClient,
    onSelectStream: (Int) -> Unit,
    onSaveProgress: (Long) -> Unit,
    onClose: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var speedIndex by remember { mutableIntStateOf(1) } // 1.0x
    var resizeModeIndex by remember { mutableIntStateOf(0) } // FIT, FILL, ZOOM
    var playerError by remember { mutableStateOf<String?>(null) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var retryCounter by remember { mutableIntStateOf(0) }

    val activeStream = session.activeStream
    val resizeModes = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Fill",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom"
    )

    val exoPlayer = remember(activeStream?.url, activeStream?.headers, retryCounter) {
        val headers = activeStream?.headers.orEmpty()
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setDefaultRequestProperties(headers)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    BackHandler {
        onClose(exoPlayer.currentPosition.coerceAtLeast(currentPosMs))
    }

    // Prepare real stream URL + external subtitles into ExoPlayer
    LaunchedEffect(exoPlayer, activeStream?.url, retryCounter) {
        playerError = null
        if (activeStream == null) {
            isBuffering = session.isResolvingStreams
            return@LaunchedEffect
        }
        isBuffering = true
        val subtitles = (activeStream.subtitles + session.mediaItem.subtitles)
            .distinctBy { it.url }
            .map { sub ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                    .setMimeType(sub.mimeType)
                    .setLanguage(sub.language)
                    .setLabel(sub.label)
                    .build()
            }

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(activeStream.url))
            .setSubtitleConfigurations(subtitles)
            .build()

        exoPlayer.setMediaItem(mediaItem)
        if (initialPositionMs > 3_000L && retryCounter == 0) {
            exoPlayer.seekTo(initialPositionMs)
        }
        exoPlayer.setPlaybackSpeed(PlaybackSpeeds[speedIndex])
        exoPlayer.prepare()
    }

    // Listen to ExoPlayer events & clean release
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    playerError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = error.localizedMessage ?: "Stream playback failed (${error.errorCodeName})"
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
                onSaveProgress(exoPlayer.currentPosition)
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            val finalPos = exoPlayer.currentPosition
            if (finalPos > 3_000L) onSaveProgress(finalPos)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Poll real player timeline & periodically persist watch progress
    LaunchedEffect(exoPlayer) {
        var saveCounter = 0
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            saveCounter++
            if (saveCounter >= 10 && currentPosMs > 3_000L) {
                onSaveProgress(currentPosMs)
                saveCounter = 0
            }
            delay(500L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
            }
            .testTag("cinema_player_screen")
    ) {
        // Real Hardware-Accelerated Media3 Video Surface + SubtitleView
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    player = exoPlayer
                    resizeMode = resizeModes[resizeModeIndex].first
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                view.resizeMode = resizeModes[resizeModeIndex].first
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering Indicator
        if (isBuffering && playerError == null && session.errorMessage == null) {
            LiquidGlassSurface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = LiquidCyan
                    )
                    Text(
                        text = if (session.isResolvingStreams) "Resolving extension stream…" else "Buffering stream…",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        // Playback Error Panel (with Switch Source / Retry)
        val combinedError = playerError ?: session.errorMessage
        if (combinedError != null) {
            LiquidGlassSurface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                accentTint = CinemaCrimson,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = CinemaCrimson,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Unable to Play Stream",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = combinedError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { retryCounter++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LiquidCyan,
                                contentColor = Color(0xFF04141F)
                            )
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.player_retry), fontWeight = FontWeight.Bold)
                        }
                        if (session.streams.size > 1) {
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(12.dp),
                                onClick = { showSourcesDialog = true },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text("Switch Source", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Liquid Glass HUD Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            ) {
                // Top Glass Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp),
                        elevated = true,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = session.displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeStream?.let {
                                    listOfNotNull(
                                        it.name,
                                        it.quality.takeIf { q -> q.isNotBlank() },
                                        it.formatHint.takeIf { f -> f.isNotBlank() }
                                    ).joinToString(" • ")
                                } ?: session.mediaItem.extensionName,
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    LiquidGlassSurface(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_close_button"),
                        shape = CircleShape,
                        elevated = true,
                        onClick = { onClose(exoPlayer.currentPosition.coerceAtLeast(currentPosMs)) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close_player),
                                tint = Color.White
                            )
                        }
                    }
                }

                // Center Transport Controls
                if (combinedError == null && !isBuffering) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("player_rewind_button"),
                            shape = CircleShape,
                            elevated = true,
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = stringResource(R.string.player_skip_back),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(74.dp)
                                .testTag("player_play_pause_button"),
                            shape = CircleShape,
                            elevated = true,
                            accentTint = LiquidCyan,
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.player_play_pause),
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("player_forward_button"),
                            shape = CircleShape,
                            elevated = true,
                            onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = stringResource(R.string.player_skip_forward),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Liquid Glass Control Bar
                LiquidGlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatMs(currentPosMs),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = if (durationMs > 0L) formatMs(durationMs) else "LIVE",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (durationMs > 0L) {
                            Slider(
                                value = currentPosMs.coerceIn(0L, durationMs).toFloat(),
                                onValueChange = { target ->
                                    currentPosMs = target.toLong()
                                    exoPlayer.seekTo(target.toLong())
                                },
                                valueRange = 0f..durationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = LiquidCyan,
                                    activeTrackColor = LiquidCyan,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.testTag("player_scrubber")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("player_speed_button"),
                                shape = RoundedCornerShape(12.dp),
                                accentTint = if (speedIndex != 1) LiquidCyan else Color.Transparent,
                                onClick = {
                                    speedIndex = (speedIndex + 1) % PlaybackSpeeds.size
                                    exoPlayer.setPlaybackSpeed(PlaybackSpeeds[speedIndex])
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("${PlaybackSpeeds[speedIndex]}x", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }

                            LiquidGlassSurface(
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("player_resize_button"),
                                shape = RoundedCornerShape(12.dp),
                                onClick = { resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size },
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(resizeModes[resizeModeIndex].second, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }

                            if (session.streams.isNotEmpty()) {
                                LiquidGlassSurface(
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("player_sources_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    accentTint = LiquidCyan,
                                    onClick = { showSourcesDialog = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = LiquidCyan, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${stringResource(R.string.player_streams)} (${session.streams.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showSourcesDialog = false },
            containerColor = MidnightSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Select Extension Stream", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    session.streams.forEachIndexed { idx, stream ->
                        val selected = idx == session.activeStreamIndex
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            elevated = selected,
                            accentTint = if (selected) LiquidCyan else Color.Transparent,
                            onClick = {
                                showSourcesDialog = false
                                onSelectStream(idx)
                            },
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = stream.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) LiquidCyan else Color.White
                                )
                                Text(
                                    text = "${stream.quality} • ${stream.formatHint.ifBlank { "Stream" }} • ${stream.extensionName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourcesDialog = false }) {
                    Text("Close", color = LiquidCyan)
                }
            }
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
