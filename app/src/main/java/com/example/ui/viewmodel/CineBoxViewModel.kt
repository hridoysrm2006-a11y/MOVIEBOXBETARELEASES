package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BannerEntity
import com.example.data.CineBoxDatabase
import com.example.data.CineBoxRepository
import com.example.data.FirestoreCatalogSync
import com.example.data.FirestoreAdminDataSync
import com.example.data.RemoteAdminData
import com.example.data.ContentType
import com.example.data.DownloadEntity
import com.example.data.DownloadStatus
import com.example.data.MediaEntity
import com.example.data.ThemePreferences
import com.example.data.api.ApiResult
import com.example.data.api.StreamApiRepository
import com.example.data.api.StreamSourceOption
import com.example.player.StreamFormatHelper
import com.example.ui.theme.CineBoxThemeStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    HOME("Home"),
    MOVIES("Movies"),
    ANIME("Anime"),
    SPORTS("Sports"),
    CARTOONS("Cartoons"),
    PROFILE("Profile"),
}

sealed class OverlayState {
    data object None : OverlayState()
    data object Downloads : OverlayState()
    data object Saved : OverlayState()
    data class Admin(val initialTab: Int = 0) : OverlayState()
    data class SeeMore(val title: String, val filterType: ContentType?) : OverlayState()
    data class MediaDetail(val mediaId: Int) : OverlayState()
    data class VideoPlayer(
        val title: String,
        val streamUrl: String,
        val headers: Map<String, String> = emptyMap(),
        val isResolving: Boolean = false,
        val resolveError: String? = null,
        val mediaId: Int? = null,
        val sources: List<StreamSourceOption> = emptyList(),
        val activeSourceIndex: Int = 0,
        val descriptionOverride: String? = null,
        val totalSeasons: Int = 1,
        val selectedSeason: Int = 1,
        val selectedEpisode: Int = 1,
        val episodeCountBySeason: Map<Int, Int> = emptyMap(),
    ) : OverlayState()
}

data class PaginationState(
    val visibleHomeTrending: Int = 6,
    val visibleMovies: Int = 9,
    val visibleAnime: Int = 9,
    val visibleSeeMore: Int = 12,
    val isLoadingHome: Boolean = false,
    val isLoadingMovies: Boolean = false,
    val isLoadingAnime: Boolean = false,
    val isLoadingSeeMore: Boolean = false,
)

