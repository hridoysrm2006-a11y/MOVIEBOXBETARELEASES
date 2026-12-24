package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadEntity
import com.example.data.DownloadStatus
import com.example.data.MediaEntity
import com.example.ui.components.CinematicArtwork
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStar
import com.example.ui.theme.LocalCineBoxTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailSheet(
    item: MediaEntity,
    download: DownloadEntity?,
    isResolvingStream: Boolean,
    resolvedStreamBadge: String?,
    resolvedStreamError: String?,
    onWatchNow: () -> Unit,
    onRetryStream: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onStartDownload: () -> Unit,
    onPauseDownload: () -> Unit,
    onResumeDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalCineBoxTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
                .testTag("media_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(tokens.bannerRadius))
                    .border(1.dp, tokens.glassBorder, RoundedCornerShape(tokens.bannerRadius)),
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
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = Color.White,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = item.type,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = GoldStar,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = String.format("%.1f", item.rating),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "• ${item.year} • ${item.genre} • ${item.duration}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailChip(label = item.quality)
                DetailChip(label = "${item.sizeMb.toInt()} MB")
                if (item.isAdminAdded) DetailChip(label = "Featured")
            }

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (download != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = when (download.statusEnum) {
                                DownloadStatus.COMPLETED -> "Offline pack ready"
                                DownloadStatus.PAUSED -> "Download paused"
                                else -> "Downloading (${String.format("%.1f", download.speedMbps)} MB/s)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (download.statusEnum == DownloadStatus.COMPLETED) EmeraldSuccess
                            else MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${download.progressPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (download.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (download.statusEnum == DownloadStatus.COMPLETED) EmeraldSuccess
                        else MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Primary Streaming Action (Media3 ExoPlayer 1.5.1)
            if (!resolvedStreamError.isNullOrBlank() && !isResolvingStream) {
                Text(
                    text = resolvedStreamError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = {
                    if (!resolvedStreamError.isNullOrBlank() && !isResolvingStream) {
                        onRetryStream()
                    } else if (!isResolvingStream) {
                        onWatchNow()
                    }
                },
                enabled = !isResolvingStream,
                shape = RoundedCornerShape(tokens.pillRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("detail_watch_now_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isResolvingStream -> "Catching live stream…"
                        !resolvedStreamError.isNullOrBlank() -> "Retry Live Stream"
                        !resolvedStreamBadge.isNullOrBlank() -> "Watch Now • $resolvedStreamBadge"
                        else -> "Watch Now • Live"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        when (download?.statusEnum) {
                            DownloadStatus.DOWNLOADING -> onPauseDownload()
                            DownloadStatus.PAUSED -> onResumeDownload()
                            DownloadStatus.COMPLETED -> Unit
                            else -> onStartDownload()
                        }
                    },
                    shape = RoundedCornerShape(tokens.pillRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (download?.statusEnum == DownloadStatus.COMPLETED) EmeraldSuccess
                        else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (download?.statusEnum == DownloadStatus.COMPLETED) Color.White
                        else MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_download_button"),
                ) {
                    Icon(
                        imageVector = when (download?.statusEnum) {
                            DownloadStatus.DOWNLOADING -> Icons.Rounded.Pause
                            DownloadStatus.PAUSED -> Icons.Rounded.PlayArrow
                            DownloadStatus.COMPLETED -> Icons.Rounded.CheckCircle
                            else -> Icons.Rounded.Download
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (download?.statusEnum) {
                            DownloadStatus.DOWNLOADING -> "Pause (${download.progressPercent}%)"
                            DownloadStatus.PAUSED -> "Resume (${download.progressPercent}%)"
                            DownloadStatus.COMPLETED -> "Downloaded"
                            else -> "Download Offline Pack"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onToggleWatchlist,
                    shape = RoundedCornerShape(tokens.pillRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (item.isWatchlisted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("detail_watchlist_button"),
                ) {
                    Icon(
                        imageVector = if (item.isWatchlisted) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_watchlist_toggle),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailChip(label: String) {
    val tokens = LocalCineBoxTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tokens.glassSurface)
            .border(0.75.dp, tokens.glassBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
