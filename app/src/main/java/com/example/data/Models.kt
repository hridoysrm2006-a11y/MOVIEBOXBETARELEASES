package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ContentType(val label: String) {
    MOVIE("Movie"),
    SERIES("Series"),
    ANIME("Anime");

    companion object {
        fun fromName(name: String): ContentType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MOVIE
    }
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
}

@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val type: String, // MOVIE, SERIES, ANIME
    val year: Int,
    val rating: Float,
    val genre: String,
    val duration: String,
    val quality: String = "4K HDR",
    val description: String,
    val artPreset: String, // cyber, action, fantasy, anime
    val customImageUri: String? = null,
    val tintIndex: Int = 0, // atmospheric color grade variation
    val cropIndex: Int = 0, // focus/alignment variation
    val sizeMb: Float = 840f,
    val streamUrl: String = "",
    val isWatchlisted: Boolean = false,
    val isAdminAdded: Boolean = false,
    val remoteId: String? = null,
    val language: String = "",
    val country: String = "",
    val isFeatured: Boolean = false,
    val isTrending: Boolean = false,
    val isRecommended: Boolean = false,
    val adminStreamSources: String = "",
    val uploadedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "banners")
data class BannerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val subtitle: String,
    val badge: String, // NEW, HOT, SERIES, ANIME, ADMIN
    val mediaType: String, // MOVIE, SERIES, ANIME
    val linkedMediaId: Int? = null,
    val artPreset: String,
    val customImageUri: String? = null,
    val tintIndex: Int = 0,
    val cropIndex: Int = 0,
    val rating: Float = 8.9f,
    val isAdminAdded: Boolean = false,
    val remoteId: String? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val mediaId: Int,
    val title: String,
    val type: String,
    val quality: String,
    val artPreset: String,
    val customImageUri: String? = null,
    val tintIndex: Int = 0,
    val totalMb: Float,
    val downloadedMb: Float,
    val progressPercent: Int, // 0..100
    val speedMbps: Float = 0f,
    val status: String, // QUEUED, DOWNLOADING, PAUSED, COMPLETED
    @ColumnInfo(defaultValue = "''") val localPath: String = "",
    @ColumnInfo(defaultValue = "''") val sourceUrl: String = "",
    @ColumnInfo(defaultValue = "'{}'") val headersJson: String = "{}",
    val errorMessage: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
) {
    val statusEnum: DownloadStatus
        get() = DownloadStatus.entries.firstOrNull { it.name == status } ?: DownloadStatus.QUEUED
}
