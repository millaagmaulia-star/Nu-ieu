package com.rspmusic.app.data.local

import com.rspmusic.app.data.model.VideoItem
import kotlinx.coroutines.flow.Flow

class LocalLibraryRepository(private val dao: MusicDao) {

    val playlists: Flow<List<PlaylistWithTracks>> = dao.getAllPlaylistsWithTracks()
    val history: Flow<List<PlayHistoryEntity>> = dao.getPlayHistory()

    suspend fun ensureDefaultPlaylist() {
        if (dao.getPlaylistCount() == 0) {
            dao.insertPlaylist(PlaylistEntity(name = "Favorites"))
        }
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        return dao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, item: VideoItem) {
        dao.insertTrackToPlaylist(
            PlaylistTrackEntity(
                playlistId = playlistId,
                videoUrl = item.url,
                videoId = item.id,
                title = item.title,
                channelName = item.channelName,
                thumbnailUrl = item.thumbnailUrl,
                durationSeconds = item.durationSeconds
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, videoUrl: String) {
        dao.removeTrackFromPlaylist(playlistId, videoUrl)
    }

    suspend fun recordPlayHistory(item: VideoItem) {
        dao.upsertPlayHistory(
            PlayHistoryEntity(
                videoUrl = item.url,
                videoId = item.id,
                title = item.title,
                channelName = item.channelName,
                thumbnailUrl = item.thumbnailUrl,
                durationSeconds = item.durationSeconds,
                playedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearHistory() {
        dao.clearPlayHistory()
    }
}
