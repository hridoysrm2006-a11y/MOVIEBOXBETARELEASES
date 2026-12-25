package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class VideoQualityOption(
    val label: String,
    val height: Int,
    val group: TrackGroup? = null,
    val trackIndex: Int = -1,
    val isAuto: Boolean = false,
)

object StreamFormatHelper {
    // Public, legal developer/open-source test streams covering HLS (.m3u8), DASH (.mpd), & MP4
    const val SAMPLE_HLS_BIG_BUCK = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    const val SAMPLE_HLS_BIPBOP =
        "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"
    const val SAMPLE_MP4_SINTEL =
        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
    const val SAMPLE_MP4_TEARS =
        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4"
    const val SAMPLE_MP4_ELEPHANTS =
        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
    const val SAMPLE_DASH_ENVIVIO =
        "https://dash.akamaized.net/envivio/EnvivioDash3/manifest.mpd"

    val defaultStreamPool = listOf(
        SAMPLE_HLS_BIG_BUCK,
        SAMPLE_HLS_BIPBOP,
        SAMPLE_MP4_SINTEL,
        SAMPLE_MP4_TEARS,
        SAMPLE_DASH_ENVIVIO,
        SAMPLE_MP4_ELEPHANTS,
    )

    fun resolveStreamUrl(rawUrl: String): String = rawUrl.trim()

    fun detectFormatBadge(url: String): String {
        val lower = url.lowercase().substringBefore('?')
        return when {
            lower.endsWith(".m3u8") || lower.contains("m3u8") -> "HLS • M3U8"
            lower.endsWith(".mpd") || lower.contains(".mpd") -> "DASH • MPD"
            lower.endsWith(".ism") || lower.contains(".ism/") || lower.endsWith(".isml") -> "SMOOTH"
            lower.endsWith(".mkv") -> "WEB-DL • MKV"
            lower.endsWith(".webm") -> "WEBM"
            lower.endsWith(".ts") -> "MPEG-TS"
            lower.endsWith(".mov") -> "MOV"
            lower.endsWith(".avi") -> "AVI"
            lower.endsWith(".flv") -> "FLV"
            lower.endsWith(".mp4") || lower.endsWith(".m4v") -> "WEB-DL • MP4"
            else -> "AUTO STREAM"
        }
    }

    private fun detectMimeType(url: String): String? {
        val lower = url.lowercase().substringBefore('?')
        return when {
            lower.endsWith(".m3u8") || lower.contains(".m3u8") -> MimeTypes.APPLICATION_M3U8
            lower.endsWith(".mpd") || lower.contains(".mpd") -> MimeTypes.APPLICATION_MPD
            lower.endsWith(".ism") || lower.contains(".ism/") || lower.endsWith(".isml") -> MimeTypes.APPLICATION_SS
            // Let Media3 auto-sniff extensionless URLs (movielinkbd often serves MKV/WebM labeled as mp4)
            else -> null
        }
    }

    fun buildMediaItem(url: String, title: String): MediaItem {
        val trimmed = url.trim()
        val builder = MediaItem.Builder()
            .setUri(Uri.parse(trimmed))
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(title)
                    .build(),
            )
        detectMimeType(trimmed)?.let { builder.setMimeType(it) }
        return builder.build()
    }

    private val sharedStreamClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(okhttp3.ConnectionPool(8, 2, TimeUnit.MINUTES))
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @OptIn(UnstableApi::class)
    fun buildExoPlayer(
        context: Context,
        headers: Map<String, String> = emptyMap(),
        bufferMs: Int = 15_000,
    ): Pair<ExoPlayer, DefaultTrackSelector> {
        val userAgent = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
            ?: "MovieBox2.0/1.0 (Android; Media3-1.5.1)"
        val filteredHeaders = headers
            .filterKeys { !it.equals("User-Agent", ignoreCase = true) && !it.equals("Accept-Encoding", ignoreCase = true) }
            .toMutableMap()
            .apply { put("Accept-Encoding", "identity") }

        val httpDataSourceFactory = OkHttpDataSource.Factory(sharedStreamClient)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(filteredHeaders)

        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)

        // Default extractors without CBR seeking so Matroska/WebM cues seek cleanly on large full-length streams
        val extractorsFactory = DefaultExtractorsFactory()

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)

        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true),
            )
        }

        // Fast-start buffer: begin playback after 0.8s buffered while keeping 90s ahead smoothly
        val minBufferMs = bufferMs.coerceIn(3_000, 60_000)
        val maxBufferMs = (minBufferMs * 6).coerceIn(30_000, 180_000)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ minBufferMs,
                /* maxBufferMs = */ maxBufferMs,
                /* bufferForPlaybackMs = */ 800,
                /* bufferForPlaybackAfterRebufferMs = */ 2_000,
            )
            .build()

        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()

        return player to trackSelector
    }

    @OptIn(UnstableApi::class)
    fun extractVideoQualities(tracks: Tracks): List<VideoQualityOption> {
        val result = mutableListOf(VideoQualityOption(label = "Auto", height = 0, isAuto = true))
        val seenHeights = mutableSetOf<Int>()
        for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_VIDEO) {
                for (i in 0 until group.length) {
                    if (group.isTrackSupported(i)) {
                        val format = group.getTrackFormat(i)
                        val h = format.height
                        if (h > 0 && seenHeights.add(h)) {
                            val label = when {
                                h >= 2160 -> "${h}p (4K)"
                                h >= 1080 -> "${h}p (FHD)"
                                h >= 720 -> "${h}p (HD)"
                                else -> "${h}p"
                            }
                            result.add(
                                VideoQualityOption(
                                    label = label,
                                    height = h,
                                    group = group.mediaTrackGroup,
                                    trackIndex = i,
                                ),
                            )
                        }
                    }
                }
            }
        }
        return result.sortedWith(compareByDescending<VideoQualityOption> { it.isAuto }.thenByDescending { it.height })
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L || ms == C.TIME_UNSET) return "00:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }
}
