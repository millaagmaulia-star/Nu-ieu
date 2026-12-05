package com.rspmusic.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonRedBright
import com.example.ui.theme.NeonRedSurface
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.SuccessGreen
import com.rspmusic.app.audio.AudioFxState
import com.rspmusic.app.audio.AudioPreset
import com.rspmusic.app.data.local.PlayHistoryEntity
import com.rspmusic.app.data.local.PlaylistWithTracks
import com.rspmusic.app.data.model.VideoItem

@Composable
fun PlaylistAndSettingsScreen(
    playlists: List<PlaylistWithTracks>,
    playHistory: List<PlayHistoryEntity>,
    audioFxState: AudioFxState,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayPlaylist: (PlaylistWithTracks, Int) -> Unit,
    onRemoveTrackFromPlaylist: (Long, String) -> Unit,
    onPlayHistoryItem: (PlayHistoryEntity) -> Unit,
    onClearHistory: () -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onBassBoostEnabledChange: (Boolean) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassStrengthChange: (Int) -> Unit,
    onApplyPreset: (AudioPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onToggleNeonEdge: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Playlists & History, 1 = Audio FX & EQ
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PitchBlack)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Library & Studio FX",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Manage local playlists, recent plays & hardware Audio FX",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Section Switcher
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SectionTabButton(
                    label = "Playlists",
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("section_playlists_tab")
                )
                SectionTabButton(
                    label = "Audio FX & EQ",
                    icon = Icons.Rounded.Equalizer,
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("section_audio_fx_tab")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedSection == 0) {
            PlaylistsAndHistorySection(
                playlists = playlists,
                playHistory = playHistory,
                onOpenCreateDialog = { showCreatePlaylistDialog = true },
                onDeletePlaylist = onDeletePlaylist,
                onPlayPlaylist = onPlayPlaylist,
                onRemoveTrack = onRemoveTrackFromPlaylist,
                onPlayHistoryItem = onPlayHistoryItem,
                onClearHistory = onClearHistory,
                modifier = Modifier.weight(1f)
            )
        } else {
            AudioFxAndSettingsSection(
                audioFxState = audioFxState,
                onEqEnabledChange = onEqEnabledChange,
                onBassBoostEnabledChange = onBassBoostEnabledChange,
                onBandLevelChange = onBandLevelChange,
                onBassStrengthChange = onBassStrengthChange,
                onApplyPreset = onApplyPreset,
                onOpenSavePresetDialog = { showSavePresetDialog = true },
                onDeletePreset = onDeletePreset,
                onToggleNeonEdge = onToggleNeonEdge,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showCreatePlaylistDialog) {
        TextInputDialog(
            title = stringResource(R.string.create_playlist),
            hint = "Playlist name (e.g., Late Night Drive)",
            confirmLabel = "Create",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreatePlaylistDialog = false
            }
        )
    }

    if (showSavePresetDialog) {
        TextInputDialog(
            title = stringResource(R.string.save_preset),
            hint = "Preset name (e.g., Car Subwoofer)",
            confirmLabel = "Save",
            onDismiss = { showSavePresetDialog = false },
            onConfirm = { name ->
                onSavePreset(name)
                showSavePresetDialog = false
            }
        )
    }
}

