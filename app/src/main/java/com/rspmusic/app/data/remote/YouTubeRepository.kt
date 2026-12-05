package com.rspmusic.app.data.remote

import com.rspmusic.app.data.model.ExtractedStreams
import com.rspmusic.app.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.atomic.AtomicBoolean

class YouTubeRepository {

    private fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(OkHttpDownloader.getInstance(), Localization("en", "US"))
        }
    }

    suspend fun searchVideos(query: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val trimmedQuery = query.trim()
            if (trimmedQuery.isEmpty()) return@runCatching emptyList()

            val ytService = ServiceList.YouTube
            val searchExtractor = ytService.getSearchExtractor(trimmedQuery)
            searchExtractor.fetchPage()

            searchExtractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .map { item ->
                    val bestThumb = item.thumbnails
                        .maxByOrNull { it.width * it.height }
                        ?.url
                        .orEmpty()
                    val videoId = extractVideoId(item.url)
                    VideoItem(
                        id = videoId,
                        url = item.url,
                        title = item.name.orEmpty(),
                        channelName = item.uploaderName.orEmpty().ifBlank { "YouTube" },
                        thumbnailUrl = bestThumb,
                        durationSeconds = item.duration
                    )
                }
        }
    }

    suspend fun extractStreams(videoUrl: String): Result<ExtractedStreams> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val ytService = ServiceList.YouTube
            val streamInfo = StreamInfo.getInfo(ytService, videoUrl)

            val bestProgressiveVideo = streamInfo.videoStreams
                .filter { !it.isVideoOnly && !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                        val height = it.height
                        if (height in 360..1080) height else 0
                    }.thenByDescending { it.bitrate }
                )
                .firstOrNull()

            val bestAudio = streamInfo.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                        val mime = it.format?.mimeType.orEmpty()
                        if (mime.contains("mp4") || mime.contains("m4a")) 1 else 0
                    }.thenByDescending { it.averageBitrate }
                )
                .firstOrNull()

            val bestThumb = streamInfo.thumbnails
                .maxByOrNull { it.width * it.height }
                ?.url
                .orEmpty()

            val hlsFallback = streamInfo.hlsUrl?.takeIf { it.isNotBlank() }
            val resolvedVideoUrl = bestProgressiveVideo?.content ?: hlsFallback
            val resolvedAudioUrl = bestAudio?.content ?: resolvedVideoUrl

            if (resolvedVideoUrl.isNullOrBlank() && resolvedAudioUrl.isNullOrBlank()) {
                throw IllegalStateException("No playable stream URLs found for this video.")
            }

            ExtractedStreams(
                title = streamInfo.name.orEmpty(),
                channelName = streamInfo.uploaderName.orEmpty().ifBlank { "YouTube" },
                thumbnailUrl = bestThumb,
                durationSeconds = streamInfo.duration,
                videoUrl = resolvedVideoUrl,
                audioUrl = resolvedAudioUrl,
                hlsUrl = hlsFallback,
                webUrl = videoUrl
            )
        }
    }

    private fun extractVideoId(url: String): String {
        val vIndex = url.indexOf("v=")
        if (vIndex != -1) {
            return url.substring(vIndex + 2).substringBefore("&")
        }
        return url.substringAfterLast("/").ifBlank { url.hashCode().toString() }
    }

    companion object {
        private val initialized = AtomicBoolean(false)
    }
}
