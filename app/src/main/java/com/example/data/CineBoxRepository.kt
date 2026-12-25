package com.example.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class CineBoxRepository(
    private val context: Context,
    private val dao: CineBoxDao,
    private val prefs: ThemePreferences,
    private val scope: CoroutineScope,
) {
    val allMedia: Flow<List<MediaEntity>> = dao.observeAllMedia()
    val allBanners: Flow<List<BannerEntity>> = dao.observeAllBanners()
    val allDownloads: Flow<List<DownloadEntity>> = dao.observeAllDownloads()
    val selectedTheme = prefs.selectedTheme
    val adminModeEnabled = prefs.adminModeEnabled
    val profileName = prefs.profileName
    val profilePhotoUri = prefs.profilePhotoUri

    private val downloadJobs = ConcurrentHashMap<Int, Job>()

    // App-owned Movies folder survives normal APK updates.
    private fun offlineFolder(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        return File(base, "MovieBox").apply { mkdirs() }
    }

    init {
        // Migrate existing completed downloads safely; delete the old file only after copy succeeds.
        scope.launch(Dispatchers.IO) {
            val targetFolder = offlineFolder()
            dao.getCompletedDownloads().forEach { item ->
                val old = item.localPath.takeIf { it.isNotBlank() }?.let(::File) ?: return@forEach
                if (!old.isFile || old.parentFile == targetFolder) return@forEach
                val destination = File(targetFolder, old.name)
                runCatching {
                    old.copyTo(destination, overwrite = true)
                    dao.updateDownloadLocalPath(item.mediaId, destination.absolutePath)
                    old.delete()
                }
            }
        }
    }
    private val downloadCalls = ConcurrentHashMap<Int, Call>()
    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val watchlistedMedia: Flow<List<MediaEntity>> = dao.observeWatchlistedMedia()

    suspend fun replaceRemoteMediaType(type: String, items: List<MediaEntity>) {
        dao.replaceRemoteMediaType(type, items)
    }

    suspend fun remoteMediaSnapshot(): List<MediaEntity> = dao.getRemoteMedia()

    suspend fun replaceRemoteBanners(items: List<BannerEntity>) {
        dao.replaceRemoteBanners(items)
    }

    suspend fun clearDemoSeededData() {
        dao.deleteDemoMedia()
        dao.deleteDemoBanners()
    }

    suspend fun setTheme(style: com.example.ui.theme.CineBoxThemeStyle) = prefs.setTheme(style)

    suspend fun setAdminMode(enabled: Boolean) = prefs.setAdminMode(enabled)

    suspend fun setProfileName(name: String) = prefs.setProfileName(name)

    suspend fun setProfilePhotoUri(uri: String?) = prefs.setProfilePhotoUri(uri)

    suspend fun toggleWatchlist(item: MediaEntity) {
        val next = !item.isWatchlisted
        val existing = dao.getMediaById(item.id)
        if (existing != null) {
            dao.setWatchlisted(item.id, next)
        } else {
            dao.insertMedia(item.copy(isWatchlisted = next))
        }
    }

    suspend fun addBanner(
        title: String,
        subtitle: String,
        badge: String,
        mediaType: ContentType,
        artPreset: String,
        customImageUri: String?,
        rating: Float,
    ) {
        val banner = BannerEntity(
            title = title.trim(),
            subtitle = subtitle.trim().ifEmpty { "Featured ${mediaType.label} • Admin Upload" },
            badge = badge.trim().ifEmpty { "ADMIN" }.uppercase(),
            mediaType = mediaType.name,
            artPreset = artPreset,
            customImageUri = customImageUri,
            tintIndex = Random.nextInt(0, 6),
            cropIndex = Random.nextInt(0, 4),
            rating = rating.coerceIn(1f, 10f),
            isAdminAdded = true,
            sortOrder = 0,
            createdAt = System.currentTimeMillis(),
        )
        dao.insertBanner(banner)
    }

    suspend fun deleteBanner(id: Int) {
        dao.deleteBannerById(id)
    }

    suspend fun addMediaItem(
        title: String,
        type: ContentType,
        year: Int,
        rating: Float,
        genre: String,
        duration: String,
        quality: String,
        description: String,
        artPreset: String,
        customImageUri: String?,
        alsoAddToBanner: Boolean,
    ) {
        val insertedId = dao.insertMedia(
            MediaEntity(
                title = title.trim(),
                type = type.name,
                year = year,
                rating = rating.coerceIn(1f, 10f),
                genre = genre.trim().ifEmpty { "Action" },
                duration = duration.trim().ifEmpty { if (type == ContentType.MOVIE) "2h 05m" else "S1 • 8 Eps" },
                quality = quality.trim().ifEmpty { "4K HDR" },
                description = description.trim().ifEmpty { "Freshly uploaded ${type.label} added by admin." },
                artPreset = artPreset,
                customImageUri = customImageUri,
                tintIndex = Random.nextInt(0, 6),
                cropIndex = Random.nextInt(0, 4),
                sizeMb = if (type == ContentType.MOVIE) 1180f else 620f,
                isAdminAdded = true,
                uploadedAt = System.currentTimeMillis(),
            ),
        )
        if (alsoAddToBanner) {
            dao.insertBanner(
                BannerEntity(
                    title = title.trim(),
                    subtitle = "$quality • $genre • Recently Uploaded",
                    badge = if (type == ContentType.ANIME) "ANIME" else if (type == ContentType.SERIES) "SERIES" else "NEW",
                    mediaType = type.name,
                    linkedMediaId = insertedId.toInt(),
                    artPreset = artPreset,
                    customImageUri = customImageUri,
                    tintIndex = 0,
                    cropIndex = 0,
                    rating = rating.coerceIn(1f, 10f),
                    isAdminAdded = true,
                    sortOrder = 0,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun deleteMediaItem(id: Int) {
        dao.deleteMediaById(id)
    }

    fun startDownload(item: MediaEntity, sources: List<com.example.data.api.StreamSourceOption>) {
        if (sources.isEmpty()) return
        val job = scope.launch(Dispatchers.IO) {
            val existing = dao.getDownloadByMediaId(item.id)
            if (existing?.statusEnum == DownloadStatus.COMPLETED &&
                existing.localPath.isNotBlank() && File(existing.localPath).isFile
            ) return@launch

            val entry = DownloadEntity(
                mediaId = item.id,
                title = item.title,
                type = item.type,
                quality = item.quality,
                artPreset = item.artPreset,
                customImageUri = item.customImageUri,
                tintIndex = item.tintIndex,
                totalMb = existing?.totalMb ?: 0f,
                downloadedMb = existing?.downloadedMb ?: 0f,
                progressPercent = existing?.progressPercent ?: 0,
                speedMbps = 0f,
                status = DownloadStatus.DOWNLOADING.name,
                localPath = existing?.localPath.orEmpty(),
                sourceUrl = existing?.sourceUrl.orEmpty(),
                headersJson = existing?.headersJson ?: "{}",
                errorMessage = null,
                addedAt = existing?.addedAt ?: System.currentTimeMillis(),
            )
            dao.upsertDownload(entry)
            performRealDownload(entry, sources)
        }
        downloadJobs[item.id] = job
    }

    private suspend fun performRealDownload(
        entry: DownloadEntity,
        sources: List<com.example.data.api.StreamSourceOption>,
    ) {
        val folder = offlineFolder()
        var lastError = "No valid full-length download source was available."

        for (source in sources.distinctBy { it.url }) {
            if (!kotlin.coroutines.coroutineContext.isActive) throw CancellationException()
            val cleanUrl = source.url.trim()
            if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) continue
            val lower = cleanUrl.substringBefore('?').lowercase()
            // A source may describe its playback format as HLS while also carrying a separate
            // direct downloadUrl. Trust the actual selected URL; MIME validation catches playlists.
            if (lower.endsWith(".m3u8") || lower.endsWith(".mpd") || lower.endsWith(".ism")) {
                lastError = "This source is an adaptive stream, not a direct video file. A full offline package is required."
                continue
            }

            val ext = fileExtension(cleanUrl, source.format)
            val safeTitle = entry.title.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(70)
                .ifBlank { "video" }
            val target = File(folder, "${safeTitle}_${entry.mediaId}.$ext")
            val previousPath = entry.localPath.takeIf { it.isNotBlank() }?.let(::File)
            if (previousPath != null && previousPath.absolutePath != target.absolutePath) {
                previousPath.delete()
            }
            var offset = if (entry.sourceUrl == cleanUrl && target.isFile) target.length() else 0L
            if (offset == 0L && target.exists()) target.delete()

            val requestBuilder = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "*/*")
                .header("User-Agent", source.headers.entries.firstOrNull {
                    it.key.equals("User-Agent", true)
                }?.value ?: "MovieBox2.0/1.0 (Android)")
            source.headers.forEach { (key, value) ->
                if (key.isNotBlank() && value.isNotBlank() &&
                    !key.equals("Host", true) && !key.equals("Content-Length", true)
                ) requestBuilder.header(key, value)
            }
            if (offset > 0L) requestBuilder.header("Range", "bytes=$offset-")

            val call = downloadClient.newCall(requestBuilder.build())
            downloadCalls[entry.mediaId] = call
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = "Download server returned HTTP ${response.code}."
                        return@use
                    }
                    val body = response.body ?: run {
                        lastError = "Download server returned an empty response."
                        return@use
                    }
                    val mime = response.header("Content-Type").orEmpty().substringBefore(';').lowercase()
                    if (mime.contains("text/html") || mime.contains("json") ||
                        mime.contains("mpegurl") || mime.contains("dash+xml")
                    ) {
                        lastError = "The API returned a webpage or playlist instead of a video file."
                        return@use
                    }

                    val append = response.code == 206 && offset > 0L
                    if (!append) {
                        offset = 0L
                        target.delete()
                    }
                    val contentRangeTotal = Regex("/(\\d+)$")
                        .find(response.header("Content-Range").orEmpty())
                        ?.groupValues?.getOrNull(1)?.toLongOrNull()
                    val responseLength = body.contentLength()
                    val totalBytes = contentRangeTotal
                        ?: if (responseLength >= 0L) offset + responseLength else -1L
                    val headersJson = JSONObject(source.headers).toString()
                    var downloaded = offset
                    var lastReportedBytes = downloaded
                    var lastReportAt = System.currentTimeMillis()

                    // Persist the exact URL/headers before transfer so pause/resume survives.
                    dao.updateDownloadProgress(
                        mediaId = entry.mediaId,
                        downloadedMb = offset / 1024f / 1024f,
                        totalMb = if (totalBytes > 0L) totalBytes / 1024f / 1024f else 0f,
                        progress = if (totalBytes > 0L) ((offset * 100L) / totalBytes).toInt().coerceIn(0, 99) else 0,
                        speedMbps = 0f,
                        status = DownloadStatus.DOWNLOADING.name,
                        localPath = target.absolutePath,
                        sourceUrl = cleanUrl,
                        headersJson = JSONObject(source.headers).toString(),
                        errorMessage = null,
                    )

                    // Stream bytes directly to app-private storage; never simulate progress or buffer the whole file.
                    body.byteStream().use { input ->
                        java.io.FileOutputStream(target, append).buffered(128 * 1024).use { output ->
                            val buffer = ByteArray(128 * 1024)
                            while (true) {
                                if (!kotlin.coroutines.coroutineContext.isActive) throw CancellationException()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (downloaded - lastReportedBytes >= 512 * 1024L || now - lastReportAt >= 700L) {
                                    val elapsed = ((now - lastReportAt).coerceAtLeast(1L)) / 1000f
                                    val speed = ((downloaded - lastReportedBytes) / 1024f / 1024f) / elapsed
                                    val percent = if (totalBytes > 0L) {
                                        ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                    } else 0
                                    dao.updateDownloadProgress(
                                        mediaId = entry.mediaId,
                                        downloadedMb = downloaded / 1024f / 1024f,
                                        totalMb = if (totalBytes > 0L) totalBytes / 1024f / 1024f else 0f,
                                        progress = percent,
                                        speedMbps = speed,
                                        status = DownloadStatus.DOWNLOADING.name,
                                        localPath = target.absolutePath,
                                        sourceUrl = cleanUrl,
                                        headersJson = headersJson,
                                        errorMessage = null,
                                    )
                                    lastReportedBytes = downloaded
                                    lastReportAt = now
                                }
                            }
                            output.flush()
                        }
                    }

                    val actualBytes = target.length()
                    val looksLikeVideo = mime.startsWith("video/") ||
                        mime == "application/octet-stream" ||
                        ext in setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "flv")
                    if (actualBytes < 1024L || !looksLikeVideo ||
                        (totalBytes > 0L && actualBytes < totalBytes)
                    ) {
                        target.delete()
                        lastError = "The downloaded file was incomplete or was not a playable video."
                        return@use
                    }

                    dao.updateDownloadProgress(
                        mediaId = entry.mediaId,
                        downloadedMb = actualBytes / 1024f / 1024f,
                        totalMb = actualBytes / 1024f / 1024f,
                        progress = 100,
                        speedMbps = 0f,
                        status = DownloadStatus.COMPLETED.name,
                        localPath = target.absolutePath,
                        sourceUrl = cleanUrl,
                        headersJson = headersJson,
                        errorMessage = null,
                    )
                    lastError = ""
                    return
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (!kotlin.coroutines.coroutineContext.isActive) throw CancellationException()
                lastError = error.message ?: "Network error while downloading this source."
                target.delete()
            } finally {
                downloadCalls.remove(entry.mediaId)
            }
            if (lastError.isBlank()) return
        }

        dao.updateDownloadProgress(
            mediaId = entry.mediaId,
            downloadedMb = 0f,
            totalMb = 0f,
            progress = 0,
            speedMbps = 0f,
            status = DownloadStatus.PAUSED.name,
            localPath = "",
            sourceUrl = "",
            headersJson = "{}",
            errorMessage = lastError,
        )
    }

    private fun fileExtension(url: String, format: String?): String {
        val path = runCatching { Uri.parse(url).lastPathSegment.orEmpty() }.getOrDefault("")
        val ext = path.substringAfterLast('.', "").lowercase()
        if (ext in setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "flv")) return ext
        return when (format?.uppercase()) {
            "MKV", "MATROSKA" -> "mkv"
            "WEBM" -> "webm"
            else -> "mp4"
        }
    }

    fun pauseDownload(mediaId: Int) {
        downloadCalls.remove(mediaId)?.cancel()
        downloadJobs.remove(mediaId)?.cancel()
        scope.launch(Dispatchers.IO) {
            dao.updateDownloadStatus(mediaId, DownloadStatus.PAUSED.name, 0f)
        }
    }

    fun resumeDownload(mediaId: Int) {
        scope.launch(Dispatchers.IO) {
            val existing = dao.getDownloadByMediaId(mediaId) ?: return@launch
            if (existing.statusEnum == DownloadStatus.COMPLETED) return@launch
            if (existing.sourceUrl.isBlank()) {
                dao.updateDownloadStatus(mediaId, DownloadStatus.PAUSED.name, 0f)
                return@launch
            }
            val headers = runCatching {
                val json = JSONObject(existing.headersJson)
                buildMap {
                    val keys = json.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        put(key, json.optString(key))
                    }
                }
            }.getOrDefault(emptyMap())
            val source = com.example.data.api.StreamSourceOption(
                label = existing.quality,
                url = existing.sourceUrl,
                quality = existing.quality,
                headers = headers,
            )
            val job = scope.launch(Dispatchers.IO) { performRealDownload(existing, listOf(source)) }
            downloadJobs[mediaId] = job
        }
    }

    fun cancelDownload(mediaId: Int) {
        downloadCalls.remove(mediaId)?.cancel()
        downloadJobs.remove(mediaId)?.cancel()
        scope.launch(Dispatchers.IO) {
            dao.getDownloadByMediaId(mediaId)?.localPath?.takeIf { it.isNotBlank() }?.let { File(it).delete() }
            dao.deleteDownload(mediaId)
        }
    }

    fun clearCompletedDownloads() {
        scope.launch(Dispatchers.IO) {
            dao.getCompletedDownloads().forEach { item ->
                item.localPath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
            }
            dao.clearCompletedDownloads()
        }
    }

}