@Composable
private fun PlaylistsAndHistorySection(
    playlists: List<PlaylistWithTracks>,
    playHistory: List<PlayHistoryEntity>,
    onOpenCreateDialog: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayPlaylist: (PlaylistWithTracks, Int) -> Unit,
    onRemoveTrack: (Long, String) -> Unit,
    onPlayHistoryItem: (PlayHistoryEntity) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Local Playlists",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Button(
                    onClick = onOpenCreateDialog,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.create_playlist))
                }
            }
        }

        items(playlists, key = { it.playlist.id }) { item ->
            PlaylistCard(
                playlistWithTracks = item,
                onPlayAll = { onPlayPlaylist(item, 0) },
                onPlayTrack = { idx -> onPlayPlaylist(item, idx) },
                onDeletePlaylist = { onDeletePlaylist(item.playlist.id) },
                onRemoveTrack = { url -> onRemoveTrack(item.playlist.id, url) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = NeonRed
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Play History",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (playHistory.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear", color = NeonRedBright)
                    }
                }
            }
        }

        if (playHistory.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tracks you stream will appear here for instant replay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(playHistory, key = { it.videoUrl }) { entry ->
                HistoryRow(entry = entry, onClick = { onPlayHistoryItem(entry) })
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlistWithTracks: PlaylistWithTracks,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onDeletePlaylist: () -> Unit,
    onRemoveTrack: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlistWithTracks.playlist.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${playlistWithTracks.tracks.size} tracks · Tap to ${if (expanded) "collapse" else "view"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (playlistWithTracks.tracks.isNotEmpty()) {
                        IconButton(
                            onClick = onPlayAll,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play playlist",
                                tint = NeonRedBright
                            )
                        }
                    }
                    IconButton(
                        onClick = onDeletePlaylist,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete playlist",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                if (playlistWithTracks.tracks.isEmpty()) {
                    Text(
                        text = "No tracks added yet. Tap + on any search result to add songs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    playlistWithTracks.tracks.forEachIndexed { index, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPlayTrack(index) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = track.thumbnailUrl,
                                contentDescription = track.title,
                                placeholder = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                                error = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.channelName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onRemoveTrack(track.videoUrl) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove from playlist",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: PlayHistoryEntity,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = entry.thumbnailUrl,
                contentDescription = entry.title,
                placeholder = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                error = painterResource(R.drawable.img_vinyl_cover_1796444019172),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.channelName} · ${formatDurationSeconds(entry.durationSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play from history",
                tint = NeonRedBright
            )
        }
    }
}

@Composable
private fun AudioFxAndSettingsSection(
    audioFxState: AudioFxState,
    onEqEnabledChange: (Boolean) -> Unit,
    onBassBoostEnabledChange: (Boolean) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassStrengthChange: (Int) -> Unit,
    onApplyPreset: (AudioPreset) -> Unit,
    onOpenSavePresetDialog: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onToggleNeonEdge: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Equalizer Master Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Multi-Band Equalizer",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (audioFxState.isAttachedToSession) {
                                        SuccessGreen.copy(alpha = 0.16f)
                                    } else {
                                        ObsidianElevated
                                    }
                                ) {
                                    Text(
                                        text = if (audioFxState.isAttachedToSession) "DSP ACTIVE" else "STANDBY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (audioFxState.isAttachedToSession) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Active preset: ${audioFxState.activePresetName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonRedBright
                            )
                        }
                        Switch(
                            checked = audioFxState.isEqEnabled,
                            onCheckedChange = onEqEnabledChange,
                            modifier = Modifier.testTag("eq_master_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonRed,
                                uncheckedTrackColor = ObsidianElevated
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Preset Selector Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(audioFxState.presets, key = { it.name }) { preset ->
                            val selected = audioFxState.activePresetName == preset.name
                            FilterChip(
                                selected = selected,
                                onClick = { onApplyPreset(preset) },
                                label = { Text(preset.name) },
                                trailingIcon = if (!preset.isBuiltIn) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete preset",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onDeletePreset(preset.name) }
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianElevated,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = NeonRedSurface,
                                    selectedLabelColor = NeonRedBright
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = NeonRed
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // EQ Band Sliders
                    val minMb = audioFxState.minBandLevelMb.toFloat()
                    val maxMb = audioFxState.maxBandLevelMb.toFloat().coerceAtLeast(minMb + 1f)

                    audioFxState.bands.forEach { band ->
                        val dbValue = band.levelMb / 100f
                        val dbSign = if (dbValue > 0f) "+" else ""
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = band.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format("%s%.1f dB", dbSign, dbValue),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (band.levelMb != 0) NeonRedBright else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Slider(
                                value = band.levelMb.toFloat(),
                                onValueChange = { newVal ->
                                    onBandLevelChange(band.index, newVal.toInt())
                                },
                                valueRange = minMb..maxMb,
                                enabled = audioFxState.isEqEnabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = NeonRedBright,
                                    activeTrackColor = NeonRed,
                                    inactiveTrackColor = ObsidianBorder
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = onOpenSavePresetDialog,
                        border = BorderStroke(1.dp, NeonRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_preset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = NeonRedBright
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.save_preset), color = NeonRedBright)
                    }
                }
            }
        }

        // Subwoofer / BassBoost Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Speaker,
                                contentDescription = null,
                                tint = NeonRed
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Subwoofer Bass Boost",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${(audioFxState.bassStrength / 10)}% punch",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonRedBright
                                )
                            }
                        }
                        Switch(
                            checked = audioFxState.isBassBoostEnabled,
                            onCheckedChange = onBassBoostEnabledChange,
                            modifier = Modifier.testTag("bass_boost_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonRed,
                                uncheckedTrackColor = ObsidianElevated
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Slider(
                        value = audioFxState.bassStrength.toFloat(),
                        onValueChange = { onBassStrengthChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = audioFxState.isBassBoostEnabled,
                        modifier = Modifier.testTag("bass_boost_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonRedBright,
                            activeTrackColor = NeonRed,
                            inactiveTrackColor = ObsidianBorder
                        )
                    )
                }
            }
        }

        // Neon Flex Edge Lighting Preference Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Neon Flex Edge Lighting",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Glowing crimson edge border reactive to playback",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = audioFxState.neonEdgeEnabled,
                        onCheckedChange = onToggleNeonEdge,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = NeonRed,
                            uncheckedTrackColor = ObsidianElevated
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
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

@Composable
private fun TextInputDialog(
    title: String,
    hint: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(hint) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonRed,
                    unfocusedBorderColor = ObsidianBorder,
                    cursorColor = NeonRed
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonRed)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
