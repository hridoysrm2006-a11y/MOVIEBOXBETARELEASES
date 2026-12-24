package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BannerEntity
import com.example.ui.theme.CrimsonPrimary
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun HeroBannerCarousel(
    banners: List<BannerEntity>,
    onBannerClick: (BannerEntity) -> Unit,
    onBannerDownloadClick: (BannerEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (banners.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { banners.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

    // Auto-advance loop keyed ONLY on isDragged & banners.size — NEVER on currentPage,
    // otherwise crossing the 50% midpoint cancels animateScrollToPage mid-transition!
    LaunchedEffect(isDragged, banners.size) {
        if (isDragged || banners.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4800L)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    // Safety snap: if pager ever rests off-center after a gesture/interrupt, settle cleanly
    LaunchedEffect(isDragged, pagerState.isScrollInProgress) {
        if (!isDragged && !pagerState.isScrollInProgress &&
            abs(pagerState.currentPageOffsetFraction) > 0.01f
        ) {
            pagerState.animateScrollToPage(pagerState.currentPage)
        }
    }

    Box(modifier = modifier.fillMaxWidth().clipToBounds()) {
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fill,
            contentPadding = PaddingValues(0.dp),
            pageSpacing = 0.dp,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_banner_carousel"),
        ) { page ->
            val banner = banners[page]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10.6f)
                    .clickable { onBannerClick(banner) }
                    .testTag("banner_slide_$page"),
            ) {
                CinematicArtwork(
                    artPreset = banner.artPreset,
                    customImageUri = banner.customImageUri,
                    contentDescription = banner.title,
                    tintIndex = banner.tintIndex,
                    cropIndex = banner.cropIndex,
                    scrimBottom = false,
                    modifier = Modifier.fillMaxSize(),
                )

                // Deep obsidian edge fade blending smoothly into the home background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0x55080507),
                                    0.45f to Color.Transparent,
                                    0.78f to Color(0xCC070709),
                                    1.0f to Color(0xFF070709),
                                ),
                            ),
                        ),
                )

                // Bottom overlay row: Title + dots on left, Crimson CTA + Download on right
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = banner.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xCCFFFFFF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(10.dp))

                        // Sleek compact dots directly under title (matching reference screenshot)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val dotCount = banners.size.coerceAtMost(8)
                            val activeDot = pagerState.currentPage % dotCount
                            repeat(dotCount) { i ->
                                val selected = i == activeDot
                                val w by animateDpAsState(
                                    targetValue = if (selected) 18.dp else 6.dp,
                                    label = "hero_dot_w",
                                )
                                val c by animateColorAsState(
                                    targetValue = if (selected) CrimsonPrimary else Color(0x66FFFFFF),
                                    label = "hero_dot_c",
                                )
                                Box(
                                    modifier = Modifier
                                        .height(5.dp)
                                        .width(w)
                                        .clip(CircleShape)
                                        .background(c),
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Primary Red Play Button (strictly Red & Black theme)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(CrimsonPrimary, Color(0xFFC00610)),
                                    ),
                                )
                                .clickable { onBannerClick(banner) }
                                .padding(horizontal = 16.dp)
                                .testTag("banner_watch_now_$page"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp),
                                )
                                Text(
                                    text = "Watch Now",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                            }
                        }

                        // Compact frosted download circle
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x55181014))
                                .border(0.8.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                                .clickable { onBannerDownloadClick(banner) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.cd_download_item),
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
