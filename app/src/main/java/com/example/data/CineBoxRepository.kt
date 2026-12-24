package com.example.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class CineBoxRepository(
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

    val watchlistedMedia: Flow<List<MediaEntity>> = dao.observeWatchlistedMedia()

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

    fun startDownload(item: MediaEntity) {
        scope.launch(Dispatchers.IO) {
            val existing = dao.getDownloadByMediaId(item.id)
            if (existing?.statusEnum == DownloadStatus.COMPLETED) return@launch
            if (existing?.statusEnum == DownloadStatus.DOWNLOADING && downloadJobs[item.id]?.isActive == true) {
                return@launch
            }
            val startDownloaded = existing?.downloadedMb ?: 0f
            val startProgress = existing?.progressPercent ?: 0
            dao.upsertDownload(
                DownloadEntity(
                    mediaId = item.id,
                    title = item.title,
                    type = item.type,
                    quality = item.quality,
                    artPreset = item.artPreset,
                    customImageUri = item.customImageUri,
                    tintIndex = item.tintIndex,
                    totalMb = item.sizeMb,
                    downloadedMb = startDownloaded,
                    progressPercent = startProgress,
                    speedMbps = 12.4f,
                    status = DownloadStatus.DOWNLOADING.name,
                    addedAt = existing?.addedAt ?: System.currentTimeMillis(),
                ),
            )
            launchProgressLoop(item.id, item.sizeMb, startDownloaded)
        }
    }

    fun pauseDownload(mediaId: Int) {
        downloadJobs.remove(mediaId)?.cancel()
        scope.launch(Dispatchers.IO) {
            dao.updateDownloadStatus(mediaId, DownloadStatus.PAUSED.name, 0f)
        }
    }

    fun resumeDownload(mediaId: Int) {
        scope.launch(Dispatchers.IO) {
            val existing = dao.getDownloadByMediaId(mediaId) ?: return@launch
            if (existing.statusEnum == DownloadStatus.COMPLETED) return@launch
            dao.updateDownloadStatus(mediaId, DownloadStatus.DOWNLOADING.name, 14.2f)
            launchProgressLoop(mediaId, existing.totalMb, existing.downloadedMb)
        }
    }

    fun cancelDownload(mediaId: Int) {
        downloadJobs.remove(mediaId)?.cancel()
        scope.launch(Dispatchers.IO) {
            dao.deleteDownload(mediaId)
        }
    }

    fun clearCompletedDownloads() {
        scope.launch(Dispatchers.IO) {
            dao.clearCompletedDownloads()
        }
    }

    private fun launchProgressLoop(mediaId: Int, totalMb: Float, initialMb: Float) {
        downloadJobs.remove(mediaId)?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            var currentMb = initialMb
            while (isActive && currentMb < totalMb) {
                delay(420L)
                val speed = 8.5f + Random.nextFloat() * 14.0f // realistic MB/s readout
                currentMb = (currentMb + speed * 2.2f).coerceAtMost(totalMb)
                val progress = ((currentMb / totalMb) * 100f).toInt().coerceIn(0, 100)
                val isDone = currentMb >= totalMb
                dao.updateDownloadProgress(
                    mediaId = mediaId,
                    downloadedMb = currentMb,
                    progress = progress,
                    speedMbps = if (isDone) 0f else speed,
                    status = if (isDone) DownloadStatus.COMPLETED.name else DownloadStatus.DOWNLOADING.name,
                )
                if (isDone) break
            }
            downloadJobs.remove(mediaId)
        }
        downloadJobs[mediaId] = job
    }
}
