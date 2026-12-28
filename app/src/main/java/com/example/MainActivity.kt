package com.example

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.data.ContentType
import com.example.ui.components.BottomNavFooter
import com.example.ui.components.CineBoxNavigationRail
import com.example.ui.components.StickyCineBoxHeader
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CartoonsScreen
import com.example.ui.screens.DownloadsSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MediaDetailSheet
import com.example.ui.screens.PlayerPageScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SportsScreen
import com.example.ui.screens.SavedSheet
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.CineBoxTheme
import com.example.ui.theme.LocalCineBoxTokens
import com.example.ui.viewmodel.CineBoxViewModel
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.OverlayState

class MainActivity : ComponentActivity() {
    private var pendingNotificationContentId by mutableStateOf<String?>(null)
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingNotificationContentId = intent.getStringExtra("contentId")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        enableEdgeToEdge()
        setContent {
            val viewModel: CineBoxViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            CineBoxTheme(style = uiState.themeStyle) {
                CineBoxApp(
                    viewModel = viewModel,
                    uiState = uiState,
                    notificationContentId = pendingNotificationContentId,
                    onNotificationHandled = { pendingNotificationContentId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotificationContentId = intent.getStringExtra("contentId")
    }
}

@Composable
private fun CineBoxApp(
    viewModel: CineBoxViewModel,
    uiState: com.example.ui.viewmodel.CineBoxUiState,
    notificationContentId: String?,
    onNotificationHandled: () -> Unit,
) {
    val tokens = LocalCineBoxTokens.current
    val context = LocalContext.current
    LaunchedEffect(notificationContentId, uiState.allMedia.size) {
        if (!notificationContentId.isNullOrBlank()) {
            val target = uiState.allMedia.firstOrNull { it.remoteId == notificationContentId }
            if (target != null) {
                viewModel.openOverlay(OverlayState.MediaDetail(target.id))
                onNotificationHandled()
            }
        }
    }
    val appSettingsDoc = uiState.remoteAdminData.configs.firstOrNull { it.configType == "APP_SETTINGS" }
    val appSettings = appSettingsDoc?.payload.orEmpty()
    var appliedDefaultTab by remember { mutableStateOf(false) }
    LaunchedEffect(appSettingsDoc?.version) {
        if (appSettingsDoc != null && !appliedDefaultTab) {
            when ((appSettings["defaultHomeTab"] as? String).orEmpty().lowercase()) {
                "movies" -> viewModel.selectTab(MainTab.MOVIES)
                "anime" -> viewModel.selectTab(MainTab.ANIME)
                "profile" -> viewModel.selectTab(MainTab.PROFILE)
                else -> viewModel.selectTab(MainTab.HOME)
            }
            appliedDefaultTab = true
        }
    }
    val appName = (appSettings["appName"] as? String)?.takeIf { it.isNotBlank() } ?: "CineBox"
    val visibleTabsCsv = (appSettings["visibleTabsCsv"] as? String) ?: "Home,Movies,Series,Anime"
    val searchEnabled = appSettings["searchEnabled"] as? Boolean ?: true
    val playerConfig = uiState.remoteAdminData.configs.firstOrNull { it.configType == "PLAYER" }?.payload.orEmpty()
    val remoteBufferMs = (playerConfig["bufferMs"] as? Number)?.toInt()?.coerceIn(3_000, 60_000) ?: 15_000
    val remoteSpeedOptions = (playerConfig["speedOptions"] as? String)
        ?.split(",")
        ?.mapNotNull { it.trim().removeSuffix("x").toFloatOrNull() }
        ?.filter { it in 0.25f..3.0f }
        ?.distinct()
        ?.take(10)
        ?.takeIf { it.isNotEmpty() }
        ?: listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val remoteAutoNext = playerConfig["autoNextEpisode"] as? Boolean ?: true
    val snackbarHostState = remember { SnackbarHostState() }
    val activeRelease = uiState.remoteAdminData.activeRelease
    var showUpdateDialog by remember { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    var updateBusy by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var downloadedUpdateFile by remember { mutableStateOf<java.io.File?>(null) }

    // A newer published release opens the update dialog on every fresh app launch.
    LaunchedEffect(activeRelease?.versionCode) {
        showUpdateDialog = activeRelease != null &&
            activeRelease.versionCode > BuildConfig.VERSION_CODE.toLong() &&
            activeRelease.downloadUrl.startsWith("https://")
    }

    LaunchedEffect(uiState.toastMessage) {
        val message = uiState.toastMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeToast()
        }
    }

    val videoOverlay = uiState.overlay as? OverlayState.VideoPlayer
    if (videoOverlay != null) {
        val activeItem = videoOverlay.mediaId?.let { uiState.findMediaById(it) }
        if (activeItem != null) {
            val related = remember(activeItem.id, uiState.allMedia.size) {
                uiState.allMedia
                    .filter { it.id != activeItem.id && it.type == activeItem.type }
                    .ifEmpty { uiState.allMedia.filter { it.id != activeItem.id } }
                    .take(9)
            }
            val episodesInSeason = videoOverlay.episodeCountBySeason[videoOverlay.selectedSeason]
                ?: if (activeItem.type == ContentType.MOVIE.name) 1 else 12
            PlayerPageScreen(
                mediaItem = activeItem,
                download = uiState.downloadFor(activeItem.id),
                relatedItems = related,
                downloadLookup = uiState::downloadFor,
                streamUrl = videoOverlay.streamUrl,
                streamHeaders = videoOverlay.headers,
                streamSources = videoOverlay.sources,
                activeSourceIndex = videoOverlay.activeSourceIndex,
                isResolving = videoOverlay.isResolving,
                resolveError = videoOverlay.resolveError,
                descriptionOverride = videoOverlay.descriptionOverride,
                totalSeasons = videoOverlay.totalSeasons,
                selectedSeason = videoOverlay.selectedSeason,
                selectedEpisode = videoOverlay.selectedEpisode,
                episodesInSeason = episodesInSeason,
                bufferMs = remoteBufferMs,
                speedOptions = remoteSpeedOptions,
                autoNextEpisode = remoteAutoNext,
                onSelectSource = viewModel::selectPlayerSource,
                onSelectEpisode = viewModel::selectPlayerEpisode,
                onRetryResolve = { viewModel.retryResolveStream(activeItem) },
                onToggleWatchlist = { viewModel.toggleWatchlist(activeItem) },
                onStartDownload = { viewModel.startDownload(activeItem) },
                onPauseDownload = { viewModel.pauseDownload(activeItem.id) },
                onResumeDownload = { viewModel.resumeDownload(activeItem.id) },
                onPlayRelated = { viewModel.playMediaDirectly(it) },
                onClose = { viewModel.closeOverlay() },
            )
            return
        }
        VideoPlayerScreen(
            title = videoOverlay.title,
            initialStreamUrl = videoOverlay.streamUrl,
            streamHeaders = videoOverlay.headers,
            isResolving = videoOverlay.isResolving,
            resolveError = videoOverlay.resolveError,
            onRetryResolve = null,
            onClose = { viewModel.closeOverlay() },
        )
        return
    }

    val seeMoreOverlay = uiState.overlay as? OverlayState.SeeMore
    if (seeMoreOverlay != null) {
        BackHandler { viewModel.closeOverlay() }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.backdropBrush),
    ) {
        val isExpanded = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpanded) {
                CineBoxNavigationRail(
                    selectedTab = uiState.selectedTab,
                    onTabSelected = { viewModel.selectTab(it) },
                )
            }

            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                // Always-visible Sticky Header with pill search + category tabs
                val topChipIndex = when {
                    seeMoreOverlay?.filterType == ContentType.SERIES -> 2
                    uiState.selectedTab == MainTab.MOVIES -> 1
                    uiState.selectedTab == MainTab.ANIME -> 3
                    uiState.selectedTab == MainTab.SPORTS -> 4
                    else -> 0
                }
                StickyCineBoxHeader(
                    searchQuery = uiState.searchQuery,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    activeDownloadCount = uiState.activeDownloadCount,
                    averageProgressPercent = uiState.averageRunningProgress,
                    selectedChipIndex = topChipIndex,
                    showCategoryTabs = uiState.selectedTab != MainTab.PROFILE && uiState.selectedTab != MainTab.CARTOONS && uiState.searchQuery.isBlank(),
                    visibleTabsCsv = visibleTabsCsv,
                    searchEnabled = searchEnabled,
                    appName = appName,
                    onCategoryTabClick = { idx ->
                        when (idx) {
                            0 -> {
                                viewModel.closeOverlay()
                                viewModel.selectTab(MainTab.HOME)
                            }
                            1 -> {
                                viewModel.closeOverlay()
                                viewModel.selectTab(MainTab.MOVIES)
                            }
                            2 -> viewModel.openOverlay(OverlayState.SeeMore("Series", ContentType.SERIES))
                            3 -> {
                                viewModel.closeOverlay()
                                viewModel.selectTab(MainTab.ANIME)
                            }
                            4 -> {
                                viewModel.closeOverlay()
                                viewModel.selectTab(MainTab.SPORTS)
                            }
                        }
                    },
                    onLogoClick = {
                        viewModel.updateSearchQuery("")
                        viewModel.closeOverlay()
                        viewModel.selectTab(MainTab.HOME)
                    },
                    onDownloadsClick = { viewModel.openOverlay(OverlayState.Downloads) },
                )

                // Main Content Area
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (seeMoreOverlay != null) {
                        val list = when (seeMoreOverlay.filterType) {
                            null -> uiState.liveLatest.ifEmpty { uiState.allMedia }
                            ContentType.MOVIE -> uiState.allMovies
                            ContentType.SERIES -> uiState.allSeries
                            ContentType.ANIME -> uiState.allAnime
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                IconButton(onClick = { viewModel.closeOverlay() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                                Text(
                                    text = "Back to Home",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            CatalogScreen(
                                title = seeMoreOverlay.title,
                                subtitle = "${list.size} live titles • lazy loaded",
                                genres = emptyList(),
                                selectedGenre = "All",
                                onGenreSelect = {},
                                fullItems = list,
                                visibleCount = uiState.pagination.visibleSeeMore,
                                isLoadingMore = uiState.pagination.isLoadingSeeMore,
                                onLoadMore = { viewModel.loadMoreSeeMore(seeMoreOverlay.filterType) },
                                uiState = uiState,
                                onMediaClick = { viewModel.playMediaDirectly(it) },
                                onQuickDownload = { viewModel.startDownload(it) },
                            )
                        }
                    } else {
                        Crossfade(
                            targetState = uiState.selectedTab,
                            label = "tab_crossfade",
                        ) { tab ->
                            when (tab) {
                                MainTab.HOME -> HomeScreen(
                                    uiState = uiState,
                                    onMediaClick = { viewModel.playMediaDirectly(it) },
                                    onQuickDownload = { viewModel.startDownload(it) },
                                    onBannerClick = { banner ->
                                        val remoteAction = banner.remoteId?.let { uiState.remoteAdminData.bannerActions[it] }
                                        if (remoteAction?.linkType == "EXTERNAL" && remoteAction.linkUrl.startsWith("https://")) {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(remoteAction.linkUrl)))
                                            }
                                        } else if (remoteAction?.linkType != "NONE") {
                                            val linked = banner.linkedMediaId?.let { id ->
                                                uiState.findMediaById(id)
                                            } ?: uiState.allMedia.firstOrNull {
                                                it.title.equals(banner.title, ignoreCase = true) ||
                                                    (remoteAction?.linkUrl?.isNotBlank() == true && it.remoteId == remoteAction.linkUrl)
                                            }
                                            if (linked != null) viewModel.playMediaDirectly(linked)
                                        }
                                    },
                                    onBannerDownloadClick = { banner ->
                                        val linked = banner.linkedMediaId?.let { id ->
                                            uiState.findMediaById(id)
                                        } ?: uiState.allMedia.firstOrNull {
                                            it.title.equals(banner.title, ignoreCase = true)
                                        }
                                        if (linked != null) {
                                            viewModel.startDownload(linked)
                                        }
                                    },
                                    onSeeMoreLatest = {
                                        viewModel.openOverlay(OverlayState.SeeMore("New Releases", null))
                                    },
                                    onSeeMoreMovies = { viewModel.selectTab(MainTab.MOVIES) },
                                    onSeeMoreSeries = {
                                        viewModel.openOverlay(
                                            OverlayState.SeeMore("Series", ContentType.SERIES),
                                        )
                                    },
                                    onSeeMoreAnime = { viewModel.selectTab(MainTab.ANIME) },
                                    onCategoryClick = { key ->
                                        when {
                                            key.startsWith("remote:") -> {
                                                val parts = key.split(":", limit = 3)
                                                val categoryType = parts.getOrNull(1).orEmpty()
                                                val slug = parts.getOrNull(2).orEmpty()
                                                val category = uiState.remoteAdminData.categories.firstOrNull { it.slug == slug }
                                                if (categoryType == "GENRE") {
                                                    viewModel.selectMovieGenre(category?.name ?: slug.replace("-", " ").replaceFirstChar { it.uppercase() })
                                                    viewModel.selectTab(MainTab.MOVIES)
                                                } else if (categoryType == "COLLECTION") {
                                                    viewModel.openOverlay(OverlayState.SeeMore(category?.name ?: "Collection", null))
                                                } else {
                                                    viewModel.selectMovieGenre(category?.name ?: slug.replace("-", " ").replaceFirstChar { it.uppercase() })
                                                    viewModel.selectTab(MainTab.MOVIES)
                                                }
                                            }
                                            key == "movies" -> viewModel.selectTab(MainTab.MOVIES)
                                            key == "action" -> {
                                                viewModel.selectMovieGenre("Action")
                                                viewModel.selectTab(MainTab.MOVIES)
                                            }
                                            key == "anime" -> viewModel.selectTab(MainTab.ANIME)
                                            key == "series" -> viewModel.openOverlay(OverlayState.SeeMore("Series", ContentType.SERIES))
                                            key == "sports" -> viewModel.selectTab(MainTab.SPORTS)
                                            key == "latest" -> viewModel.openOverlay(OverlayState.SeeMore("New Releases", null))
                                        }
                                    },
                                    onLoadMoreTrending = viewModel::loadMoreHomeTrending,
                                    onRetryLiveFetch = viewModel::retryLiveFetch,
                                )

                                MainTab.MOVIES -> CatalogScreen(
                                    title = "Movies",
                                    subtitle = "Live catalog • lazy loaded",
                                    genres = uiState.movieGenres,
                                    selectedGenre = uiState.selectedMovieGenre,
                                    onGenreSelect = viewModel::selectMovieGenre,
                                    fullItems = uiState.filteredMovies,
                                    visibleCount = uiState.pagination.visibleMovies,
                                    isLoadingMore = uiState.pagination.isLoadingMovies,
                                    onLoadMore = viewModel::loadMoreMovies,
                                    uiState = uiState,
                                    onMediaClick = { viewModel.playMediaDirectly(it) },
                                    onQuickDownload = { viewModel.startDownload(it) },
                                )

                                MainTab.ANIME -> CatalogScreen(
                                    title = "Anime",
                                    subtitle = "Live series & premieres • lazy loaded",
                                    genres = uiState.animeGenres,
                                    selectedGenre = uiState.selectedAnimeGenre,
                                    onGenreSelect = viewModel::selectAnimeGenre,
                                    fullItems = uiState.filteredAnime,
                                    visibleCount = uiState.pagination.visibleAnime,
                                    isLoadingMore = uiState.pagination.isLoadingAnime,
                                    onLoadMore = viewModel::loadMoreAnime,
                                    uiState = uiState,
                                    onMediaClick = { viewModel.playMediaDirectly(it) },
                                    onQuickDownload = { viewModel.startDownload(it) },
                                )

                                MainTab.SPORTS -> SportsScreen()

                                MainTab.CARTOONS -> CartoonsScreen { channel ->
                                    viewModel.openOverlay(
                                        OverlayState.VideoPlayer(
                                            title = channel.name,
                                            streamUrl = channel.url,
                                        ),
                                    )
                                }

                                MainTab.PROFILE -> ProfileScreen(
                                    uiState = uiState,
                                    onUpdateName = viewModel::setProfileName,
                                    onUpdatePhotoUri = viewModel::setProfilePhotoUri,
                                    onOpenDownloads = { viewModel.openOverlay(OverlayState.Downloads) },
                                    onOpenSaved = { viewModel.openOverlay(OverlayState.Saved) },
                                    onCheckUpdate = viewModel::checkForUpdate,
                                )
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    )
                }

                // Footer Navigation Bar: Home - Movies - Anime - Profile
                if (!isExpanded) {
                    BottomNavFooter(
                        selectedTab = uiState.selectedTab,
                        onTabSelected = { viewModel.selectTab(it) },
                    )
                }
            }
        }
    }

