package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.LocalCineBoxTokens

@Composable
fun StickyCineBoxHeader(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    activeDownloadCount: Int,
    averageProgressPercent: Int,
    onLogoClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    selectedChipIndex: Int = 0,
    showCategoryTabs: Boolean = true,
    onCategoryTabClick: (Int) -> Unit = {},
    visibleTabsCsv: String = "Home,Movies,Series,Anime",
    searchEnabled: Boolean = true,
    appName: String = "CineBox",
    modifier: Modifier = Modifier,
) {
    val tokens = LocalCineBoxTokens.current
    val focusManager = LocalFocusManager.current
    val animatedProgress by animateFloatAsState(
        targetValue = (averageProgressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f),
        label = "header_dl_progress",
    )

    val topTabs = listOf("Trending", "Movies", "Series", "Anime", "Sports")
    val visibleTabs = visibleTabsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF50B0709), Color(0xEC090608)),
                ),
            )
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Left: App Logo (48.dp touch target)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onLogoClick)
                    .testTag("header_logo_button"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(CrimsonPrimary.copy(alpha = 0.85f), Color(0x33FFFFFF)),
                            ),
                            shape = RoundedCornerShape(11.dp),
                        ),
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_cinebox_logo),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }

            // Center: Search field or remotely configured app title.
            if (searchEnabled) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0x28FFFFFF))
                    .border(
                        width = 0.8.dp,
                        color = if (searchQuery.isNotEmpty()) CrimsonPrimary.copy(alpha = 0.85f) else Color(0x2EFFFFFF),
                        shape = RoundedCornerShape(22.dp),
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search_icon),
                    tint = if (searchQuery.isNotEmpty()) CrimsonPrimary else Color(0xCCFFFFFF),
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0x99FFFFFF),
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.White,
                        ),
                        cursorBrush = SolidColor(CrimsonPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("header_search_input"),
                    )
                }
                AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("header_search_clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_search_clear),
                            tint = Color(0xCCFFFFFF),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            } else {
                Box(modifier = Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.CenterStart) {
                    Text(appName, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            // Right: Downloads icon with live % progress ring + running badge
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDownloadsClick)
                    .testTag("header_downloads_button"),
                contentAlignment = Alignment.Center,
            ) {
                if (activeDownloadCount > 0) {
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(40.dp),
                        color = CrimsonPrimary,
                        trackColor = CrimsonPrimary.copy(alpha = 0.22f),
                        strokeWidth = 3.dp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (activeDownloadCount > 0) Color(0xFF2B0B0F) else Color(0x1EFFFFFF))
                        .border(
                            width = 0.8.dp,
                            color = if (activeDownloadCount > 0) CrimsonPrimary.copy(alpha = 0.7f) else Color(0x2EFFFFFF),
                            shape = RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeDownloadCount > 0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.cd_downloads),
                                tint = CrimsonPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "$averageProgressPercent%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = Color.White,
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = stringResource(R.string.cd_downloads),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (activeDownloadCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-1).dp, y = 1.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(CrimsonPrimary)
                            .border(1.5.dp, Color(0xFF0A0608), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (activeDownloadCount > 9) "9+" else activeDownloadCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Bold Category Strip right under search bar (matching new design)
        if (showCategoryTabs) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                topTabs.forEachIndexed { idx, label ->
                    val canonical = if (label == "Trending") "Home" else label
                    val isVisible = visibleTabs.isEmpty() || visibleTabs.any { it.equals(label, true) || it.equals(canonical, true) }
                    if (isVisible) {
                    val isActive = idx == selectedChipIndex
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onCategoryTabClick(idx) }
                            .padding(vertical = 4.dp)
                            .testTag("top_tab_${label.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (isActive) 15.sp else 14.sp,
                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                            ),
                            color = if (isActive) Color.White else Color(0x99FFFFFF),
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(if (isActive) 22.dp else 0.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(if (isActive) CrimsonPrimary else Color.Transparent),
                        )
                    }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(tokens.glassBorder.copy(alpha = 0.25f)),
        )
    }
}
