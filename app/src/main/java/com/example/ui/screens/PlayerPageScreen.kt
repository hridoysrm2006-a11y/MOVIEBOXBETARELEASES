package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.ContentType
import com.example.data.DownloadEntity
import com.example.data.DownloadStatus
import com.example.data.MediaEntity
import com.example.data.api.StreamSourceOption
import com.example.player.StreamFormatHelper
import com.example.player.VideoQualityOption
import com.example.ui.components.PosterMediaCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldStar
import com.example.ui.theme.LocalCineBoxTokens
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerPageScreen(
    mediaItem: MediaEntity,
    download: DownloadEntity?,
    relatedItems: List<MediaEntity>,
    downloadLookup: (Int) -> DownloadEntity?,
    streamUrl: String,
    streamHeaders: Map<String, String>,
    streamSources: List<StreamSourceOption>,
    activeSourceIndex: Int,
    isResolving: Boolean,
    resolveError: String?,
    descriptionOverride: String?,
    totalSeasons: Int,
    selectedSeason: Int,
    selectedEpisode: Int,
    episodesInSeason: Int,
    bufferMs: Int = 15_000,
    speedOptions: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f),
    autoNextEpisode: Boolean = true,
    onSelectSource: (Int) -> Unit,
    onSelectEpisode: (season: Int, episode: Int) -> Unit,
    onRetryResolve: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onStartDownload: () -> Unit,
    onPauseDownload: () -> Unit,
    onResumeDownload: () -> Unit,
    onPlayRelated: (MediaEntity) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tokens = LocalCineBoxTokens.current

    val (exoPlayer, trackSelector) = remember(streamHeaders, bufferMs) {
        StreamFormatHelper.buildExoPlayer(context, streamHeaders, bufferMs)
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderValue by remember { mutableFloatStateOf(0f) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var autoplayEnabled by remember(mediaItem.id, autoNextEpisode) { mutableStateOf(autoNextEpisode) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    // Local feedback reactions for the frosted glass bottom bar
    var reactionState by remember(mediaItem.id) { mutableIntStateOf(0) } // 0=none, 1=liked, -1=disliked

    var availableQualities by remember {
        mutableStateOf(listOf(VideoQualityOption(label = "Auto", height = 0, isAuto = true)))
    }
    var selectedQualityLabel by remember { mutableStateOf("Auto") }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSettingsMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSeasonMenu by remember { mutableStateOf(false) }

    val shareTitle: () -> Unit = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Watch ${mediaItem.title} (${mediaItem.year}) on MovieBox 2.0")
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Share title"))
        }
    }

    LaunchedEffect(mediaItem.id, selectedSeason, selectedEpisode, streamUrl, isResolving, exoPlayer) {
        if (isResolving || streamUrl.isBlank()) {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            positionMs = 0L
            durationMs = 0L
            seekSliderValue = 0f
            isBuffering = isResolving
            playbackError = null
            return@LaunchedEffect
        }
        playbackError = null
        isBuffering = true
        val item = StreamFormatHelper.buildMediaItem(streamUrl, mediaItem.title)
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    val latestActiveSourceIndex by rememberUpdatedState(activeSourceIndex)
    val latestStreamSources by rememberUpdatedState(streamSources)
    val latestOnSelectSource by rememberUpdatedState(onSelectSource)
    val latestAutoplay by rememberUpdatedState(autoplayEnabled)
    val latestRelated by rememberUpdatedState(relatedItems)
    val latestOnPlayRelated by rememberUpdatedState(onPlayRelated)

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    playbackError = null
                } else if (state == Player.STATE_ENDED && latestAutoplay) {
                    latestRelated.firstOrNull()?.let { latestOnPlayRelated(it) }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                availableQualities = StreamFormatHelper.extractVideoQualities(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                if (latestActiveSourceIndex + 1 < latestStreamSources.size) {
                    latestOnSelectSource(latestActiveSourceIndex + 1)
                    return
                }
                playbackError = "Couldn't play right now. Tap retry or switch server."
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    DisposableEffect(isFullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (isFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (isFullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(exoPlayer, isSeeking) {
        while (true) {
            if (!isSeeking) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
                seekSliderValue = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f
            }
            delay(350L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showQualityMenu, showSettingsMenu, showMoreMenu) {
        if (controlsVisible && isPlaying && !showQualityMenu && !showSettingsMenu && !showMoreMenu) {
            delay(4000L)
            controlsVisible = false
        }
    }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onClose()
    }

    val displayedError = playbackError ?: resolveError
    val frameShape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp)

    val playerBox: @Composable (Modifier) -> Unit = { boxMod ->
        Box(
            modifier = boxMod
                .clip(frameShape)
                .background(Color.Black)
                .then(
                    if (!isFullscreen) {
                        Modifier.border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color(0x66FFFFFF), Color(0x28E50914), Color(0x44FFFFFF)),
                            ),
                            shape = frameShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { controlsVisible = !controlsVisible }
                .testTag("player_video_surface"),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        this.resizeMode = resizeMode
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { pv ->
                    pv.player = exoPlayer
                    pv.resizeMode = resizeMode
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Subtle buffering / resolving state
            if ((isResolving || isBuffering) && displayedError == null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(Color(0x66120B0D))
                        .border(1.dp, Color(0x55FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = CrimsonPrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            // Clean frosted error card (no URLs, no error codes, no API text)
            if (displayedError != null && !isResolving) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xD9120A0C))
                        .border(1.dp, Color(0x66E50914), RoundedCornerShape(18.dp))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Button(
                        onClick = {
                            if (streamUrl.isBlank()) {
                                onRetryResolve()
                            } else {
                                playbackError = null
                                isBuffering = true
                                exoPlayer.prepare()
                                exoPlayer.play()
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        modifier = Modifier.height(40.dp).testTag("player_error_retry_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }

            // Frosted Glass Controls Overlay matching reference design
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x99120B0D),
                                    Color(0x381A0E12),
                                    Color(0xCC090608),
                                ),
                            ),
                        )
                        .then(if (isFullscreen) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier),
                ) {
                    // ── Top glass bar: Back + Avatar/Video label | Autoplay Pill + Aspect + CC + Gear ──
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0x33FFFFFF))
                                .clickable {
                                    if (isFullscreen) isFullscreen = false else onClose()
                                }
                                .testTag("player_back_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = Color(0xEEFFFFFF),
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = if (isFullscreen) mediaItem.title else "Video",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Autoplay Pill Toggle (like reference top-right pill switch)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { autoplayEnabled = !autoplayEnabled }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(20.dp)
                                    .clip(CircleShape)
                                    .background(if (autoplayEnabled) Color(0xD9FFFFFF) else Color(0x44FFFFFF))
                                    .padding(2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .align(if (autoplayEnabled) Alignment.CenterEnd else Alignment.CenterStart)
                                        .clip(CircleShape)
                                        .background(if (autoplayEnabled) CrimsonPrimary else Color(0xFF1F1F24)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (autoplayEnabled) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = "Autoplay toggle",
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }
                        }

                        // Aspect / Fit icon
                        GlassIconBtn(
                            icon = Icons.Rounded.AspectRatio,
                            contentDescription = "Aspect ratio",
                            onClick = {
                                resizeMode = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                            },
                        )

                        // CC / Quality icon
                        Box {
                            GlassIconBtn(
                                icon = Icons.Outlined.ClosedCaption,
                                contentDescription = "Quality options",
                                onClick = { showQualityMenu = true },
                            )
                            DropdownMenu(
                                expanded = showQualityMenu,
                                onDismissRequest = { showQualityMenu = false },
                            ) {
                                availableQualities.forEach { opt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = opt.label,
                                                fontWeight = if (opt.label == selectedQualityLabel) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        },
                                        onClick = {
                                            selectedQualityLabel = opt.label
                                            showQualityMenu = false
                                            if (opt.isAuto || opt.group == null) {
                                                trackSelector.parameters = trackSelector
                                                    .buildUponParameters()
                                                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                                    .build()
                                            } else {
                                                trackSelector.parameters = trackSelector
                                                    .buildUponParameters()
                                                    .setOverrideForType(
                                                        TrackSelectionOverride(opt.group, listOf(opt.trackIndex)),
                                                    )
                                                    .build()
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        // Settings Gear icon (Speed + Server switcher)
                        Box {
                            GlassIconBtn(
                                icon = Icons.Outlined.Settings,
                                contentDescription = "Playback settings",
                                onClick = { showSettingsMenu = true },
                            )
                            DropdownMenu(
                                expanded = showSettingsMenu,
                                onDismissRequest = { showSettingsMenu = false },
                            ) {
                                speedOptions.forEach { spd ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Speed ${spd}x",
                                                fontWeight = if (spd == playbackSpeed) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        },
                                        onClick = {
                                            playbackSpeed = spd
                                            exoPlayer.setPlaybackSpeed(spd)
                                            showSettingsMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // ── Center Big Frosted Glass Play Button + Skip 10s ──
                    if (displayedError == null && !isResolving) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(26.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x2EFFFFFF))
                                    .border(0.75.dp, Color(0x55FFFFFF), CircleShape)
                                    .clickable { exoPlayer.seekBack() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "Rewind 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            // Signature large frosted glass Play / Pause orb
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0x66FFFFFF), Color(0x33FFFFFF), Color(0x28E50914)),
                                        ),
                                    )
                                    .border(1.5.dp, Color(0xAAFFFFFF), CircleShape)
                                    .clickable {
                                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    }
                                    .testTag("player_play_pause_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x2EFFFFFF))
                                    .border(0.75.dp, Color(0x55FFFFFF), CircleShape)
                                    .clickable { exoPlayer.seekForward() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    // ── Bottom Glass Controls: Timestamp -> Sleek Red Seekbar -> Action Icon Row ──
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${
                                StreamFormatHelper.formatDuration(
                                    if (isSeeking && durationMs > 0) (seekSliderValue * durationMs).toLong() else positionMs,
                                )
                            } / ${StreamFormatHelper.formatDuration(durationMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(start = 4.dp),
                        )

                        Slider(
                            value = seekSliderValue.coerceIn(0f, 1f),
                            onValueChange = {
                                isSeeking = true
                                seekSliderValue = it
                            },
                            onValueChangeFinished = {
                                if (durationMs > 0) exoPlayer.seekTo((seekSliderValue * durationMs).toLong())
                                isSeeking = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = CrimsonPrimary,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color(0x55FFFFFF),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIconBtn(
                                    icon = if (reactionState == 1) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = "Like",
                                    tint = if (reactionState == 1) CrimsonPrimary else Color.White,
                                    onClick = { reactionState = if (reactionState == 1) 0 else 1 },
                                )
                                GlassIconBtn(
                                    icon = if (reactionState == -1) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                    contentDescription = "Dislike",
                                    tint = if (reactionState == -1) CrimsonPrimary else Color.White,
                                    onClick = { reactionState = if (reactionState == -1) 0 else -1 },
                                )
                                GlassIconBtn(
                                    icon = Icons.Rounded.VideoLibrary,
                                    contentDescription = "Switch server or reload",
                                    onClick = {
                                        if (streamSources.size > 1) {
                                            onSelectSource((activeSourceIndex + 1) % streamSources.size)
                                        } else {
                                            onRetryResolve()
                                        }
                                    },
                                )
                                GlassIconBtn(
                                    icon = if (mediaItem.isWatchlisted) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Save title",
                                    tint = if (mediaItem.isWatchlisted) CrimsonPrimary else Color.White,
                                    onClick = onToggleWatchlist,
                                )
                                GlassIconBtn(
                                    icon = Icons.Rounded.Share,
                                    contentDescription = "Share title",
                                    onClick = shareTitle,
                                )
                                Box {
                                    GlassIconBtn(
                                        icon = Icons.Rounded.MoreHoriz,
                                        contentDescription = "More options",
                                        onClick = { showMoreMenu = true },
                                    )
                                    DropdownMenu(
                                        expanded = showMoreMenu,
                                        onDismissRequest = { showMoreMenu = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Reload video") },
                                            onClick = {
                                                showMoreMenu = false
                                                onRetryResolve()
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Fit / Zoom / Fill") },
                                            onClick = {
                                                showMoreMenu = false
                                                resizeMode = when (resizeMode) {
                                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            GlassIconBtn(
                                icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                                onClick = { isFullscreen = !isFullscreen },
                                modifier = Modifier.testTag("player_fullscreen_button"),
                            )
                        }
                    }
                }
            }
        }
    }

    if (isFullscreen) {
        playerBox(modifier.fillMaxSize())
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(tokens.backdropBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("player_page_screen"),
        ) {
            // Rounded frosted glass player frame pinned cleanly at the top
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                playerBox(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10.6f),
                )
            }

            // Scrollable Watch Details
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                item(key = "player_title_block") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = mediaItem.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = GoldStar, modifier = Modifier.size(16.dp))
                                Text(
                                    text = String.format("%.1f", mediaItem.rating),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Text(
                                text = "• ${mediaItem.year} • ${mediaItem.genre} • ${mediaItem.quality}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Clean Action Row (Download, Save, Share, Reload — zero URL button!)
                item(key = "player_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val dlLabel = when (download?.statusEnum) {
                            DownloadStatus.DOWNLOADING -> "${download.progressPercent}%"
                            DownloadStatus.PAUSED -> "Resume"
                            DownloadStatus.COMPLETED -> "Saved"
                            else -> "Download"
                        }
                        val dlIcon = when (download?.statusEnum) {
                            DownloadStatus.DOWNLOADING -> Icons.Rounded.Pause
                            DownloadStatus.PAUSED -> Icons.Rounded.PlayArrow
                            DownloadStatus.COMPLETED -> Icons.Rounded.CheckCircle
                            else -> Icons.Rounded.Download
                        }
                        PlayerActionChip(
                            icon = dlIcon,
                            label = dlLabel,
                            tint = if (download?.statusEnum == DownloadStatus.COMPLETED) EmeraldSuccess
                            else MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                when (download?.statusEnum) {
                                    DownloadStatus.DOWNLOADING -> onPauseDownload()
                                    DownloadStatus.PAUSED -> onResumeDownload()
                                    DownloadStatus.COMPLETED -> Unit
                                    else -> onStartDownload()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("player_download_action"),
                        )
                        PlayerActionChip(
                            icon = if (mediaItem.isWatchlisted) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            label = if (mediaItem.isWatchlisted) "Saved" else "Save",
                            tint = if (mediaItem.isWatchlisted) CrimsonPrimary
                            else MaterialTheme.colorScheme.onSurface,
                            onClick = onToggleWatchlist,
                            modifier = Modifier.weight(1f).testTag("player_save_action"),
                        )
                        PlayerActionChip(
                            icon = Icons.Rounded.Share,
                            label = "Share",
                            tint = MaterialTheme.colorScheme.onSurface,
                            onClick = shareTitle,
                            modifier = Modifier.weight(1f).testTag("player_share_action"),
                        )
                        PlayerActionChip(
                            icon = Icons.Rounded.Refresh,
                            label = "Reload",
                            tint = MaterialTheme.colorScheme.onSurface,
                            onClick = onRetryResolve,
                            modifier = Modifier.weight(1f).testTag("player_reload_action"),
                        )
                    }
                }

                // Active Download Progress Bar
                if (download != null) {
                    item(key = "player_dl_bar") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(tokens.glassSurface)
                                .border(1.dp, tokens.glassBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (download.statusEnum == DownloadStatus.COMPLETED) "Offline download ready"
                                    else "Downloading (${String.format("%.1f", download.speedMbps)} MB/s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (download.statusEnum == DownloadStatus.COMPLETED) EmeraldSuccess
                                    else CrimsonPrimary,
                                )
                                Text(
                                    text = "${download.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (download.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                                color = if (download.statusEnum == DownloadStatus.COMPLETED) EmeraldSuccess else CrimsonPrimary,
                            )
                        }
                    }
                }

                // Server / Quality Selector
                if (streamSources.size > 1) {
                    item(key = "player_sources") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Servers",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(streamSources) { index, src ->
                                    val selected = index == activeSourceIndex
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(tokens.pillRadius))
                                            .background(if (selected) CrimsonPrimary else tokens.glassSurface)
                                            .border(
                                                1.dp,
                                                if (selected) CrimsonPrimary else tokens.glassBorder,
                                                RoundedCornerShape(tokens.pillRadius),
                                            )
                                            .clickable { onSelectSource(index) }
                                            .padding(horizontal = 14.dp, vertical = 9.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = src.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Episodes Selector
                val isEpisodic = mediaItem.type != ContentType.MOVIE.name || totalSeasons > 1 || episodesInSeason > 1
                if (isEpisodic) {
                    val epTotal = episodesInSeason.coerceIn(1, 24)
                    item(key = "player_episodes") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Episodes",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                if (mediaItem.type != ContentType.MOVIE.name || totalSeasons > 1) {
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(tokens.glassSurface)
                                                .border(1.dp, tokens.glassBorder, RoundedCornerShape(10.dp))
                                                .clickable { showSeasonMenu = true }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "Season $selectedSeason",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                            )
                                            Text("⌄", color = CrimsonPrimary, style = MaterialTheme.typography.titleMedium)
                                        }
                                        DropdownMenu(
                                            expanded = showSeasonMenu,
                                            onDismissRequest = { showSeasonMenu = false },
                                        ) {
                                            (1..totalSeasons.coerceAtLeast(1)).forEach { season ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "Season $season",
                                                            fontWeight = if (season == selectedSeason) FontWeight.Bold else FontWeight.Normal,
                                                        )
                                                    },
                                                    onClick = {
                                                        showSeasonMenu = false
                                                        if (season != selectedSeason) onSelectEpisode(season, 1)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items((1..epTotal).toList(), key = { "ep_${selectedSeason}_$it" }) { ep ->
                                    val activeEp = ep == selectedEpisode
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (activeEp) CrimsonPrimary else tokens.glassSurface)
                                            .border(
                                                1.dp,
                                                if (activeEp) CrimsonPrimary else tokens.glassBorder,
                                                RoundedCornerShape(12.dp),
                                            )
                                            .clickable { onSelectEpisode(selectedSeason, ep) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "EP $ep",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (activeEp) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (activeEp) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Storyline
                item(key = "player_storyline") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardRadius))
                            .background(tokens.glassSurface)
                            .border(1.dp, tokens.glassBorder, RoundedCornerShape(tokens.cardRadius))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Storyline",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = descriptionOverride?.takeIf { it.isNotBlank() } ?: mediaItem.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Related Grid
                if (relatedItems.isNotEmpty()) {
                    item(key = "player_related_header") {
                        Text(
                            text = "More Like This",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    items(
                        items = relatedItems.chunked(3),
                        key = { row -> "rel_${row.joinToString("_") { it.id.toString() }}" },
                    ) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            for (i in 0 until 3) {
                                val rel = row.getOrNull(i)
                                if (rel != null) {
                                    PosterMediaCard(
                                        item = rel,
                                        download = downloadLookup(rel.id),
                                        onClick = { onPlayRelated(rel) },
                                        onQuickDownloadClick = {},
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassIconBtn(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun PlayerActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalCineBoxTokens.current
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.glassSurface)
            .border(1.dp, tokens.glassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
