package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.data.BannerEntity
import com.example.data.DownloadEntity
import com.example.data.DownloadStatus
import com.example.data.MediaEntity
import com.example.data.RemoteStartupBanner
import com.example.ui.components.CinematicArtwork
import com.example.ui.components.HeroBannerCarousel
import com.example.ui.components.LatestUploadCard
import com.example.ui.components.LazyLoadingFooter
import com.example.ui.components.PosterMediaCard
import com.example.ui.components.ShimmerPosterCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalCineBoxTokens
import com.example.ui.viewmodel.CineBoxUiState
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CategoryTile(
    val title: String,
    val icon: String,
    val brush: Brush,
    val actionKey: String,
)

@Composable
fun HomeScreen(
    uiState: CineBoxUiState,
    onMediaClick: (MediaEntity) -> Unit,
    onQuickDownload: (MediaEntity) -> Unit,
    onBannerClick: (BannerEntity) -> Unit,
    onBannerDownloadClick: (BannerEntity) -> Unit,
    onSeeMoreLatest: () -> Unit,
    onSeeMoreMovies: () -> Unit,
    onSeeMoreSeries: () -> Unit,
    onSeeMoreAnime: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onLoadMoreTrending: () -> Unit,
    onRetryLiveFetch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFacebookPopup by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val startupPrefs = remember { context.getSharedPreferences("admin_startup_banners", 0) }
    var shownThisSession by remember { mutableStateOf(setOf<String>()) }
    var activeStartupBanner by remember { mutableStateOf<RemoteStartupBanner?>(null) }
    val todayKey = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }

    LaunchedEffect(uiState.remoteAdminData.startupBanners) {
        if (activeStartupBanner == null) {
            activeStartupBanner = uiState.remoteAdminData.startupBanners.firstOrNull { banner ->
                val versions = banner.targetVersions.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val versionMatches = versions.isEmpty() || versions.any {
                    it.equals("all", true) || it == "*" || it == BuildConfig.VERSION_NAME || it == BuildConfig.VERSION_CODE.toString()
                }
                versionMatches && when (banner.frequency) {
                    "EVERY_LAUNCH" -> true
                    "ONCE_PER_SESSION" -> banner.id !in shownThisSession
                    else -> startupPrefs.getString("seen_${banner.id}", null) != todayKey
                }
            }
        }
    }

    if (uiState.searchQuery.isNotBlank()) {
        SearchResultsList(
            query = uiState.searchQuery,
            isSearching = uiState.isSearchingLive,
            error = uiState.liveSearchError,
            results = uiState.searchResults,
            uiState = uiState,
            onMediaClick = onMediaClick,
            onQuickDownload = onQuickDownload,
            modifier = modifier,
        )
        return
    }

    if (uiState.isInitializing && uiState.allMedia.isEmpty() && uiState.banners.isEmpty() && uiState.remoteAdminData.inlineBanners.isEmpty() && uiState.remoteAdminData.startupBanners.isEmpty()) {
        LiveLoadingSkeleton(modifier = modifier)
        return
    }

    if (uiState.allMedia.isEmpty() && uiState.banners.isEmpty() && uiState.remoteAdminData.inlineBanners.isEmpty() && uiState.remoteAdminData.startupBanners.isEmpty()) {
        LiveErrorState(
            message = uiState.liveApiError ?: "No titles available right now.",
            onRetry = onRetryLiveFetch,
            modifier = modifier,
        )
        return
    }

    val maintenancePayload = uiState.remoteAdminData.configs
        .firstOrNull { it.id == "maintenance_config" }?.payload.orEmpty()
    val maintenanceEnabled = (maintenancePayload["maintenanceMode"] as? Boolean) == true
    val maintenanceMessage = (maintenancePayload["emergencyNotice"] as? String)
        ?.takeIf { it.isNotBlank() }
        ?: (maintenancePayload["message"] as? String).orEmpty()

    val managedSections = uiState.remoteAdminData.homeSections
    fun sectionEnabled(type: String, defaultValue: Boolean = true): Boolean =
        if (managedSections.isEmpty()) defaultValue else managedSections.any { it.sectionType == type }
    fun sectionTitle(type: String, fallback: String): String =
        managedSections.firstOrNull { it.sectionType == type }?.title ?: fallback

    val listState = rememberLazyListState()
    val trendingSlice = uiState.trendingPool.take(uiState.pagination.visibleHomeTrending)
    val hasMoreTrending = trendingSlice.size < uiState.trendingPool.size

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 2
        }
    }

    LaunchedEffect(shouldLoadMore, hasMoreTrending) {
        if (shouldLoadMore && hasMoreTrending) {
            onLoadMoreTrending()
        }
    }

    val categories = remember(uiState.remoteAdminData.categories) {
        val remote = uiState.remoteAdminData.categories
        if (remote.isNotEmpty()) {
            remote.mapIndexed { index, category ->
                val palettes = listOf(
                    listOf(Color(0xFF3A0C12), Color(0xFF140D10)),
                    listOf(Color(0xFF1F1D24), Color(0xFF100E12)),
                    listOf(Color(0xFF2B0E1D), Color(0xFF110A0E)),
                    listOf(Color(0xFF281214), Color(0xFF110B0D)),
                )
                CategoryTile(
                    title = category.name,
                    icon = when {
                        category.name.contains("movie", true) -> "🎬"
                        category.name.contains("series", true) || category.name.contains("show", true) -> "📺"
                        category.name.contains("anime", true) -> "🎴"
                        category.name.contains("sport", true) -> "⚽"
                        category.name.contains("action", true) -> "🔥"
                        else -> "✦"
                    },
                    brush = Brush.linearGradient(palettes[index % palettes.size]),
                    actionKey = "remote:${category.categoryType}:${category.slug}",
                )
            }
        } else {
            listOf(
                CategoryTile("Movies", "🎬", Brush.linearGradient(listOf(Color(0xFF3A0C12), Color(0xFF140D10))), "movies"),
                CategoryTile("Series", "📺", Brush.linearGradient(listOf(Color(0xFF281214), Color(0xFF110B0D))), "series"),
                CategoryTile("Anime", "🎴", Brush.linearGradient(listOf(Color(0xFF2B0E1D), Color(0xFF110A0E))), "anime"),
                CategoryTile("Sports", "⚽", Brush.linearGradient(listOf(Color(0xFF1F1D24), Color(0xFF100E12))), "sports"),
                CategoryTile("Latest", "✦", Brush.linearGradient(listOf(Color(0xFF20181A), Color(0xFF0E0B0C))), "latest"),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070709)),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("home_lazy_column"),
        ) {
            // 1. Edge-to-Edge Hero Banner Carousel (matching new MovieBox layout)
            if (uiState.banners.isNotEmpty() && sectionEnabled("HERO_SLIDER")) {
                item(key = "hero_banners") {
                    HeroBannerCarousel(
                        banners = uiState.banners,
                        onBannerClick = onBannerClick,
                        onBannerDownloadClick = onBannerDownloadClick,
                    )
                }
            }

            if (maintenanceEnabled) {
                item(key = "admin_maintenance_notice") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF3A2110))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Scheduled Maintenance", color = Color(0xFFFFC477), fontWeight = FontWeight.Bold)
                        Text(
                            maintenanceMessage.ifBlank { "The service is undergoing maintenance. Some features may be unavailable." },
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            // Developer-support banner
            item(key = "community_support_banners") {
                HomeCommunityBanners()
            }

            // Quick access tiles: one-tap destinations instead of nested category menus.
            item(key = "section_categories") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Explore",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(categories.take(5), key = { it.title }) { cat ->
                            Column(
                                modifier = Modifier
                                    .width(76.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(Color(0xFF111014))
                                    .border(1.dp, Color(0x66E50914), RoundedCornerShape(15.dp))
                                    .clickable { onCategoryClick(cat.actionKey) }
                                    .padding(vertical = 11.dp, horizontal = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cat.brush),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(cat.icon, fontSize = 21.sp)
                                }
                                Text(
                                    text = cat.title,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            items(
                items = uiState.remoteAdminData.inlineBanners,
                key = { banner -> "admin_inline_${banner.id}" },
            ) { banner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF17171C))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(banner.title, color = Color.White, fontWeight = FontWeight.Bold)
                        if (banner.message.isNotBlank()) {
                            Text(banner.message, color = Color(0xFFD0D0D5), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (banner.linkType != "NONE" && banner.linkUrl.isNotBlank()) {
                        Button(
                            onClick = {
                                if (banner.linkType == "EXTERNAL" && banner.linkUrl.startsWith("https://")) {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(banner.linkUrl))) }
                                } else if (banner.linkType == "INTERNAL") {
                                    uiState.allMedia.firstOrNull {
                                        it.remoteId == banner.linkUrl || it.title.equals(banner.linkUrl, ignoreCase = true)
                                    }?.let(onMediaClick)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) { Text("Open") }
                    }
                }
            }

            if (managedSections.isEmpty()) {
                // Default shelves remain the fallback until Admin publishes custom Home Sections.
                if (uiState.liveLatest.isNotEmpty()) {
                    item(key = "section_latest_shelf") {
                        HorizontalPosterShelf(
                            title = "New Releases",
                            items = uiState.liveLatest.take(12),
                            downloadLookup = uiState::downloadFor,
                            onMoreClick = onSeeMoreLatest,
                            onItemClick = onMediaClick,
                            onQuickDownload = onQuickDownload,
                            showNewBadge = true,
                        )
                    }
                }
                if (uiState.allMovies.isNotEmpty()) {
                    item(key = "section_movies_shelf") {
                        HorizontalPosterShelf(
                            title = "Top Movies",
                            items = uiState.allMovies.take(12),
                            downloadLookup = uiState::downloadFor,
                            onMoreClick = onSeeMoreMovies,
                            onItemClick = onMediaClick,
                            onQuickDownload = onQuickDownload,
                        )
                    }
                }
                if (uiState.allSeries.isNotEmpty()) {
                    item(key = "section_series_shelf") {
                        HorizontalPosterShelf(
                            title = "Top Series",
                            items = uiState.allSeries.take(12),
                            downloadLookup = uiState::downloadFor,
                            onMoreClick = onSeeMoreSeries,
                            onItemClick = onMediaClick,
                            onQuickDownload = onQuickDownload,
                        )
                    }
                }
                if (uiState.allAnime.isNotEmpty()) {
                    item(key = "section_anime_shelf") {
                        HorizontalPosterShelf(
                            title = "Anime",
                            items = uiState.allAnime.take(12),
                            downloadLookup = uiState::downloadFor,
                            onMoreClick = onSeeMoreAnime,
                            onItemClick = onMediaClick,
                            onQuickDownload = onQuickDownload,
                        )
                    }
                }
                if (trendingSlice.isNotEmpty()) {
                    item(key = "section_trending_header") {
                        ShelfHeader(title = "More Trending", onMoreClick = null)
                    }
                    val trendingRows = trendingSlice.chunked(3)
                    items(
                        items = trendingRows,
                        key = { row -> "trending_row_${row.joinToString("_") { it.id.toString() }}" },
                    ) { row ->
                        ThreeColumnPosterRow(
                            rowItems = row,
                            uiState = uiState,
                            onMediaClick = onMediaClick,
                            onQuickDownload = onQuickDownload,
                        )
                    }
                }
            } else {
                // Admin-defined order, titles, visibility, and target filters drive the Home shelves.
                items(
                    items = managedSections,
                    key = { section -> "admin_home_section_${section.id}" },
                ) { section ->
                    val shelfItems = when (section.sectionType) {
                        "LATEST_MOVIES" -> uiState.liveLatest
                        "POPULAR_MOVIES" -> uiState.allMovies.sortedByDescending { it.isFeatured }
                        "TRENDING_MOVIES" -> uiState.allMedia.filter { it.isTrending }.ifEmpty { uiState.allMedia.sortedByDescending { it.rating } }
                        "TOP_RATED" -> uiState.allMedia.sortedByDescending { it.rating }
                        "RECOMMENDED" -> uiState.allMedia.filter { it.isRecommended }.ifEmpty { uiState.allMedia.filter { it.rating >= 8.0f } }
                        "LATEST_SERIES" -> uiState.allSeries
                        "CONTINUE_WATCHING" -> uiState.watchlistedItems
                        "CUSTOM" -> {
                            val filter = section.targetFilter.trim()
                            if (filter.isBlank()) uiState.allMedia
                            else uiState.allMedia.filter {
                                it.title.contains(filter, ignoreCase = true) ||
                                    it.genre.contains(filter, ignoreCase = true) ||
                                    it.type.equals(filter, ignoreCase = true)
                            }
                        }
                        else -> emptyList()
                    }
                    if (shelfItems.isNotEmpty()) {
                        val onMore = {
                            when (section.sectionType) {
                                "LATEST_SERIES" -> onSeeMoreSeries()
                                "LATEST_MOVIES" -> onSeeMoreLatest()
                                "POPULAR_MOVIES", "TRENDING_MOVIES", "TOP_RATED" -> onSeeMoreMovies()
                                else -> onSeeMoreLatest()
                            }
                        }
                        if (section.layoutStyle.equals("GRID", ignoreCase = true)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ShelfHeader(title = section.title, onMoreClick = onMore)
                                shelfItems.take(18).chunked(3).forEach { row ->
                                    ThreeColumnPosterRow(
                                        rowItems = row,
                                        uiState = uiState,
                                        onMediaClick = onMediaClick,
                                        onQuickDownload = onQuickDownload,
                                    )
                                }
                            }
                        } else {
                            HorizontalPosterShelf(
                                title = section.title,
                                items = shelfItems.take(18),
                                downloadLookup = uiState::downloadFor,
                                onMoreClick = onMore,
                                onItemClick = onMediaClick,
                                onQuickDownload = onQuickDownload,
                                showNewBadge = section.sectionType == "LATEST_MOVIES",
                            )
                        }
                    }
                }
            }

            if (uiState.pagination.isLoadingHome) {
                item(key = "trending_shimmer") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        repeat(3) { ShimmerPosterCard(modifier = Modifier.weight(1f)) }
                    }
                }
            }

            item(key = "home_lazy_footer") {
                LazyLoadingFooter(
                    isLoading = uiState.pagination.isLoadingHome,
                    hasMore = hasMoreTrending,
                )
            }
        }
    }

    activeStartupBanner?.let { banner ->
        AdminStartupBannerDialog(
            banner = banner,
            onDismiss = {
                when (banner.frequency) {
                    "ONCE_PER_SESSION" -> shownThisSession = shownThisSession + banner.id
                    "ONCE_PER_DAY" -> startupPrefs.edit().putString("seen_${banner.id}", todayKey).apply()
                }
                activeStartupBanner = null
            },
            onAction = {
                when {
                    banner.linkType == "EXTERNAL" && banner.linkUrl.startsWith("https://") -> {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(banner.linkUrl))) }
                    }
                    banner.linkType == "INTERNAL" -> {
                        val target = uiState.allMedia.firstOrNull {
                            it.remoteId == banner.linkUrl || it.title.equals(banner.linkUrl, ignoreCase = true)
                        }
                        if (target != null) onMediaClick(target)
                    }
                }
                when (banner.frequency) {
                    "ONCE_PER_SESSION" -> shownThisSession = shownThisSession + banner.id
                    "ONCE_PER_DAY" -> startupPrefs.edit().putString("seen_${banner.id}", todayKey).apply()
                }
                activeStartupBanner = null
            },
        )
    }
}

