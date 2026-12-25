package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CineBoxDao {
    // --- Media ---
    @Query("SELECT * FROM media_items ORDER BY uploadedAt DESC, id DESC")
    fun observeAllMedia(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE remoteId IS NOT NULL")
    suspend fun getRemoteMedia(): List<MediaEntity>

    @Query("SELECT * FROM media_items WHERE remoteId IS NOT NULL AND type = :type")
    suspend fun getRemoteMediaByType(type: String): List<MediaEntity>

    @Query("DELETE FROM media_items WHERE remoteId IS NOT NULL AND type = :type")
    suspend fun deleteRemoteMediaByType(type: String)

    @Transaction
    suspend fun replaceRemoteMediaType(type: String, items: List<MediaEntity>) {
        val existing = getRemoteMediaByType(type).associateBy { it.remoteId }
        val preserved = items.map { item ->
            item.copy(isWatchlisted = existing[item.remoteId]?.isWatchlisted ?: item.isWatchlisted)
        }
        deleteRemoteMediaByType(type)
        if (preserved.isNotEmpty()) insertMediaList(preserved)
    }

    @Query("SELECT COUNT(*) FROM media_items")
    suspend fun getMediaCount(): Int

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: Int): MediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(item: MediaEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaList(items: List<MediaEntity>)

    @Query("UPDATE media_items SET isWatchlisted = :watchlisted WHERE id = :id")
    suspend fun setWatchlisted(id: Int, watchlisted: Boolean)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteMediaById(id: Int)

    @Query("DELETE FROM media_items WHERE isAdminAdded = 0 AND isWatchlisted = 0")
    suspend fun deleteDemoMedia()

    @Query("SELECT * FROM media_items WHERE isWatchlisted = 1 ORDER BY uploadedAt DESC")
    fun observeWatchlistedMedia(): Flow<List<MediaEntity>>

    // --- Banners ---
    @Query("SELECT * FROM banners ORDER BY isAdminAdded DESC, sortOrder ASC, createdAt DESC")
    fun observeAllBanners(): Flow<List<BannerEntity>>

    @Query("DELETE FROM banners WHERE remoteId IS NOT NULL")
    suspend fun deleteRemoteBanners()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBanners(banners: List<BannerEntity>)

    @Transaction
    suspend fun replaceRemoteBanners(banners: List<BannerEntity>) {
        deleteRemoteBanners()
        if (banners.isNotEmpty()) insertBanners(banners)
    }

    @Query("SELECT COUNT(*) FROM banners")
    suspend fun getBannerCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBanner(banner: BannerEntity): Long

    @Query("DELETE FROM banners WHERE id = :id")
    suspend fun deleteBannerById(id: Int)

    @Query("DELETE FROM banners WHERE isAdminAdded = 0")
    suspend fun deleteDemoBanners()

    // --- Downloads ---
    @Query("SELECT * FROM downloads ORDER BY addedAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getDownloadByMediaId(mediaId: Int): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED'")
    suspend fun getCompletedDownloads(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadEntity)

    @Query("UPDATE downloads SET status = :status, speedMbps = :speedMbps WHERE mediaId = :mediaId")
    suspend fun updateDownloadStatus(mediaId: Int, status: String, speedMbps: Float)

    @Query(
        "UPDATE downloads SET downloadedMb = :downloadedMb, totalMb = :totalMb, progressPercent = :progress, " +
            "speedMbps = :speedMbps, status = :status, localPath = :localPath, sourceUrl = :sourceUrl, " +
            "headersJson = :headersJson, errorMessage = :errorMessage WHERE mediaId = :mediaId",
    )
    suspend fun updateDownloadProgress(
        mediaId: Int,
        downloadedMb: Float,
        totalMb: Float,
        progress: Int,
        speedMbps: Float,
        status: String,
        localPath: String,
        sourceUrl: String,
        headersJson: String,
        errorMessage: String?,
    )

    @Query("UPDATE downloads SET localPath = :localPath WHERE mediaId = :mediaId")
    suspend fun updateDownloadLocalPath(mediaId: Int, localPath: String)

    @Query("DELETE FROM downloads WHERE mediaId = :mediaId")
    suspend fun deleteDownload(mediaId: Int)

    @Query("DELETE FROM downloads WHERE status = 'COMPLETED'")
    suspend fun clearCompletedDownloads()
}
