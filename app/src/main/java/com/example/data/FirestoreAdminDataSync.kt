package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RemoteEpisode(
    val id: String,
    val seriesId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val thumbnailUrl: String,
    val streamSources: List<String>,
    val subtitles: List<String>,
    val durationMinutes: Int,
)

data class RemoteCategory(
    val id: String,
    val name: String,
    val slug: String,
    val categoryType: String,
    val iconName: String,
    val bannerUrl: String,
    val displayOrder: Int,
    val featured: Boolean,
)

data class RemoteHomeSection(
    val id: String,
    val title: String,
    val sectionType: String,
    val displayOrder: Int,
    val layoutStyle: String,
    val targetFilter: String,
)

data class RemoteAppRelease(
    val id: String,
    val versionName: String,
    val versionCode: Long,
    val minSupportedCode: Long,
    val downloadUrl: String,
    val sha256Checksum: String,
    val sizeBytes: Long,
    val changelog: String,
    val updateType: String,
)

data class RemoteAppConfig(
    val id: String,
    val configType: String,
    val version: Long,
    val summary: String,
    val payload: Map<String, Any>,
)

data class RemoteStartupBanner(
    val id: String,
    val title: String,
    val message: String,
    val imageUrl: String,
    val linkUrl: String,
    val linkType: String,
    val frequency: String,
    val targetVersions: String,
    val priority: Int,
)

data class RemoteBannerAction(
    val bannerId: String,
    val linkUrl: String,
    val linkType: String,
    val placement: String,
    val frequency: String,
    val targetVersions: String,
    val targetGroups: String,
)

data class RemoteAdminData(
    val episodesBySeries: Map<String, List<RemoteEpisode>> = emptyMap(),
    val categories: List<RemoteCategory> = emptyList(),
    val homeSections: List<RemoteHomeSection> = emptyList(),
    val activeRelease: RemoteAppRelease? = null,
    val configs: List<RemoteAppConfig> = emptyList(),
    val bannerActions: Map<String, RemoteBannerAction> = emptyMap(),
    val startupBanners: List<RemoteStartupBanner> = emptyList(),
    val inlineBanners: List<RemoteStartupBanner> = emptyList(),
    val syncError: String? = null,
)

/**
 * Live, read-only mirror of the collections maintained by MovieBox-Admin-Centralized.
 * API-backed catalog requests and the existing player resolver remain independent.
 */
