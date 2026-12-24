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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MediaEntity
import com.example.ui.components.LazyLoadingFooter
import com.example.ui.components.PosterMediaCard
import com.example.ui.components.ShimmerPosterCard
import com.example.ui.theme.LocalCineBoxTokens
import com.example.ui.viewmodel.CineBoxUiState

@Composable
fun CatalogScreen(
    title: String,
    subtitle: String,
    genres: List<String>,
    selectedGenre: String,
    onGenreSelect: (String) -> Unit,
    fullItems: List<MediaEntity>,
    visibleCount: Int,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    uiState: CineBoxUiState,
    onMediaClick: (MediaEntity) -> Unit,
    onQuickDownload: (MediaEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalCineBoxTokens.current
    val gridState = rememberLazyGridState()
    val displayedItems = fullItems.take(visibleCount)
    val hasMore = displayedItems.size < fullItems.size

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMore, hasMore) {
        if (shouldLoadMore && hasMore) {
            onLoadMore()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 108.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("catalog_grid_${title.lowercase().replace(" ", "_")}"),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "catalog_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${displayedItems.size}/${fullItems.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    if (genres.size > 1) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(genres, key = { it }) { genre ->
                                val active = genre == selectedGenre
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(tokens.pillRadius))
                                        .background(
                                            if (active) MaterialTheme.colorScheme.primary
                                            else tokens.glassSurface,
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (active) MaterialTheme.colorScheme.primary
                                            else tokens.glassBorder,
                                            shape = RoundedCornerShape(tokens.pillRadius),
                                        )
                                        .clickable { onGenreSelect(genre) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }

            if (displayedItems.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "catalog_empty_or_loading") {
                    if (uiState.isInitializing) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            repeat(3) { ShimmerPosterCard(modifier = Modifier.weight(1f)) }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = uiState.liveApiError ?: "No live titles found in this section.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(displayedItems, key = { "cat_${it.id}" }) { item ->
                    PosterMediaCard(
                        item = item,
                        download = uiState.downloadFor(item.id),
                        onClick = { onMediaClick(item) },
                        onQuickDownloadClick = { onQuickDownload(item) },
                    )
                }
            }

            if (isLoadingMore) {
                items(3, key = { "shimmer_$it" }) {
                    ShimmerPosterCard()
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "catalog_footer") {
                LazyLoadingFooter(isLoading = isLoadingMore, hasMore = hasMore)
            }
        }
    }
}
