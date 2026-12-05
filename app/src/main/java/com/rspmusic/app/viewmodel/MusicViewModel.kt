package com.rspmusic.app.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.rspmusic.app.audio.AudioFxManager
import com.rspmusic.app.audio.AudioFxState
import com.rspmusic.app.audio.AudioPreset
import com.rspmusic.app.data.local.LocalLibraryRepository
import com.rspmusic.app.data.local.PlayHistoryEntity
import com.rspmusic.app.data.local.PlaylistWithTracks
import com.rspmusic.app.data.local.RSPmusicDatabase
import com.rspmusic.app.data.model.ExtractedStreams
import com.rspmusic.app.data.model.PlaybackMode
import com.rspmusic.app.data.model.VideoItem
import com.rspmusic.app.data.remote.YouTubeRepository
import com.rspmusic.app.player.PlaybackService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MusicUiState(
    val searchQuery: String = "",
    val searchResults: List<VideoItem> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val queue: List<VideoItem> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: VideoItem? = null,
    val currentStreams: ExtractedStreams? = null,
    val playbackMode: PlaybackMode = PlaybackMode.VIDEO,
    val isExtracting: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackError: String? = null,
    val videoSize: VideoSize = VideoSize.UNKNOWN,
    val isInPipMode: Boolean = false,
    val statusMessage: String? = null
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val youtubeRepository = YouTubeRepository()
    private val database = RSPmusicDatabase.getInstance(application)
    private val libraryRepository = LocalLibraryRepository(database.musicDao())
    private val audioFxManager = AudioFxManager.getInstance(application)

    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    val audioFxState: StateFlow<AudioFxState> = audioFxManager.state

    val playlists: StateFlow<List<PlaylistWithTracks>> = libraryRepository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playHistory: StateFlow<List<PlayHistoryEntity>> = libraryRepository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _mediaController = MutableStateFlow<MediaController?>(null)
    val mediaController: StateFlow<MediaController?> = _mediaController.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var positionTickerJob: Job? = null
    private var pendingMediaItem: MediaItem? = null
    private var pendingSeekMs: Long = 0L

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _uiState.update {
                val controller = _mediaController.value
                val dur = controller?.duration?.takeIf { d -> d > 0 } ?: it.durationMs
                it.copy(isBuffering = buffering, durationMs = dur)
            }
            if (playbackState == Player.STATE_ENDED) {
                skipNext()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.update { it.copy(videoSize = videoSize) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    playbackError = error.localizedMessage ?: "Playback failed. Try switching mode or another track."
                )
            }
        }
    }

    init {
        viewModelScope.launch {
            libraryRepository.ensureDefaultPlaylist()
        }
        connectToPlaybackService()
    }

    fun connectToPlaybackService() {
        if (_mediaController.value != null || controllerFuture != null) return
        val app = getApplication<Application>()
        val sessionToken = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    controller.addListener(playerListener)
                    _mediaController.value = controller
                    _uiState.update {
                        it.copy(
                            isPlaying = controller.isPlaying,
                            durationMs = controller.duration.takeIf { d -> d > 0 } ?: it.durationMs,
                            currentPositionMs = controller.currentPosition.coerceAtLeast(0L)
                        )
                    }
                    if (controller.isPlaying) {
                        startPositionTicker()
                    }
                    pendingMediaItem?.let { item ->
                        val seekPos = pendingSeekMs
                        pendingMediaItem = null
                        pendingSeekMs = 0L
                        startMediaItemOnController(controller, item, seekPos)
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(playbackError = err.localizedMessage ?: "Unable to connect media session")
                    }
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun searchVideos(queryOverride: String? = null) {
        val query = (queryOverride ?: _uiState.value.searchQuery).trim()
        if (query.isEmpty()) return

        _uiState.update {
            it.copy(
                searchQuery = query,
                isSearching = true,
                searchError = null
            )
        }

        viewModelScope.launch {
            val result = youtubeRepository.searchVideos(query)
            result.fold(
                onSuccess = { items ->
                    _uiState.update {
                        it.copy(
                            searchResults = items,
                            isSearching = false,
                            searchError = if (items.isEmpty()) "No videos found for \"$query\"." else null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchError = error.localizedMessage ?: "Failed to search YouTube. Check internet connection."
                        )
                    }
                }
            )
        }
    }

    fun playVideo(item: VideoItem, queueOverride: List<VideoItem>? = null) {
        val activeQueue = queueOverride ?: _uiState.value.searchResults.ifEmpty { listOf(item) }
        val index = activeQueue.indexOfFirst { it.url == item.url }.let { if (it >= 0) it else 0 }

        _uiState.update {
            it.copy(
                queue = activeQueue,
                currentIndex = index,
                currentTrack = item,
                isExtracting = true,
                playbackError = null,
                currentPositionMs = 0L,
                durationMs = (item.durationSeconds * 1000L).coerceAtLeast(0L)
            )
        }

        viewModelScope.launch {
            libraryRepository.recordPlayHistory(item)
            val extractionResult = youtubeRepository.extractStreams(item.url)
            extractionResult.fold(
                onSuccess = { streams ->
                    _uiState.update {
                        it.copy(
                            currentStreams = streams,
                            isExtracting = false,
                            durationMs = if (streams.durationSeconds > 0) streams.durationSeconds * 1000L else it.durationMs
                        )
                    }
                    playExtractedStreams(streams, _uiState.value.playbackMode, seekPositionMs = 0L)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            playbackError = error.localizedMessage ?: "Could not extract stream URL."
                        )
                    }
                }
            )
        }
    }

    fun switchPlaybackMode(targetMode: PlaybackMode) {
        val state = _uiState.value
        if (state.playbackMode == targetMode) return

        val streams = state.currentStreams
        val currentPos = _mediaController.value?.currentPosition?.coerceAtLeast(0L) ?: state.currentPositionMs

        _uiState.update {
            it.copy(
                playbackMode = targetMode,
                playbackError = null
            )
        }

        if (streams != null) {
            playExtractedStreams(streams, targetMode, seekPositionMs = currentPos)
        }
    }

    private fun playExtractedStreams(
        streams: ExtractedStreams,
        mode: PlaybackMode,
        seekPositionMs: Long
    ) {
        val targetUri = when (mode) {
            PlaybackMode.VIDEO -> streams.videoUrl ?: streams.audioUrl
            PlaybackMode.AUDIO_ONLY -> streams.audioUrl ?: streams.videoUrl
        }

        if (targetUri.isNullOrBlank()) {
            _uiState.update { it.copy(playbackError = "Selected stream format is unavailable.") }
            return
        }

        val track = _uiState.value.currentTrack
        val metadata = MediaMetadata.Builder()
            .setTitle(streams.title.ifBlank { track?.title.orEmpty() })
            .setArtist(streams.channelName.ifBlank { track?.channelName.orEmpty() })
            .apply {
                val thumb = streams.thumbnailUrl.ifBlank { track?.thumbnailUrl.orEmpty() }
                if (thumb.isNotBlank()) {
                    setArtworkUri(Uri.parse(thumb))
                }
            }
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(targetUri)
            .setMediaId(track?.id ?: streams.webUrl)
            .setMediaMetadata(metadata)
            .build()

        val controller = _mediaController.value
        if (controller != null) {
            startMediaItemOnController(controller, mediaItem, seekPositionMs)
        } else {
            pendingMediaItem = mediaItem
            pendingSeekMs = seekPositionMs
            connectToPlaybackService()
        }
    }

    private fun startMediaItemOnController(
        controller: MediaController,
        mediaItem: MediaItem,
        seekPositionMs: Long
    ) {
        controller.setMediaItem(mediaItem)
        if (seekPositionMs > 0L) {
            controller.seekTo(seekPositionMs)
        }
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause() {
        val controller = _mediaController.value ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = _mediaController.value ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _uiState.update { it.copy(currentPositionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val controller = _mediaController.value ?: return
        val target = (controller.currentPosition + deltaMs).coerceAtLeast(0L)
        controller.seekTo(target)
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    fun skipNext() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        val nextIndex = if (state.currentIndex + 1 < state.queue.size) state.currentIndex + 1 else 0
        playVideo(state.queue[nextIndex], state.queue)
    }

    fun skipPrevious() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        val currentPos = _mediaController.value?.currentPosition ?: 0L
        if (currentPos > 4000L) {
            seekTo(0L)
            return
        }
        val prevIndex = if (state.currentIndex - 1 >= 0) state.currentIndex - 1 else state.queue.lastIndex
        playVideo(state.queue[prevIndex], state.queue)
    }

    // Neon Flex Edge Lighting
    fun setNeonEdgeEnabled(enabled: Boolean) {
        audioFxManager.setNeonEdgeEnabled(enabled)
    }

    // Audio FX Controls
    fun setEqEnabled(enabled: Boolean) = audioFxManager.setEqEnabled(enabled)
    fun setBassBoostEnabled(enabled: Boolean) = audioFxManager.setBassBoostEnabled(enabled)
    fun setBandLevel(bandIndex: Int, levelMb: Int) = audioFxManager.setBandLevel(bandIndex, levelMb)
    fun setBassStrength(strength: Int) = audioFxManager.setBassStrength(strength)
    fun applyPreset(preset: AudioPreset) = audioFxManager.applyPreset(preset)
    fun saveCustomPreset(name: String) {
        audioFxManager.saveCustomPreset(name)
        showStatus("Preset \"$name\" saved")
    }
    fun deleteCustomPreset(name: String) = audioFxManager.deleteCustomPreset(name)

    // Local Playlists & History
    fun createPlaylist(name: String) {
        viewModelScope.launch {
            val id = libraryRepository.createPlaylist(name)
            if (id > 0) showStatus("Playlist \"$name\" created")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
            showStatus("Playlist removed")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, item: VideoItem) {
        viewModelScope.launch {
            libraryRepository.addTrackToPlaylist(playlistId, item)
            showStatus("Added to playlist")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, videoUrl: String) {
        viewModelScope.launch {
            libraryRepository.removeTrackFromPlaylist(playlistId, videoUrl)
        }
    }

    fun playPlaylist(playlist: PlaylistWithTracks, startIndex: Int = 0) {
        if (playlist.tracks.isEmpty()) return
        val items = playlist.tracks.map { track ->
            VideoItem(
                id = track.videoId,
                url = track.videoUrl,
                title = track.title,
                channelName = track.channelName,
                thumbnailUrl = track.thumbnailUrl,
                durationSeconds = track.durationSeconds
            )
        }
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        playVideo(items[safeIndex], items)
    }

    fun playHistoryItem(entry: PlayHistoryEntity) {
        val item = VideoItem(
            id = entry.videoId,
            url = entry.videoUrl,
            title = entry.title,
            channelName = entry.channelName,
            thumbnailUrl = entry.thumbnailUrl,
            durationSeconds = entry.durationSeconds
        )
        playVideo(item, listOf(item))
    }

    fun clearHistory() {
        viewModelScope.launch {
            libraryRepository.clearHistory()
            showStatus("Play history cleared")
        }
    }

    fun setInPipMode(inPip: Boolean) {
        _uiState.update { it.copy(isInPipMode = inPip) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(playbackError = null, searchError = null) }
    }

    private fun showStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = viewModelScope.launch {
            while (isActive) {
                val controller = _mediaController.value
                if (controller != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0 } ?: _uiState.value.durationMs
                    _uiState.update { it.copy(currentPositionMs = pos, durationMs = dur) }
                }
                delay(400L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    override fun onCleared() {
        stopPositionTicker()
        _mediaController.value?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _mediaController.value = null
        super.onCleared()
    }
}
