package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Mirrors the published catalog maintained by MovieBox-Admin-Centralized.
 * API-backed catalog loading remains independent and untouched.
 */
class FirestoreCatalogSync(
    private val repository: CineBoxRepository,
    private val scope: CoroutineScope,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val listeners = mutableListOf<ListenerRegistration>()
    private var started = false

    fun start() {
        if (started) return
        started = true

        listeners += firestore.collection("movies")
            .whereEqualTo("published", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull { it.toMovieEntity() }
                scope.launch { repository.replaceRemoteMedia(items + currentRemoteSeries()) }
            }

        listeners += firestore.collection("series")
            .whereEqualTo("published", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val series = snapshot.documents.mapNotNull { it.toSeriesEntity() }
                scope.launch {
                    val movies = currentRemoteMovies()
                    repository.replaceRemoteMedia(movies + series)
                }
            }

        listeners += firestore.collection("banners")
            .whereEqualTo("enabled", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val banners = snapshot.documents.mapNotNull { it.toBannerEntity() }
                scope.launch { repository.replaceRemoteBanners(banners) }
            }
    }

    fun stop() {
        listeners.forEach { it.remove() }
        listeners.clear()
        started = false
    }

    // The catalog listeners are independent. Keep the other content type while one refreshes.
    private suspend fun currentRemoteMovies(): List<MediaEntity> =
        repositoryRemoteMedia().filter { it.type == ContentType.MOVIE.name }

    private suspend fun currentRemoteSeries(): List<MediaEntity> =
        repositoryRemoteMedia().filter { it.type == ContentType.SERIES.name }

    private suspend fun repositoryRemoteMedia(): List<MediaEntity> =
        repository.remoteMediaSnapshot()

    private fun DocumentSnapshot.toMovieEntity(): MediaEntity? {
        val title = getString("title").orEmpty().trim()
        if (title.isEmpty()) return null
        val sources = getStringList("streamSources")
        val runtime = getLong("runtimeMinutes")?.toInt() ?: 0
        val duration = if (runtime > 0) "${runtime / 60}h ${runtime % 60}m" else ""
        return MediaEntity(
            id = stableId(id),
            title = title,
            type = ContentType.MOVIE.name,
            year = (getLong("releaseYear") ?: 0L).toInt(),
            rating = (getDouble("rating") ?: 0.0).toFloat(),
            genre = getStringList("genres").joinToString(", ").ifBlank { "Movie" },
            duration = duration,
            quality = "HD",
            description = getString("description").orEmpty(),
            artPreset = "cyber",
            customImageUri = getString("posterUrl")?.takeIf { it.isNotBlank() },
            sizeMb = 840f,
            streamUrl = sources.firstOrNull().orEmpty(),
            isAdminAdded = true,
            remoteId = id,
            uploadedAt = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }

    private fun DocumentSnapshot.toSeriesEntity(): MediaEntity? {
        val title = getString("title").orEmpty().trim()
        if (title.isEmpty()) return null
        val seasons = (getLong("seasonCount") ?: 1L).coerceAtLeast(1L)
        val episodes = (getLong("episodeCount") ?: 0L).coerceAtLeast(0L)
        return MediaEntity(
            id = stableId(id),
            title = title,
            type = ContentType.SERIES.name,
            year = (getLong("releaseYear") ?: 0L).toInt(),
            rating = 0f,
            genre = getStringList("genres").joinToString(", ").ifBlank { "Series" },
            duration = "S$seasons • $episodes Eps",
            quality = "HD",
            description = getString("description").orEmpty(),
            artPreset = "fantasy",
            customImageUri = getString("posterUrl")?.takeIf { it.isNotBlank() },
            sizeMb = 620f,
            isAdminAdded = true,
            remoteId = id,
            uploadedAt = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }

    private fun DocumentSnapshot.toBannerEntity(): BannerEntity? {
        val title = getString("title").orEmpty().trim()
        if (title.isEmpty()) return null
        return BannerEntity(
            id = stableId(id),
            title = title,
            subtitle = getString("message").orEmpty(),
            badge = "FEATURED",
            mediaType = ContentType.MOVIE.name,
            artPreset = "cyber",
            customImageUri = getString("imageUrl")?.takeIf { it.isNotBlank() },
            rating = 8.9f,
            isAdminAdded = true,
            remoteId = id,
            sortOrder = (getLong("priority") ?: 1L).toInt(),
            createdAt = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }

    private fun DocumentSnapshot.getStringList(field: String): List<String> =
        get(field) as? List<*> ?: emptyList<String>()

    private fun stableId(documentId: String): Int =
        (documentId.hashCode() and 0x7fffffff).let { if (it == 0) 1 else it }
}
