package com.rspmusic.app.data.model

data class VideoItem(
    val id: String,
    val url: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val durationSeconds: Long
)

data class ExtractedStreams(
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val videoUrl: String?,
    val audioUrl: String?,
    val hlsUrl: String?,
    val webUrl: String
)

enum class PlaybackMode {
    VIDEO,
    AUDIO_ONLY
}