    // Modal Sheets
    when (val overlay = uiState.overlay) {
        OverlayState.Downloads -> DownloadsSheet(
            downloads = uiState.downloads,
            activeCount = uiState.activeDownloadCount,
            averageProgress = uiState.averageRunningProgress,
            onPause = viewModel::pauseDownload,
            onResume = viewModel::resumeDownload,
            onCancel = viewModel::cancelDownload,
            onClearCompleted = viewModel::clearCompletedDownloads,
            onPlayOffline = viewModel::playOfflineDownload,
            onDismiss = viewModel::closeOverlay,
        )

        OverlayState.Saved -> SavedSheet(
            savedItems = uiState.watchlistedItems,
            onItemClick = { viewModel.playMediaDirectly(it) },
            onRemoveSaved = viewModel::toggleWatchlist,
            onDismiss = viewModel::closeOverlay,
        )

        is OverlayState.MediaDetail -> {
            val item = uiState.findMediaById(overlay.mediaId)
            if (item != null) {
                MediaDetailSheet(
                    item = item,
                    download = uiState.downloadFor(item.id),
                    isResolvingStream = uiState.isResolvingStream,
                    resolvedStreamBadge = uiState.resolvedStreamBadge,
                    resolvedStreamError = uiState.resolvedStreamError,
                    onWatchNow = {
                        val readyUrl = uiState.resolvedStreamUrl ?: item.streamUrl.takeIf { it.isNotBlank() }
                        if (!readyUrl.isNullOrBlank()) {
                            viewModel.openOverlay(
                                OverlayState.VideoPlayer(
                                    title = item.title,
                                    streamUrl = readyUrl,
                                    headers = uiState.resolvedStreamHeaders,
                                ),
                            )
                        } else {
                            viewModel.retryResolveStream(item)
                        }
                    },
                    onRetryStream = { viewModel.retryResolveStream(item) },
                    onToggleWatchlist = { viewModel.toggleWatchlist(item) },
                    onStartDownload = { viewModel.startDownload(item) },
                    onPauseDownload = { viewModel.pauseDownload(item.id) },
                    onResumeDownload = { viewModel.resumeDownload(item.id) },
                    onDismiss = viewModel::closeOverlay,
                )
            }
        }

        else -> Unit
    }