@Composable
private fun AdminStartupBannerDialog(
    banner: RemoteStartupBanner,
    onDismiss: () -> Unit,
    onAction: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF111114))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (banner.imageUrl.startsWith("https://")) {
                AsyncImage(
                    model = banner.imageUrl,
                    contentDescription = banner.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)),
                )
            }
            Text(banner.title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (banner.message.isNotBlank()) {
                Text(banner.message, color = Color(0xFFD5D5D8), style = MaterialTheme.typography.bodyMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Close") }
                if (banner.linkType != "NONE" && banner.linkUrl.isNotBlank()) {
                    Button(onClick = onAction) { Text("Open") }
                }
            }
        }
    }
}

@Composable
private fun ShelfHeader(
    title: String,
    onMoreClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = Color.White,
        )
        if (onMoreClick != null) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onMoreClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("see_more_${title.lowercase().replace(" ", "_")}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "More",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xBBFFFFFF),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color(0xBBFFFFFF),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun HorizontalPosterShelf(
    title: String,
    items: List<MediaEntity>,
    downloadLookup: (Int) -> DownloadEntity?,
    onMoreClick: (() -> Unit)?,
    onItemClick: (MediaEntity) -> Unit,
    onQuickDownload: (MediaEntity) -> Unit,
    showNewBadge: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShelfHeader(title = title, onMoreClick = onMoreClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items, key = { "${title}_${it.id}" }) { item ->
                CompactShelfPosterCard(
                    item = item,
                    download = downloadLookup(item.id),
                    showNewBadge = showNewBadge,
                    onClick = { onItemClick(item) },
                    onQuickDownload = { onQuickDownload(item) },
                )
            }
        }
    }
}