data class CineBoxUiState(
    val isInitializing: Boolean = true,
    val selectedTab: MainTab = MainTab.HOME,
    val searchQuery: String = "",
    val isSearchingLive: Boolean = false,
    val liveSearchResults: List<MediaEntity> = emptyList(),
    val liveSearchError: String? = null,
    val selectedMovieGenre: String = "All",
    val selectedAnimeGenre: String = "All",
    val themeStyle: CineBoxThemeStyle = CineBoxThemeStyle.GLASSY_CRIMSON,
    val adminModeEnabled: Boolean = false,
    val profileName: String = "MovieBox User",
    val profilePhotoUri: String? = null,
    val isCheckingUpdate: Boolean = false,
    val updateStatusMessage: String? = null,
    val isApiConfigured: Boolean = false,
    val liveApiError: String? = null,
    val hasLoadedLive: Boolean = false,
    val isResolvingStream: Boolean = false,
    val resolvedStreamUrl: String? = null,
    val resolvedStreamBadge: String? = null,
    val resolvedStreamHeaders: Map<String, String> = emptyMap(),
    val resolvedStreamError: String? = null,
    val liveLatest: List<MediaEntity> = emptyList(),
    val liveMovies: List<MediaEntity> = emptyList(),
    val liveSeries: List<MediaEntity> = emptyList(),
    val liveAnime: List<MediaEntity> = emptyList(),
    val banners: List<BannerEntity> = emptyList(),
    val allMedia: List<MediaEntity> = emptyList(),
    val watchlistedItems: List<MediaEntity> = emptyList(),
    val downloads: List<DownloadEntity> = emptyList(),
    val pagination: PaginationState = PaginationState(),
    val overlay: OverlayState = OverlayState.None,
    val toastMessage: String? = null,
    val remoteAdminData: RemoteAdminData = RemoteAdminData(),
) {
    val latestThree: List<MediaEntity>
        get() = (liveLatest.ifEmpty { allMedia }).take(3)

    val allMovies: List<MediaEntity>
        get() = liveMovies.ifEmpty { allMedia.filter { it.type == ContentType.MOVIE.name } }

    val homeMoviesSix: List<MediaEntity>
        get() = allMovies.take(6)

    val allSeries: List<MediaEntity>
        get() = liveSeries.ifEmpty { allMedia.filter { it.type == ContentType.SERIES.name } }

    val homeSeriesSix: List<MediaEntity>
        get() = allSeries.take(6)

    val allAnime: List<MediaEntity>
        get() = liveAnime.ifEmpty { allMedia.filter { it.type == ContentType.ANIME.name } }

    val homeAnimeSix: List<MediaEntity>
        get() = allAnime.take(6)

    val trendingPool: List<MediaEntity>
        get() = allMedia.sortedByDescending { it.rating }

    val searchResults: List<MediaEntity>
        get() = liveSearchResults

    val runningDownloads: List<DownloadEntity>
        get() = downloads.filter {
            it.statusEnum == DownloadStatus.DOWNLOADING || it.statusEnum == DownloadStatus.QUEUED
        }

    val activeDownloadCount: Int
        get() = runningDownloads.size

    val averageRunningProgress: Int
        get() {
            val active = runningDownloads
            if (active.isEmpty()) return 0
            return (active.sumOf { it.progressPercent } / active.size).coerceIn(0, 100)
        }

    val completedDownloadCount: Int
        get() = downloads.count { it.statusEnum == DownloadStatus.COMPLETED }

    val movieGenres: List<String>
        get() = listOf("All") + allMovies.map { it.genre }.filter { it.isNotBlank() }.distinct().sorted()

    val animeGenres: List<String>
        get() = listOf("All") + allAnime.map { it.genre }.filter { it.isNotBlank() }.distinct().sorted()

    val filteredMovies: List<MediaEntity>
        get() = if (selectedMovieGenre == "All") allMovies
        else allMovies.filter {
            it.genre.split(",").any { value -> value.trim().equals(selectedMovieGenre, ignoreCase = true) } ||
                it.language.equals(selectedMovieGenre, ignoreCase = true) ||
                it.country.equals(selectedMovieGenre, ignoreCase = true)
        }

    val filteredAnime: List<MediaEntity>
        get() = if (selectedAnimeGenre == "All") allAnime
        else allAnime.filter { it.genre.equals(selectedAnimeGenre, ignoreCase = true) }

    fun downloadFor(mediaId: Int): DownloadEntity? =
        downloads.firstOrNull { it.mediaId == mediaId }

    fun findMediaById(mediaId: Int): MediaEntity? =
        allMedia.firstOrNull { it.id == mediaId }
            ?: liveSearchResults.firstOrNull { it.id == mediaId }
            ?: watchlistedItems.firstOrNull { it.id == mediaId }
}

class CineBoxViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: CineBoxRepository
    private val streamApi: StreamApiRepository

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchingLive = MutableStateFlow(false)
    private val _liveSearchResults = MutableStateFlow<List<MediaEntity>>(emptyList())
    private val _liveSearchError = MutableStateFlow<String?>(null)
    private val _selectedMovieGenre = MutableStateFlow("All")
    private val _selectedAnimeGenre = MutableStateFlow("All")
    private val _overlay = MutableStateFlow<OverlayState>(OverlayState.None)
    private val _pagination = MutableStateFlow(PaginationState())
    private val _isInitializing = MutableStateFlow(true)
    private val _toastMessage = MutableStateFlow<String?>(null)
    private val _isCheckingUpdate = MutableStateFlow(false)
    private val _updateStatusMessage = MutableStateFlow<String?>(null)

    private val _liveApiError = MutableStateFlow<String?>(null)
    private val _hasLoadedLive = MutableStateFlow(false)
    private val _liveApiBanners = MutableStateFlow<List<BannerEntity>>(emptyList())
    private val _liveApiMedia = MutableStateFlow<List<MediaEntity>>(emptyList())
    private val _liveLatest = MutableStateFlow<List<MediaEntity>>(emptyList())
    private val _liveMovies = MutableStateFlow<List<MediaEntity>>(emptyList())
    private val _liveSeries = MutableStateFlow<List<MediaEntity>>(emptyList())
    private val _liveAnime = MutableStateFlow<List<MediaEntity>>(emptyList())

    private val _streamState = MutableStateFlow(StreamResolutionState())

    private var searchJob: Job? = null
    private var resolveJob: Job? = null
    private var firestoreCatalogSync: FirestoreCatalogSync? = null
    private var firestoreAdminDataSync: FirestoreAdminDataSync? = null

    init {
        val db = CineBoxDatabase.getInstance(application)
        val prefs = ThemePreferences(application)
        repository = CineBoxRepository(application, db.cineBoxDao(), prefs, viewModelScope)
        streamApi = StreamApiRepository(application)
        firestoreCatalogSync = FirestoreCatalogSync(repository, viewModelScope).also { it.start() }
        firestoreAdminDataSync = FirestoreAdminDataSync(viewModelScope).also { it.start() }
        viewModelScope.launch {
            // Wipe any previously seeded demo items from local Room storage
            repository.clearDemoSeededData()
            fetchLiveHome(forceRefresh = false)
        }
    }

    fun retryLiveFetch() {
        viewModelScope.launch {
            fetchLiveHome(forceRefresh = true)
        }
    }

    private suspend fun fetchLiveHome(forceRefresh: Boolean) {
        _isInitializing.value = true
        _liveApiError.value = null
        if (!streamApi.isConfigured) {
            _liveApiError.value = "Content is temporarily unavailable. Please try again shortly."
            _isInitializing.value = false
            return
        }
        when (val result = streamApi.fetchHome(source = "all", lang = "en", forceRefresh = forceRefresh)) {
            is ApiResult.Success -> {
                val home = result.data
                _liveApiBanners.value = home.banners
                _liveLatest.value = home.latest
                _liveMovies.value = home.movies
                _liveSeries.value = home.series
                _liveAnime.value = home.anime
                _liveApiMedia.value = home.media
                _hasLoadedLive.value = true
                _liveApiError.value = null
                // Lazily prefetch top hero + latest movies in background for instant playback start
                val prefetchTargets = buildList {
                    home.banners.firstOrNull()?.linkedMediaId?.let { id ->
                        home.media.firstOrNull { it.id == id }?.let(::add)
                    }
                    addAll(home.latest.take(2))
                    addAll(home.movies.take(1))
                }.distinctBy { it.id }.take(3)
                viewModelScope.launch {
                    prefetchTargets.forEach { target ->
                        delay(350L)
                        streamApi.prefetchStream(target)
                    }
                }
            }
            is ApiResult.Error -> {
                _liveApiError.value = result.message
                _hasLoadedLive.value = false
            }
        }
        _isInitializing.value = false
    }

    private val localControls = combine(
        _selectedTab,
        _searchQuery,
        _selectedMovieGenre,
        _selectedAnimeGenre,
        _overlay,
    ) { tab, query, mGenre, aGenre, overlay ->
        LocalControls(tab, query, mGenre, aGenre, overlay)
    }

    private val searchFlow = combine(
        _isSearchingLive,
        _liveSearchResults,
        _liveSearchError,
    ) { searching, results, error ->
        SearchSnapshot(searching, results, error)
    }

    private val repoFlow = combine(
        repository.allBanners,
        repository.allMedia,
        repository.watchlistedMedia,
        repository.allDownloads,
        repository.selectedTheme,
    ) { banners, media, watchlisted, downloads, theme ->
        RepoSnapshot(
            adminBanners = banners.filter { it.isAdminAdded },
            adminMedia = media.filter { it.isAdminAdded },
            watchlisted = watchlisted,
            downloads = downloads,
            theme = theme,
        )
    }

    private val profileFlow = combine(
        repository.profileName,
        repository.profilePhotoUri,
        repository.adminModeEnabled,
        _isCheckingUpdate,
        _updateStatusMessage,
    ) { name, photoUri, admin, checking, updateMsg ->
        ProfileSnapshot(name, photoUri, admin, checking, updateMsg)
    }

    private val liveCatalogFlow = combine(
        _liveApiBanners,
        _liveApiMedia,
        _liveLatest,
        _liveMovies,
        _liveSeries,
    ) { banners, media, latest, movies, series ->
        LiveCatalogSnapshot(banners, media, latest, movies, series)
    }

    private val liveMetaFlow = combine(
        _liveAnime,
        _liveApiError,
        _hasLoadedLive,
        _streamState,
        _isInitializing,
    ) { anime, apiError, loaded, stream, initLoading ->
        LiveMetaSnapshot(anime, apiError, loaded, stream, initLoading)
    }

    val uiState: StateFlow<CineBoxUiState> = combine(
        combine(localControls, searchFlow, _pagination) { c, s, p -> Triple(c, s, p) },
        combine(repoFlow, profileFlow) { r, pr -> r to pr },
        combine(liveCatalogFlow, liveMetaFlow, _toastMessage, firestoreAdminDataSync!!.state) { lc, lm, toast, remote -> LiveUiSnapshot(lc, lm, toast, remote) },
    ) { (controls, search, pagination), (repo, profile), liveSnapshot ->
        val live = liveSnapshot.catalog
        val meta = liveSnapshot.meta
        val toast = liveSnapshot.toast
        val savedIds = repo.watchlisted.map { it.id }.toSet()
        fun markSaved(list: List<MediaEntity>) = list.map {
            if (it.id in savedIds) it.copy(isWatchlisted = true) else it.copy(isWatchlisted = false)
        }

        // Strict live-only catalog (+ optional user-created admin entries)
        val mergedMedia = markSaved(
            (repo.adminMedia + live.media).distinctBy { "${it.title.lowercase()}_${it.type}" },
        )
        val mergedBanners = (repo.adminBanners + live.banners).distinctBy { it.title.lowercase() }

        CineBoxUiState(
            isInitializing = meta.isInitializing,
            selectedTab = controls.tab,
            searchQuery = controls.query,
            isSearchingLive = search.isSearching,
            liveSearchResults = markSaved(search.results),
            liveSearchError = search.error,
            selectedMovieGenre = controls.movieGenre,
            selectedAnimeGenre = controls.animeGenre,
            themeStyle = repo.theme,
            adminModeEnabled = profile.adminModeEnabled,
            profileName = profile.name,
            profilePhotoUri = profile.photoUri,
            isCheckingUpdate = profile.isCheckingUpdate,
            updateStatusMessage = profile.updateStatusMessage,
            isApiConfigured = streamApi.isConfigured,
            liveApiError = meta.apiError,
            hasLoadedLive = meta.hasLoadedLive,
            isResolvingStream = meta.stream.isResolving,
            resolvedStreamUrl = meta.stream.url,
            resolvedStreamBadge = meta.stream.badge,
            resolvedStreamHeaders = meta.stream.headers,
            resolvedStreamError = meta.stream.error,
            liveLatest = markSaved(repo.adminMedia + live.latest),
            liveMovies = markSaved(repo.adminMedia.filter { it.type == ContentType.MOVIE.name } + live.movies),
            liveSeries = markSaved(repo.adminMedia.filter { it.type == ContentType.SERIES.name } + live.series),
            liveAnime = markSaved(repo.adminMedia.filter { it.type == ContentType.ANIME.name } + meta.anime),
            banners = mergedBanners,
            allMedia = mergedMedia,
            watchlistedItems = repo.watchlisted,
            downloads = repo.downloads,
            pagination = pagination,
            overlay = controls.overlay,
            toastMessage = toast,
            remoteAdminData = liveSnapshot.remote,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CineBoxUiState(),
    )

    override fun onCleared() {
        firestoreCatalogSync?.stop()
        firestoreAdminDataSync?.stop()
        super.onCleared()
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (_overlay.value is OverlayState.SeeMore || _overlay.value is OverlayState.MediaDetail) {
            _overlay.value = OverlayState.None
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _isSearchingLive.value = false
            _liveSearchResults.value = emptyList()
            _liveSearchError.value = null
            return
        }
        _isSearchingLive.value = true
        _liveSearchError.value = null
        searchJob = viewModelScope.launch {
            delay(320L)
            when (val res = streamApi.search(trimmed, page = 1, source = "all")) {
                is ApiResult.Success -> {
                    _liveSearchResults.value = res.data
                    _liveSearchError.value = null
                }
                is ApiResult.Error -> {
                    _liveSearchResults.value = emptyList()
                    _liveSearchError.value = res.message
                }
            }
            _isSearchingLive.value = false
        }
    }

    fun selectMovieGenre(genre: String) {
        _selectedMovieGenre.value = genre
        _pagination.update { it.copy(visibleMovies = 9) }
    }

    fun selectAnimeGenre(genre: String) {
        _selectedAnimeGenre.value = genre
        _pagination.update { it.copy(visibleAnime = 9) }
    }

    fun openOverlay(overlay: OverlayState) {
        if (overlay is OverlayState.SeeMore) {
            _pagination.update { it.copy(visibleSeeMore = 12, isLoadingSeeMore = false) }
        }
        if (overlay is OverlayState.MediaDetail) {
            val item = uiState.value.findMediaById(overlay.mediaId)
            if (item != null) {
                prefetchStreamForItem(item)
            }
        }
        _overlay.value = overlay
    }

    /**
     * Lazy stream resolver: starts resolving /api/v1/stream the instant a detail sheet opens
     * with playbackHeaders & 45s in-memory cache for snappy playback.
     */
    private fun prefetchStreamForItem(item: MediaEntity) {
        resolveJob?.cancel()
        if (item.streamUrl.isNotBlank()) {
            _streamState.value = StreamResolutionState(
                isResolving = false,
                url = item.streamUrl,
                badge = StreamFormatHelper.detectFormatBadge(item.streamUrl),
            )
            return
        }
        _streamState.value = StreamResolutionState(isResolving = true)
        resolveJob = viewModelScope.launch {
            when (val res = streamApi.resolveStream(item = item, season = 1, episode = 1)) {
                is ApiResult.Success -> {
                    val s = res.data
                    val badge = listOfNotNull(s.format, s.quality)
                        .joinToString(" • ")
                        .ifBlank { StreamFormatHelper.detectFormatBadge(s.url) }
                    _streamState.value = StreamResolutionState(
                        isResolving = false,
                        url = s.url,
                        badge = badge,
                        headers = s.headers,
                        error = null,
                    )
                }
                is ApiResult.Error -> {
                    _streamState.value = StreamResolutionState(
                        isResolving = false,
                        url = null,
                        badge = null,
                        headers = emptyMap(),
                        error = res.message,
                    )
                }
            }
        }
    }

    /**
     * Direct-play entry point: opens PlayerPageScreen immediately, resolves /api/v1/stream
     * and /api/v1/details in parallel, and auto-plays as soon as the stream URL arrives.
     */
    fun playMediaDirectly(item: MediaEntity, season: Int = 1, episode: Int = 1) {
        val maintenance = uiState.value.remoteAdminData.configs.firstOrNull { it.id == "maintenance_config" }?.payload.orEmpty()
        val maintenanceMode = maintenance["maintenanceMode"] as? Boolean ?: false
        val emergencyLock = maintenance["emergencyLock"] as? Boolean ?: false
        val playbackDisabled = maintenance["playbackDisabled"] as? Boolean ?: false
        if (playbackDisabled || (maintenanceMode && emergencyLock)) {
            val notice = (maintenance["emergencyNotice"] as? String)
                ?.takeIf { it.isNotBlank() }
                ?: (maintenance["message"] as? String)?.takeIf { it.isNotBlank() }
                ?: "Playback is temporarily unavailable."
            showToast(notice)
            return
        }
        resolveJob?.cancel()
        val remoteEpisodes = item.remoteId?.let { uiState.value.remoteAdminData.episodesBySeries[it] }.orEmpty()
        val selectedRemoteEpisode = remoteEpisodes.firstOrNull {
            it.seasonNumber == season && it.episodeNumber == episode
        }
        val adminMovieSources = item.adminStreamSources.lines().map { it.trim() }
            .filter { it.startsWith("http", true) }
        val directUrls = selectedRemoteEpisode?.streamSources
            ?: adminMovieSources.ifEmpty { listOfNotNull(item.streamUrl.takeIf { it.isNotBlank() }) }
        val initialDirect = if (directUrls.isNotEmpty()) directUrls.first() else ""
        val initialSources = directUrls.mapIndexed { index, url ->
            StreamSourceOption(
                label = if (selectedRemoteEpisode != null) "Episode Source ${index + 1}" else "Admin Source ${index + 1}",
                url = url,
            )
        }
        val remoteEpisodeCounts = remoteEpisodes.groupBy { it.seasonNumber }.mapValues { it.value.size }
        val remoteSeasonCount = remoteEpisodeCounts.keys.maxOrNull() ?: 1
        val prev = (_overlay.value as? OverlayState.VideoPlayer)?.takeIf { it.mediaId == item.id }
        _overlay.value = OverlayState.VideoPlayer(
            title = item.title,
            streamUrl = initialDirect,
            headers = emptyMap(),
            isResolving = initialDirect.isBlank(),
            resolveError = null,
            mediaId = item.id,
            sources = initialSources,
            activeSourceIndex = 0,
            descriptionOverride = prev?.descriptionOverride,
            totalSeasons = if (remoteEpisodes.isNotEmpty()) remoteSeasonCount else (prev?.totalSeasons ?: 1),
            selectedSeason = season,
            selectedEpisode = episode,
            episodeCountBySeason = if (remoteEpisodeCounts.isNotEmpty()) remoteEpisodeCounts else (prev?.episodeCountBySeason ?: emptyMap()),
        )

        if (initialDirect.isNotBlank()) return

        resolveJob = viewModelScope.launch {
            when (val res = streamApi.resolveStream(item = item, season = season, episode = episode)) {
                is ApiResult.Success -> {
                    val s = res.data
                    val allSources = s.sources.ifEmpty {
                        listOf(StreamSourceOption(label = s.quality ?: "HD Stream", url = s.url, headers = s.headers))
                    }
                    val activeIdx = allSources.indexOfFirst { it.url == s.url }.coerceAtLeast(0)
                    val current = _overlay.value as? OverlayState.VideoPlayer
                    if (current != null && current.mediaId == item.id &&
                        current.selectedSeason == season && current.selectedEpisode == episode
                    ) {
                        val det = s.details
                        _overlay.value = current.copy(
                            streamUrl = s.url,
                            headers = s.headers,
                            isResolving = false,
                            resolveError = null,
                            sources = allSources,
                            activeSourceIndex = activeIdx,
                            descriptionOverride = det?.description ?: current.descriptionOverride,
                            totalSeasons = det?.totalSeasons?.coerceAtLeast(1) ?: current.totalSeasons,
                            episodeCountBySeason = det?.episodeCountBySeason?.takeIf { it.isNotEmpty() }
                                ?: current.episodeCountBySeason,
                        )
                    }
                    // Only call fetchDetails if resolveStream didn't already include metadata
                    if (s.details == null && prev?.descriptionOverride == null) {
                        val det = streamApi.fetchDetails(item)
                        val updated = _overlay.value as? OverlayState.VideoPlayer
                        if (det != null && updated != null && updated.mediaId == item.id) {
                            _overlay.value = updated.copy(
                                descriptionOverride = det.description ?: updated.descriptionOverride,
                                totalSeasons = det.totalSeasons.coerceAtLeast(1),
                                episodeCountBySeason = det.episodeCountBySeason,
                            )
                        }
                    }
                }
                is ApiResult.Error -> {
                    val current = _overlay.value as? OverlayState.VideoPlayer
                    if (current != null && current.mediaId == item.id &&
                        current.selectedSeason == season && current.selectedEpisode == episode
                    ) {
                        _overlay.value = current.copy(
                            streamUrl = "",
                            isResolving = false,
                            resolveError = res.message,
                        )
                    }
                }
            }
        }
    }

    fun selectPlayerSource(index: Int) {
        val current = _overlay.value as? OverlayState.VideoPlayer ?: return
        val src = current.sources.getOrNull(index) ?: return
        _overlay.value = current.copy(
            streamUrl = src.url,
            headers = src.headers,
            activeSourceIndex = index,
            isResolving = false,
            resolveError = null,
        )
    }

    fun selectPlayerEpisode(season: Int, episode: Int) {
        val current = _overlay.value as? OverlayState.VideoPlayer ?: return
        val id = current.mediaId ?: return
        val item = uiState.value.findMediaById(id) ?: return
        playMediaDirectly(item, season = season, episode = episode)
    }

    fun retryResolveStream(item: MediaEntity) {
        val current = _overlay.value as? OverlayState.VideoPlayer
        val se = if (current?.mediaId == item.id) current.selectedSeason else 1
        val ep = if (current?.mediaId == item.id) current.selectedEpisode else 1
        playMediaDirectly(item, season = se, episode = ep)
    }

    fun closeOverlay() {
        resolveJob?.cancel()
        _overlay.value = OverlayState.None
    }

    fun setTheme(style: CineBoxThemeStyle) {
        viewModelScope.launch {
            repository.setTheme(style)
            showToast("Theme changed to ${style.displayName}")
        }
    }

    fun setAdminMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAdminMode(false)
        }
    }

    fun setProfileName(name: String) {
        viewModelScope.launch {
            repository.setProfileName(name)
            showToast("Profile name updated")
        }
    }

    fun setProfilePhotoUri(uri: String?) {
        viewModelScope.launch {
            repository.setProfilePhotoUri(uri)
            showToast(if (uri.isNullOrBlank()) "Profile photo removed" else "Profile photo updated")
        }
    }

    fun checkForUpdate(currentVersion: String) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            _updateStatusMessage.value = "Checking for updates…"
            delay(250L)
            val info = getApplication<Application>().packageManager
                .getPackageInfo(getApplication<Application>().packageName, 0)
            @Suppress("DEPRECATION")
            val legacyVersionCode = info.versionCode.toLong()
            val installedCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else legacyVersionCode
            val release = uiState.value.remoteAdminData.activeRelease
            val msg = when {
                release == null -> "No active update published yet"
                release.versionCode > installedCode -> "Update available: v${release.versionName}"
                else -> "You're up to date (v$currentVersion)"
            }
            _isCheckingUpdate.value = false
            _updateStatusMessage.value = msg
            showToast(msg)
        }
    }

    fun toggleWatchlist(item: MediaEntity) {
        viewModelScope.launch {
            repository.toggleWatchlist(item)
            showToast(if (!item.isWatchlisted) "Saved to Watchlist" else "Removed from Watchlist")
        }
    }

    fun startDownload(item: MediaEntity) {
        val current = uiState.value.downloadFor(item.id)
        if (current?.statusEnum == DownloadStatus.COMPLETED &&
            current.localPath.isNotBlank() && File(current.localPath).isFile
        ) {
            showToast("Already downloaded. Open Downloads to play offline.")
            return
        }
        val adminEpisodeSources = item.remoteId?.let { seriesId ->
            uiState.value.remoteAdminData.episodesBySeries[seriesId]
                ?.firstOrNull { it.seasonNumber == 1 && it.episodeNumber == 1 }
                ?.streamSources.orEmpty()
        }.orEmpty()
        val adminMovieSources = item.adminStreamSources.lines().map { it.trim() }
            .filter { it.startsWith("http", true) }
        val directDownloadSources = when {
            adminMovieSources.isNotEmpty() -> adminMovieSources
            adminEpisodeSources.isNotEmpty() -> adminEpisodeSources
            item.streamUrl.startsWith("http", true) -> listOf(item.streamUrl)
            else -> emptyList()
        }
        if (directDownloadSources.isNotEmpty()) {
            repository.startDownload(
                item,
                directDownloadSources.mapIndexed { index, url ->
                    StreamSourceOption(label = "Admin Source ${index + 1}", url = url)
                },
            )
            showToast("Direct download started: ${item.title}")
            return
        }
        showToast("Finding full download source for ${item.title}…")
        viewModelScope.launch {
            when (val result = streamApi.resolveStream(item, season = 1, episode = 1)) {
                is ApiResult.Success -> {
                    val resolved = result.data
                    val options = resolved.sources.ifEmpty {
                        listOf(
                            StreamSourceOption(
                                label = resolved.quality ?: "Direct",
                                url = resolved.url,
                                quality = resolved.quality,
                                format = resolved.format,
                                headers = resolved.headers,
                            ),
                        )
                    }
                    if (options.isEmpty()) {
                        showToast("No downloadable source found for ${item.title}.")
                    } else {
                        repository.startDownload(item, options)
                        showToast("Real download started: ${item.title}")
                    }
                }
                is ApiResult.Error -> {
                    val fallback = item.streamUrl.takeIf { it.startsWith("http", true) }
                    if (fallback != null) {
                        repository.startDownload(
                            item,
                            listOf(StreamSourceOption(label = "Direct", url = fallback)),
                        )
                        showToast("Trying the direct video URL for ${item.title}.")
                    } else {
                        showToast("Could not get a download link: ${result.message}")
                    }
                }
            }
        }
    }

    fun playOfflineDownload(download: DownloadEntity) {
        val path = download.localPath
        if (path.isBlank() || !File(path).isFile) {
            showToast("Offline video file is missing. Download it again.")
            return
        }
        openOverlay(
            OverlayState.VideoPlayer(
                title = download.title,
                streamUrl = Uri.fromFile(File(path)).toString(),
                headers = emptyMap(),
                mediaId = null,
            ),
        )
    }

    fun pauseDownload(mediaId: Int) = repository.pauseDownload(mediaId)

    fun resumeDownload(mediaId: Int) = repository.resumeDownload(mediaId)

    fun cancelDownload(mediaId: Int) = repository.cancelDownload(mediaId)

    fun clearCompletedDownloads() {
        repository.clearCompletedDownloads()
        showToast("Cleared completed downloads")
    }

    fun addBanner(
        title: String,
        subtitle: String,
        badge: String,
        mediaType: ContentType,
        artPreset: String,
        customImageUri: String?,
        rating: Float,
    ) {
        if (title.isBlank()) {
            showToast("Please enter a banner title")
            return
        }
        viewModelScope.launch {
            repository.addBanner(title, subtitle, badge, mediaType, artPreset, customImageUri, rating)
            showToast("Banner added to Home carousel")
        }
    }

    fun deleteBanner(id: Int) {
        viewModelScope.launch {
            repository.deleteBanner(id)
            showToast("Banner removed")
        }
    }

    fun addMediaContent(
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
        if (title.isBlank()) {
            showToast("Please enter a title")
            return
        }
        viewModelScope.launch {
            repository.addMediaItem(
                title = title,
                type = type,
                year = year,
                rating = rating,
                genre = genre,
                duration = duration,
                quality = quality,
                description = description,
                artPreset = artPreset,
                customImageUri = customImageUri,
                alsoAddToBanner = alsoAddToBanner,
            )
            showToast("${type.label} published to Home")
        }
    }

    fun loadMoreHomeTrending() {
        val current = _pagination.value
        val max = uiState.value.trendingPool.size
        if (current.isLoadingHome || current.visibleHomeTrending >= max) return
        _pagination.update { it.copy(isLoadingHome = true) }
        viewModelScope.launch {
            delay(450L)
            _pagination.update {
                it.copy(
                    visibleHomeTrending = (it.visibleHomeTrending + 6).coerceAtMost(max),
                    isLoadingHome = false,
                )
            }
        }
    }

    fun loadMoreMovies() {
        val current = _pagination.value
        val max = uiState.value.filteredMovies.size
        if (current.isLoadingMovies || current.visibleMovies >= max) return
        _pagination.update { it.copy(isLoadingMovies = true) }
        viewModelScope.launch {
            delay(400L)
            _pagination.update {
                it.copy(
                    visibleMovies = (it.visibleMovies + 6).coerceAtMost(max),
                    isLoadingMovies = false,
                )
            }
        }
    }

    fun loadMoreAnime() {
        val current = _pagination.value
        val max = uiState.value.filteredAnime.size
        if (current.isLoadingAnime || current.visibleAnime >= max) return
        _pagination.update { it.copy(isLoadingAnime = true) }
        viewModelScope.launch {
            delay(400L)
            _pagination.update {
                it.copy(
                    visibleAnime = (it.visibleAnime + 6).coerceAtMost(max),
                    isLoadingAnime = false,
                )
            }
        }
    }

    fun loadMoreSeeMore(filterType: ContentType?) {
        val current = _pagination.value
        val max = when (filterType) {
            null -> uiState.value.allMedia.size
            ContentType.MOVIE -> uiState.value.allMovies.size
            ContentType.SERIES -> uiState.value.allSeries.size
            ContentType.ANIME -> uiState.value.allAnime.size
        }
        if (current.isLoadingSeeMore || current.visibleSeeMore >= max) return
        _pagination.update { it.copy(isLoadingSeeMore = true) }
        viewModelScope.launch {
            delay(400L)
            _pagination.update {
                it.copy(
                    visibleSeeMore = (it.visibleSeeMore + 6).coerceAtMost(max),
                    isLoadingSeeMore = false,
                )
            }
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    private fun showToast(message: String) {
        _toastMessage.value = message
    }

    private data class LocalControls(
        val tab: MainTab,
        val query: String,
        val movieGenre: String,
        val animeGenre: String,
        val overlay: OverlayState,
    )

    private data class SearchSnapshot(
        val isSearching: Boolean,
        val results: List<MediaEntity>,
        val error: String?,
    )

    private data class RepoSnapshot(
        val adminBanners: List<BannerEntity>,
        val adminMedia: List<MediaEntity>,
        val watchlisted: List<MediaEntity>,
        val downloads: List<DownloadEntity>,
        val theme: CineBoxThemeStyle,
    )

    private data class ProfileSnapshot(
        val name: String,
        val photoUri: String?,
        val adminModeEnabled: Boolean,
        val isCheckingUpdate: Boolean,
        val updateStatusMessage: String?,
    )

    private data class LiveCatalogSnapshot(
        val banners: List<BannerEntity>,
        val media: List<MediaEntity>,
        val latest: List<MediaEntity>,
        val movies: List<MediaEntity>,
        val series: List<MediaEntity>,
    )

    private data class LiveMetaSnapshot(
        val anime: List<MediaEntity>,
        val apiError: String?,
        val hasLoadedLive: Boolean,
        val stream: StreamResolutionState,
        val isInitializing: Boolean,
    )

    private data class LiveUiSnapshot(
        val catalog: LiveCatalogSnapshot,
        val meta: LiveMetaSnapshot,
        val toast: String?,
        val remote: RemoteAdminData,
    )

    private data class StreamResolutionState(
        val isResolving: Boolean = false,
        val url: String? = null,
        val badge: String? = null,
        val headers: Map<String, String> = emptyMap(),
        val error: String? = null,
    )
}