    if (showUpdateDialog && activeRelease != null) {
        val changelogItems = remember(activeRelease.id, activeRelease.changelog) {
            activeRelease.changelog
                .lines()
                .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                .filter { it.isNotBlank() }
                .take(6)
                .ifEmpty { listOf("Bug fixes and performance improvements") }
        }
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "MovieBox Update",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "🚀 Update Now",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "A new version is available. Update to enjoy the latest features and improvements.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "What's New?",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    changelogItems.forEach { item ->
                        Text(
                            text = "✓  $item",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "Your version: ${BuildConfig.VERSION_NAME}  •  Latest: ${activeRelease.versionName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (updateBusy || updateProgress > 0) {
                        LinearProgressIndicator(
                            progress = { updateProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (updateBusy) "Downloading update… $updateProgress%" else "Download verified • 100%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    updateStatus?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!updateBusy) {
                            updateBusy = true
                            updateStatus = null
                            updateScope.launch {
                                try {
                                    val apk = downloadedUpdateFile?.takeIf { it.isFile }
                                        ?: AppUpdateInstaller.downloadAndVerify(
                                            context = context,
                                            url = activeRelease.downloadUrl,
                                            expectedSha256 = activeRelease.sha256Checksum,
                                            expectedSizeBytes = activeRelease.sizeBytes,
                                            onProgress = { updateProgress = it },
                                        ).also { downloadedUpdateFile = it }
                                    val installerOpened = AppUpdateInstaller.install(context, apk)
                                    if (installerOpened) showUpdateDialog = false
                                    else updateStatus = "Allow MovieBox to install unknown apps in Settings, then tap Update Now again."
                                } catch (error: Exception) {
                                    updateStatus = error.message ?: "Update download failed. Please try again."
                                } finally {
                                    updateBusy = false
                                }
                            }
                        }
                    },
                    enabled = !updateBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (updateBusy) "Downloading…" else if (downloadedUpdateFile != null) "Install Update" else "Update Now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUpdateDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}