@Composable
private fun CompactShelfPosterCard(
    item: MediaEntity,
    download: DownloadEntity?,
    showNewBadge: Boolean,
    onClick: () -> Unit,
    onQuickDownload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(114.dp)
            .clickable(onClick = onClick)
            .testTag("shelf_card_${item.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF141114))
                .border(0.6.dp, Color(0x20FFFFFF), RoundedCornerShape(10.dp)),
        ) {
            CinematicArtwork(
                artPreset = item.artPreset,
                customImageUri = item.customImageUri,
                contentDescription = item.title,
                tintIndex = item.tintIndex,
                cropIndex = item.cropIndex,
                scrimBottom = true,
                modifier = Modifier.fillMaxSize(),
            )

            // Crisp corner badge (matching sleek reference cards)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (showNewBadge) CrimsonPrimary else Color(0xB8000000))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = if (showNewBadge) "NEW" else item.quality.substringBefore(" ").take(6),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = Color.White,
                )
            }

            // Compact bottom-right quick download button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when (download?.statusEnum) {
                            DownloadStatus.COMPLETED -> EmeraldSuccess
                            DownloadStatus.DOWNLOADING -> CrimsonPrimary
                            else -> Color(0x99000000)
                        },
                    )
                    .clickable(onClick = onQuickDownload),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (download?.statusEnum == DownloadStatus.COMPLETED) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                    contentDescription = "Download ${item.title}",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
            ),
            color = Color(0xFFEAEAF0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LiveLoadingSkeleton(modifier: Modifier = Modifier) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .testTag("home_live_loading"),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10.6f)
                    .background(Color(0xFF141012)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        color = CrimsonPrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "Loading catalog…",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xBBFFFFFF),
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(3) { ShimmerPosterCard(modifier = Modifier.weight(1f)) }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(3) { ShimmerPosterCard(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun LiveErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalCineBoxTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(tokens.glassSurface)
                .border(1.dp, tokens.glassBorder, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = "Unavailable",
                tint = CrimsonPrimary,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = "Temporarily Unavailable",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xAAFFFFFF),
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonPrimary,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("home_retry_live_button"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
private fun ThreeColumnPosterRow(
    rowItems: List<MediaEntity>,
    uiState: CineBoxUiState,
    onMediaClick: (MediaEntity) -> Unit,
    onQuickDownload: (MediaEntity) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (i in 0 until 3) {
            val item = rowItems.getOrNull(i)
            if (item != null) {
                PosterMediaCard(
                    item = item,
                    download = uiState.downloadFor(item.id),
                    onClick = { onMediaClick(item) },
                    onQuickDownloadClick = { onQuickDownload(item) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    query: String,
    isSearching: Boolean,
    error: String?,
    results: List<MediaEntity>,
    uiState: CineBoxUiState,
    onMediaClick: (MediaEntity) -> Unit,
    onQuickDownload: (MediaEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .testTag("search_results_list"),
    ) {
        item {
            Text(
                text = if (isSearching) "Searching for \"$query\"…"
                else "Results for \"$query\" (${results.size})",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
        }
        when {
            isSearching -> {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = CrimsonPrimary)
                    }
                }
            }
            !error.isNullOrBlank() -> {
                item {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            results.isEmpty() -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No matching titles found",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Try searching another movie, series, or anime",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0x99FFFFFF),
                        )
                    }
                }
            }
            else -> {
                items(results, key = { "search_${it.id}" }) { item ->
                    LatestUploadCard(
                        item = item,
                        download = uiState.downloadFor(item.id),
                        onClick = { onMediaClick(item) },
                        onQuickDownloadClick = { onQuickDownload(item) },
                    )
                }
            }
        }
    }
}


@Composable
private fun HomeCommunityBanners() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("home_promo_banners", 0) }
    var showSupport by remember { mutableStateOf(!prefs.getBoolean("hide_support", false)) }

    if (showSupport) {
        PromoBannerCard(
            title = "Support the Developer",
            message = "একটি বিজ্ঞাপন দেখে ডেভেলপারকে সাহায্য করুন।",
            buttonText = "WATCH AD",
            onAction = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://asiafilm.org/4/202ff7a365d323a5cf2ae73620ed0170")))
            },
            onDismiss = {
                showSupport = false
                prefs.edit().putBoolean("hide_support", true).apply()
            },
            accent = Color(0xFFB58A36),
        )
    }
}

