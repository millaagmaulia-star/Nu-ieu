package com.rspmusic.app.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonRedBright
import com.example.ui.theme.NeonRedSurface
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.PitchBlack
import com.rspmusic.app.data.local.PlaylistWithTracks
import com.rspmusic.app.data.model.PlaybackMode
import com.rspmusic.app.data.model.VideoItem
import com.rspmusic.app.viewmodel.MusicUiState

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    uiState: MusicUiState,
    mediaController: MediaController?,
    playlists: List<PlaylistWithTracks>,
    onMinimize: () -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onEnterPip: () -> Unit,
    onAddToPlaylist: (Long, VideoItem) -> Unit,
    onVideoViewportPositioned: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier
) {
    val track = uiState.currentTrack
    var showPlaylistPicker by remember { mutableStateOf(false) }

    // Dedicated PiP layout when system collapses activity to Picture-in-Picture
    if (uiState.isInPipMode) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(PitchBlack),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.playbackMode == PlaybackMode.VIDEO && mediaController != null) {
                VideoSurfaceView(
                    mediaController = mediaController,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = track?.thumbnailUrl,
                    contentDescription = track?.title ?: "Audio track",
                    placeholder = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                    error = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF14060A), PitchBlack, PitchBlack)
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(ObsidianElevated)
                    .testTag("minimize_player_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "NOW PLAYING",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonRedBright
                )
                Text(
                    text = if (uiState.playbackMode == PlaybackMode.VIDEO) {
                        "VIDEO STREAM"
                    } else {
                        "AUDIO ONLY · DATA SAVER"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEnterPip,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("enter_pip_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Picture in Picture",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { if (track != null) showPlaylistPicker = true },
                    enabled = track != null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_add_playlist_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "Save to playlist",
                        tint = if (track != null) MaterialTheme.colorScheme.onSurface else ObsidianBorder
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Video Viewport or Audio-Only Artwork Showcase
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(22.dp))
                .background(ObsidianSurfaceColor)
                .border(1.dp, NeonRed.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .onGloballyPositioned(onVideoViewportPositioned),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.playbackMode == PlaybackMode.VIDEO && mediaController != null && track != null) {
                VideoSurfaceView(
                    mediaController = mediaController,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = track?.thumbnailUrl,
                        contentDescription = track?.title ?: "Audio cover",
                        placeholder = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                        error = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(PitchBlack.copy(alpha = 0.35f))
                    )
                    Surface(
                        color = PitchBlack.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, NeonRed),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = NeonRedBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (track != null) "AUDIO ONLY · BACKGROUND READY" else "SELECT A TRACK",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            if (uiState.isExtracting || uiState.isBuffering) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PitchBlack.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NeonRed)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Video / Audio-Only Mode Switcher
        Surface(
            shape = RoundedCornerShape(50),
            color = ObsidianElevated,
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModePillButton(
                    label = stringResource(R.string.mode_video),
                    icon = Icons.Rounded.Videocam,
                    selected = uiState.playbackMode == PlaybackMode.VIDEO,
                    onClick = { onSwitchMode(PlaybackMode.VIDEO) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_video_button")
                )
                ModePillButton(
                    label = stringResource(R.string.mode_audio_only),
                    icon = Icons.Rounded.Headphones,
                    selected = uiState.playbackMode == PlaybackMode.AUDIO_ONLY,
                    onClick = { onSwitchMode(PlaybackMode.AUDIO_ONLY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_audio_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Track Metadata
        Text(
            text = track?.title ?: stringResource(R.string.no_track_playing),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = track?.channelName ?: "Pick a video from Home or Playlist",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        uiState.playbackError?.let { errorMsg ->
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = NeonRedSurface,
                border = BorderStroke(1.dp, NeonRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonRedBright,
                    modifier = Modifier.padding(10.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Seekbar & Timestamps
        val duration = uiState.durationMs.coerceAtLeast(1L)
        var isDragging by remember { mutableStateOf(false) }
        var dragFraction by remember { mutableFloatStateOf(0f) }

        val sliderValue = if (isDragging) {
            dragFraction
        } else {
            (uiState.currentPositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        }

        Slider(
            value = sliderValue,
            onValueChange = { fraction ->
                isDragging = true
                dragFraction = fraction
            },
            onValueChangeFinished = {
                val targetMs = (dragFraction * duration).toLong()
                onSeekTo(targetMs)
                isDragging = false
            },
            enabled = track != null && uiState.durationMs > 0L,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_seekbar"),
            colors = SliderDefaults.colors(
                thumbColor = NeonRedBright,
                activeTrackColor = NeonRed,
                inactiveTrackColor = ObsidianBorder
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val displayedMs = if (isDragging) (dragFraction * duration).toLong() else uiState.currentPositionMs
            Text(
                text = formatMillis(displayedMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatMillis(uiState.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onSkipPrevious,
                enabled = track != null,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(34.dp)
                )
            }

            IconButton(
                onClick = { onSeekBy(-10_000L) },
                enabled = track != null,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Replay10,
                    contentDescription = "Rewind 10 seconds",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(NeonRedBright, NeonRed)
                        )
                    )
                    .clickable(enabled = track != null, onClick = onTogglePlayPause)
                    .testTag("player_play_pause_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }

            IconButton(
                onClick = { onSeekBy(10_000L) },
                enabled = track != null,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forward10,
                    contentDescription = "Forward 10 seconds",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
            }

            IconButton(
                onClick = onSkipNext,
                enabled = track != null,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Quick Shortcut to Equalizer & Subwoofer
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenAudioFx)
                .testTag("open_audio_fx_shortcut"),
            shape = RoundedCornerShape(16.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.dp, ObsidianBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = NeonRed
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Equalizer & Subwoofer FX",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tune 5-band EQ, Bass Boost & custom presets",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonRedBright
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showPlaylistPicker && track != null) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = ObsidianElevated,
            title = { Text("Save to Playlist", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column {
                    playlists.forEach { entry ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    onAddToPlaylist(entry.playlist.id, track)
                                    showPlaylistPicker = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianCard,
                            border = BorderStroke(1.dp, ObsidianBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(entry.playlist.name, color = MaterialTheme.colorScheme.onSurface)
                                Text("${entry.tracks.size} tracks", color = NeonRedBright)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text("Close", color = NeonRedBright)
                }
            }
        )
    }
}

private val ObsidianSurfaceColor = Color(0xFF111115)

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurfaceView(
    mediaController: MediaController,
    modifier: Modifier = Modifier
) {
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    DisposableEffect(mediaController) {
        playerViewRef?.player = mediaController
        onDispose {
            playerViewRef?.player = null
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                player = mediaController
                playerViewRef = this
            }
        },
        update = { view ->
            if (view.player != mediaController) {
                view.player = mediaController
            }
        },
        modifier = modifier
    )
}

@Composable
private fun ModePillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) NeonRed else Color.Transparent
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