class FirestoreAdminDataSync(
    private val scope: CoroutineScope,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val registrations = mutableListOf<ListenerRegistration>()
    private val episodeRegistrations = mutableMapOf<String, ListenerRegistration>()
    private val _state = MutableStateFlow(RemoteAdminData())
    val state: StateFlow<RemoteAdminData> = _state.asStateFlow()
    private var started = false

    fun start() {
        if (started) return
        started = true

        registrations += firestore.collection("series")
            .whereEqualTo("published", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { updateError(error.message); return@addSnapshotListener }
                if (snapshot == null) return@addSnapshotListener
                val publishedIds = snapshot.documents.map { it.id }.toSet()
                syncEpisodeListeners(publishedIds)
            }

        registrations += firestore.collection("categories")
            .whereEqualTo("visible", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { updateError(error.message); return@addSnapshotListener }
                val categories = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val name = doc.getString("name")?.trim().orEmpty()
                    if (name.isBlank()) null else RemoteCategory(
                        id = doc.id, name = name,
                        slug = doc.getString("slug").orEmpty(),
                        categoryType = doc.getString("categoryType").orEmpty(),
                        iconName = doc.getString("iconName").orEmpty(),
                        bannerUrl = doc.getString("bannerUrl").orEmpty(),
                        displayOrder = (doc.getLong("displayOrder") ?: 0L).toInt(),
                        featured = doc.getBoolean("featured") ?: false,
                    )
                }.sortedBy { it.displayOrder }
                update { it.copy(categories = categories, syncError = null) }
            }

        registrations += firestore.collection("home_sections")
            .whereEqualTo("enabled", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { updateError(error.message); return@addSnapshotListener }
                val sections = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val title = doc.getString("title")?.trim().orEmpty()
                    if (title.isBlank()) null else RemoteHomeSection(
                        id = doc.id, title = title,
                        sectionType = doc.getString("sectionType").orEmpty(),
                        displayOrder = (doc.getLong("displayOrder") ?: 0L).toInt(),
                        layoutStyle = doc.getString("layoutStyle").orEmpty(),
                        targetFilter = doc.getString("targetFilter").orEmpty(),
                    )
                }.sortedBy { it.displayOrder }
                update { it.copy(homeSections = sections, syncError = null) }
            }

        registrations += firestore.collection("app_releases")
            .whereEqualTo("active", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { updateError(error.message); return@addSnapshotListener }
                val release = snapshot?.documents.orEmpty()
                    .mapNotNull { doc ->
                        val version = doc.getLong("versionCode") ?: return@mapNotNull null
                        RemoteAppRelease(
                            id = doc.id,
                            versionName = doc.getString("versionName").orEmpty(),
                            versionCode = version,
                            minSupportedCode = doc.getLong("minSupportedCode") ?: 1L,
                            downloadUrl = doc.getString("downloadUrl").orEmpty(),
                            sha256Checksum = doc.getString("sha256Checksum").orEmpty(),
                            sizeBytes = doc.getLong("sizeBytes") ?: 0L,
                            changelog = doc.getString("changelog").orEmpty(),
                            updateType = doc.getString("updateType") ?: "OPTIONAL",
                        )
                    }.maxByOrNull { it.versionCode }
                update { it.copy(activeRelease = release, syncError = null) }
            }

        registrations += firestore.collection("config_docs")
            .whereIn("configType", listOf("PLAYER", "APP_SETTINGS", "MAINTENANCE", "REMOTE_ACTIVE"))
            .addSnapshotListener { snapshot, error ->
                if (error != null) { updateError(error.message); return@addSnapshotListener }
                val configs = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val type = doc.getString("configType") ?: return@mapNotNull null
                    RemoteAppConfig(
                        id = doc.id,
                        configType = type,
                        version = doc.getLong("version") ?: 1L,
                        summary = doc.getString("summary").orEmpty(),
                        payload = doc.get("payload") as? Map<String, Any> ?: emptyMap(),
                    )
                }
                update { it.copy(configs = configs, syncError = null) }
            }

        registrations += firestore.collection("banners")
            .whereEqualTo("enabled", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { updateError(error.message); return@addSnapshotListener }
                val docs = snapshot?.documents.orEmpty()
                val actions = docs.associate { doc ->
                    doc.id to RemoteBannerAction(
                        bannerId = doc.id,
                        linkUrl = doc.getString("linkUrl").orEmpty(),
                        linkType = doc.getString("linkType") ?: "NONE",
                        placement = doc.getString("placement") ?: "HOME_HERO",
                        frequency = doc.getString("frequency") ?: "ONCE_PER_DAY",
                        targetVersions = doc.getString("targetVersions") ?: "all",
                        targetGroups = doc.getString("targetGroups") ?: "all",
                    )
                }
                fun mapPlacement(placement: String) = docs.filter {
                    (it.getString("placement") ?: "HOME_HERO") == placement
                }.mapNotNull { doc ->
                    val title = doc.getString("title")?.trim().orEmpty()
                    if (title.isBlank()) null else RemoteStartupBanner(
                        id = doc.id,
                        title = title,
                        message = doc.getString("message").orEmpty(),
                        imageUrl = doc.getString("imageUrl").orEmpty(),
                        linkUrl = doc.getString("linkUrl").orEmpty(),
                        linkType = doc.getString("linkType") ?: "NONE",
                        frequency = doc.getString("frequency") ?: "ONCE_PER_DAY",
                        targetVersions = doc.getString("targetVersions") ?: "all",
                        priority = (doc.getLong("priority") ?: 0L).toInt(),
                    )
                }.sortedByDescending { it.priority }
                val startup = mapPlacement("STARTUP_POPUP")
                val inline = mapPlacement("INLINE")
                update { it.copy(bannerActions = actions, startupBanners = startup, inlineBanners = inline, syncError = null) }
            }
    }

    private fun syncEpisodeListeners(seriesIds: Set<String>) {
        (episodeRegistrations.keys - seriesIds).forEach { id ->
            episodeRegistrations.remove(id)?.remove()
            update { it.copy(episodesBySeries = it.episodesBySeries - id) }
        }
        (seriesIds - episodeRegistrations.keys).forEach { seriesId ->
            episodeRegistrations[seriesId] = firestore.collection("series").document(seriesId)
                .collection("episodes")
                .whereEqualTo("published", true)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) { updateError(error.message); return@addSnapshotListener }
                    val episodes = snapshot?.documents.orEmpty().mapNotNull { doc ->
                        val sources = doc.get("streamSources") as? List<*> ?: emptyList<Any>()
                        val urls = sources.filterIsInstance<String>().filter { it.startsWith("http", true) }
                        val season = (doc.getLong("seasonNumber") ?: 1L).toInt()
                        val number = (doc.getLong("episodeNumber") ?: 1L).toInt()
                        if (urls.isEmpty()) null else RemoteEpisode(
                            id = doc.id,
                            seriesId = seriesId,
                            seasonNumber = season,
                            episodeNumber = number,
                            title = doc.getString("title").orEmpty(),
                            thumbnailUrl = doc.getString("thumbnailUrl").orEmpty(),
                            streamSources = urls,
                            subtitles = (doc.get("subtitles") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                            durationMinutes = (doc.getLong("durationMinutes") ?: 0L).toInt(),
                        )
                    }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                    update { it.copy(episodesBySeries = it.episodesBySeries + (seriesId to episodes), syncError = null) }
                }
        }
    }

    private fun updateError(message: String?) {
        update { it.copy(syncError = message ?: "Firestore sync failed") }
    }

    private fun update(transform: (RemoteAdminData) -> RemoteAdminData) {
        scope.launch { _state.value = transform(_state.value) }
    }

    fun stop() {
        registrations.forEach { it.remove() }
        registrations.clear()
        episodeRegistrations.values.forEach { it.remove() }
        episodeRegistrations.clear()
        started = false
    }
}