@Composable
private fun FacebookGroupPopup(onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF172B4D), Color(0xFF101116), Color(0xFF1C1019))))
                .border(1.dp, Color(0xFF3978D7).copy(alpha = 0.75f), RoundedCornerShape(26.dp))
                .padding(22.dp),
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).size(34.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xCCFFFFFF))
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1877F2))
                        .border(2.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "f",
                        color = Color.White,
                        fontSize = 58.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 62.sp,
                    )
                }
                Text(
                    text = "JOIN OUR FACEBOOK GROUP",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "MovieBox কমিউনিটির সাথে যুক্ত থাকুন! নতুন আপডেট, খবর এবং সবার সঙ্গে আলোচনা করতে আমাদের Facebook গ্রুপে জয়েন করুন।",
                    color = Color(0xFFD7D9E0),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.facebook.com/share/g/1P2VuaWDyu/")))
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1877F2)),
                ) {
                    Text("JOIN NOW", color = Color.White, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                }
                Text(
                    text = "আপনি চাইলে এখনই বন্ধ করতে পারেন",
                    color = Color(0x88FFFFFF),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun PromoBannerCard(
    title: String,
    message: String,
    buttonText: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    accent: Color,
) {
    Box(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF241116), Color(0xFF100D10))))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.TopEnd).size(30.dp),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss banner", tint = Color(0xCCFFFFFF), modifier = Modifier.size(17.dp))
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(end = 28.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(message, style = MaterialTheme.typography.bodySmall, color = Color(0xCCFFFFFF))
            Box(
                modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(accent)
                    .clickable(onClick = onAction).padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(buttonText, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
            }
        }
    }
}
