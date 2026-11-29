package com.example.silo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.painterResource
import com.example.silo.R
import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.ui.components.FullTitlesToggle
import com.example.silo.ui.components.LocalFullTitles
import com.example.silo.ui.components.SiloTopAppBar
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.silo.ui.viewmodel.PlayerViewModel
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.PaddingValues
import com.example.silo.ui.components.SiloSwitch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloMotion
import com.example.silo.ui.theme.SiloSemanticColors
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils

private fun Context.findActivity(): Activity? {
    var currentContext = this
    while (currentContext is ContextWrapper) {
        if (currentContext is Activity) {
            return currentContext
        }
        currentContext = currentContext.baseContext
    }
    return null
}

private fun isNetworkAvailable(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
}

@Composable
private fun rememberIsNetworkAvailable(): Boolean {
    val context = LocalContext.current
    var isAvailable by remember(context) { mutableStateOf(isNetworkAvailable(context)) }
    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        if (cm == null) {
            isAvailable = false
            onDispose { }
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isAvailable = isNetworkAvailable(context)
                }

                override fun onLost(network: Network) {
                    isAvailable = if (cm.activeNetwork == network) false else isNetworkAvailable(context)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    isAvailable = isNetworkAvailable(context)
                }
            }
            isAvailable = isNetworkAvailable(context)
            runCatching { cm.registerDefaultNetworkCallback(callback) }
            onDispose {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }
    return isAvailable
}

@Composable
private fun PlayerThumbnailImage(
    thumbnailUrl: String?,
    contentDescription: String?,
    isNetworkAvailable: Boolean,
    modifier: Modifier = Modifier,
    spinnerSize: androidx.compose.ui.unit.Dp = SiloSizes.RowCompact,
) {
    if (thumbnailUrl.isNullOrBlank()) {
        Box(modifier = modifier.background(SiloColors.ThumbnailPlaceholder))
        return
    }
    val context = LocalContext.current
    val isRemote = thumbnailUrl.startsWith("http://", ignoreCase = true) ||
        thumbnailUrl.startsWith("https://", ignoreCase = true)
    val imageRequest = remember(context, thumbnailUrl, isRemote, isNetworkAvailable) {
        ImageRequest.Builder(context)
            .data(thumbnailUrl)
            .apply {
                if (isRemote && !isNetworkAvailable) {
                    networkCachePolicy(CachePolicy.DISABLED)
                }
            }
            .build()
    }
    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = contentDescription,
        loading = {
            if (isRemote && !isNetworkAvailable) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SiloColors.ThumbnailPlaceholder)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(spinnerSize),
                        color = SiloColors.Accent,
                        strokeWidth = 3.dp
                    )
                }
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SiloColors.ThumbnailPlaceholder)
            )
        },
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

/**
 * Item representation for the Up Next queue in the player.
 */
data class PlayerQueueItem(
    val id: String,
    val title: String,
    val channelName: String = "",
    val durationSeconds: Long = 0L,
    val thumbnailUrl: String? = null,
    val isPlaying: Boolean = false,
    val downloadId: Long? = null,
    val streamIndex: Int = 0,
    val originalIndex: Int? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    videoId: String,
    streamIndex: Int,
    downloadId: Long? = null,
    viewModel: PlayerViewModel = hiltViewModel(),
    onBack: () -> Unit,
    queue: List<PlayerQueueItem> = emptyList(),
    contextTitle: String? = null,
    contextType: String? = null,
    autoplayNext: Boolean = true,
    onQueueReordered: ((List<PlayerQueueItem>) -> Unit)? = null,
    onQueueItemClick: ((PlayerQueueItem) -> Unit)? = null,
    onAutoplayToggle: ((Boolean) -> Unit)? = null,
    onRemoveFromQueue: ((PlayerQueueItem) -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val vmQueue by viewModel.queue.collectAsStateWithLifecycle()
    val vmContextTitle by viewModel.queueContextTitle.collectAsStateWithLifecycle()
    val vmContextType by viewModel.queueContextType.collectAsStateWithLifecycle()
    val playbackHistory by viewModel.playbackHistory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isNetworkAvailable = rememberIsNetworkAvailable()
    val coroutineScope = rememberCoroutineScope()
    val collectionsPreferences = remember(context) { CollectionsPreferences(context.applicationContext) }
    val globalFullTitles by collectionsPreferences.fullTitles.collectAsStateWithLifecycle(
        initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES
    )
    var fullTitlesQueue by remember(globalFullTitles) { mutableStateOf(globalFullTitles) }
    val effectiveQueue = if (queue.isNotEmpty()) queue else vmQueue
    val effectiveContextTitle = contextTitle ?: vmContextTitle
    val effectiveContextType = contextType ?: vmContextType

    val indexedQueue = remember(effectiveQueue) {
        effectiveQueue.mapIndexed { idx, itm ->
            if (itm.originalIndex == null) itm.copy(originalIndex = idx + 1) else itm
        }
    }
    var currentQueue by remember { mutableStateOf(indexedQueue) }
    LaunchedEffect(indexedQueue) {
        val currentIds = currentQueue.map { it.id }
        val newIds = indexedQueue.map { it.id }
        if (currentIds.sorted() != newIds.sorted() || (currentQueue.isEmpty() && indexedQueue.isNotEmpty())) {
            currentQueue = indexedQueue
        }
    }
    var isAutoplayEnabled by remember(autoplayNext) { mutableStateOf(autoplayNext) }
    var showQueueSheet by remember { mutableStateOf(false) }
    val hasQueueContext = currentQueue.isNotEmpty() || !effectiveContextTitle.isNullOrEmpty() || !effectiveContextType.isNullOrEmpty()

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex in currentQueue.indices && toIndex in currentQueue.indices && fromIndex != toIndex) {
            val updated = currentQueue.toMutableList()
            val item = updated.removeAt(fromIndex)
            updated.add(toIndex, item)
            currentQueue = updated
            onQueueReordered?.invoke(updated)
        }
    }

    val isPlaybackEnded = player?.playbackState == androidx.media3.common.Player.STATE_ENDED
    var hasTriggeredAutoplay by remember(state.videoId) { mutableStateOf(false) }

    LaunchedEffect(isPlaybackEnded, isAutoplayEnabled, currentQueue) {
        if (isPlaybackEnded && isAutoplayEnabled && !hasTriggeredAutoplay && currentQueue.isNotEmpty()) {
            val currentIndex = currentQueue.indexOfFirst { it.id == state.videoId }
            val nextIndex = if (currentIndex != -1 && currentIndex + 1 < currentQueue.size) {
                currentIndex + 1
            } else if (currentIndex == -1 && currentQueue.isNotEmpty()) {
                0
            } else {
                -1
            }
            if (nextIndex in currentQueue.indices) {
                hasTriggeredAutoplay = true
                val nextItem = currentQueue[nextIndex]
                if (onQueueItemClick != null) {
                    onQueueItemClick(nextItem)
                } else {
                    viewModel.initialize(nextItem.id, nextItem.streamIndex, nextItem.downloadId)
                }
            }
        }
    }

    var showResumeButton by rememberSaveable(state.videoId) { mutableStateOf(true) }
    var localPosition by remember { mutableStateOf<Float?>(null) }
    var isFullScreen by rememberSaveable { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var timeDisplayMode by rememberSaveable { mutableStateOf(0) } // 0 = Elapsed, 1 = Remaining, 2 = Both
    var isTitleExpanded by rememberSaveable { mutableStateOf(false) }

    var showLeftSeekOverlay by remember { mutableStateOf(false) }
    var showRightSeekOverlay by remember { mutableStateOf(false) }
    var leftSeekTrigger by remember { mutableStateOf(0) }
    var rightSeekTrigger by remember { mutableStateOf(0) }

    var prevIsPlaying by remember { mutableStateOf(state.isPlaying) }
    var showPlayPauseOverlay by remember { mutableStateOf<Boolean?>(null) }
    var overlayTrigger by remember { mutableStateOf(0) }

    LaunchedEffect(state.isPlaying) {
        if (state.isPlaying != prevIsPlaying) {
            showPlayPauseOverlay = state.isPlaying
            overlayTrigger++
            prevIsPlaying = state.isPlaying
        }
    }

    val activity = remember(context) { context.findActivity() }
    DisposableEffect(isFullScreen) {
        activity?.requestedOrientation = if (isFullScreen) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val window = activity?.window
        if (window != null) {
            val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            if (isFullScreen) {
                insetsController.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                insetsController.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                insetsController.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val win = activity?.window
            if (win != null) {
                val insetsController = androidx.core.view.WindowCompat.getInsetsController(win, win.decorView)
                insetsController.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(showControls, state.isPlaying) {
        if (showControls && state.isPlaying) {
            kotlinx.coroutines.delay(3000)
            showControls = false
        }
    }

    LaunchedEffect(videoId, streamIndex, downloadId) {
        viewModel.initialize(videoId, streamIndex, downloadId)
    }

    if (isFullScreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SiloColors.PlayerSurface)
        ) {
            if (state.isAudioOnly) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight(0.7f)
                            .aspectRatio(1f)
                            .clip(SiloShapes.Panel),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        PlayerThumbnailImage(
                            thumbnailUrl = state.thumbnailUrl,
                            contentDescription = state.title,
                            isNetworkAvailable = isNetworkAvailable,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            modifier = Modifier.padding(bottom = SiloSpacing.md),
                            shape = SiloShapes.Card,
                            color = SiloColors.PlayerSurface.copy(alpha = 0.8f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                            ) {
                                AudioEqualizerBars(isPlaying = state.isPlaying)
                                Text(
                                    text = if (state.isPlaying) "Playing audio" else "Audio paused",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SiloColors.TextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                        }
                    },
                    update = { playerView ->
                        playerView.player = player
                        playerView.keepScreenOn = state.isPlaying
                    },
                    onRelease = { playerView ->
                        playerView.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                val isLeftHalf = offset.x < size.width / 2f
                                if (isLeftHalf) {
                                    showLeftSeekOverlay = true
                                    leftSeekTrigger++
                                    viewModel.seekRelative(-10_000L)
                                } else {
                                    showRightSeekOverlay = true
                                    rightSeekTrigger++
                                    viewModel.seekRelative(10_000L)
                                }
                            },
                            onTap = {
                                showControls = !showControls
                            }
                        )
                    }
            )

            showPlayPauseOverlay?.let { playing ->
                var visible by remember(overlayTrigger) { mutableStateOf(true) }
                LaunchedEffect(overlayTrigger) {
                    kotlinx.coroutines.delay(500)
                    visible = false
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn() + scaleIn(initialScale = 0.5f),
                    exit = fadeOut() + scaleOut(targetScale = 0.5f),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = SiloColors.PlayerSurface.copy(alpha = 0.6f),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(if (playing) R.drawable.ic_mn_play else R.drawable.ic_mn_pause),
                                contentDescription = null,
                                tint = SiloColors.TextPrimary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }

            // Left Seek Overlay (Rewind 10s) - opposite side (CenterEnd), no backdrop
            if (showLeftSeekOverlay) {
                var visible by remember(leftSeekTrigger) { mutableStateOf(true) }
                LaunchedEffect(leftSeekTrigger) {
                    kotlinx.coroutines.delay(650)
                    visible = false
                    showLeftSeekOverlay = false
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .fillMaxWidth(0.4f)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_rewind10),
                                contentDescription = null,
                                tint = SiloColors.TextPrimary,
                                modifier = Modifier.size(SiloSizes.RowDefault)
                            )
                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                            Text(
                                text = "-10s",
                                color = SiloColors.TextPrimary,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabular()
                            )
                        }
                    }
                }
            }

            // Right Seek Overlay (Forward 10s) - opposite side (CenterStart), no backdrop
            if (showRightSeekOverlay) {
                var visible by remember(rightSeekTrigger) { mutableStateOf(true) }
                LaunchedEffect(rightSeekTrigger) {
                    kotlinx.coroutines.delay(650)
                    visible = false
                    showRightSeekOverlay = false
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .fillMaxWidth(0.4f)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_forward10),
                                contentDescription = null,
                                tint = SiloColors.TextPrimary,
                                modifier = Modifier.size(SiloSizes.RowDefault)
                            )
                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                            Text(
                                text = "+10s",
                                color = SiloColors.TextPrimary,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabular()
                            )
                        }
                    }
                }
            }

            if (state.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = SiloColors.TextPrimary
                )
            }

            if (showControls) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SiloColors.PlayerSurface.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(SiloSpacing.ScreenHorizontal),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                            IconButton(onClick = { isFullScreen = false }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_back), contentDescription = "Back", tint = SiloColors.TextPrimary)
                            }
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                            Text(
                                text = state.title,
                                color = SiloColors.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = if (isTitleExpanded) Int.MAX_VALUE else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable { isTitleExpanded = !isTitleExpanded }
                            )
                            val watchCount = state.watchCount
                            if (watchCount > 0) {
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_eye),
                                        contentDescription = null,
                                        tint = SiloColors.TextPrimary,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                    Text(
                                        text = "$watchCount",
                                        color = SiloColors.TextPrimary,
                                        style = MaterialTheme.typography.bodyMedium.tabular()
                                    )
                                }
                            }
                            val quality = state.videoQuality
                            val qualityText = if (!quality.isNullOrEmpty()) {
                                if (state.isLocal) "$quality • Local" else "$quality • Stream"
                            } else {
                                if (state.isLocal) "Local" else "Stream"
                            }
                            if (qualityText.isNotEmpty()) {
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Surface(
                                    color = SiloColors.TextPrimary.copy(alpha = 0.2f),
                                    shape = SiloShapes.Keycap
                                ) {
                                    Text(
                                        text = qualityText,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = SiloColors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { isFullScreen = false }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_fullscreen), contentDescription = "Exit Fullscreen", tint = SiloColors.TextPrimary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.85f),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.seekRelative(-30_000L) }) {
                            Icon(painter = painterResource(R.drawable.ic_mn_rewind30), contentDescription = "Rewind 30s", tint = SiloColors.TextPrimary, modifier = Modifier.size(36.dp))
                        }
                        IconButton(onClick = { viewModel.seekRelative(-5_000L) }) {
                            Icon(painter = painterResource(R.drawable.ic_mn_rewind5), contentDescription = "Rewind 5s", tint = SiloColors.TextPrimary, modifier = Modifier.size(36.dp))
                        }
                        val fsPrevIdx = currentQueue.indexOfFirst { it.id == state.videoId }
                        if (currentQueue.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val p = if (fsPrevIdx > 0) currentQueue.getOrNull(fsPrevIdx - 1) else null
                                    if (p != null) {
                                        if (onQueueItemClick != null) onQueueItemClick(p) else viewModel.initialize(p.id, p.streamIndex, p.downloadId)
                                    }
                                },
                                enabled = fsPrevIdx > 0
                            ) {
                                Icon(painter = painterResource(R.drawable.ic_mn_prev), contentDescription = "Previous Track", tint = SiloColors.TextPrimary, modifier = Modifier.size(36.dp))
                            }
                        }
                        IconButton(
                            onClick = { viewModel.togglePlayPause() },
                            enabled = !state.isBuffering,
                            modifier = Modifier.size(64.dp)
                        ) {
                            if (state.isBuffering) {
                                CircularProgressIndicator(
                                    color = SiloColors.TextPrimary,
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 3.dp
                                )
                            } else {
                                Icon(
                                    painter = painterResource(if (state.isPlaying) R.drawable.ic_mn_pause else R.drawable.ic_mn_play),
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = SiloColors.TextPrimary,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        val fsNextIdx = currentQueue.indexOfFirst { it.id == state.videoId }
                        if (currentQueue.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val n = currentQueue.getOrNull(fsNextIdx + 1)
                                    if (n != null) {
                                        if (onQueueItemClick != null) onQueueItemClick(n) else viewModel.initialize(n.id, n.streamIndex, n.downloadId)
                                    }
                                },
                                enabled = fsNextIdx != -1 && fsNextIdx + 1 < currentQueue.size
                            ) {
                                Icon(painter = painterResource(R.drawable.ic_mn_next), contentDescription = "Next Track", tint = SiloColors.TextPrimary, modifier = Modifier.size(36.dp))
                            }
                        }
                        IconButton(onClick = { viewModel.seekRelative(5_000L) }) {
                            Icon(painter = painterResource(R.drawable.ic_mn_forward5), contentDescription = "Forward 5s", tint = SiloColors.TextPrimary, modifier = Modifier.size(36.dp))
                        }
                        IconButton(onClick = { viewModel.seekRelative(30_000L) }) {
                            Icon(painter = painterResource(R.drawable.ic_mn_forward30), contentDescription = "Forward 30s", tint = SiloColors.TextPrimary, modifier = Modifier.size(36.dp))
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(SiloSpacing.ScreenHorizontal)
                    ) {
                        Slider(
                            value = localPosition ?: state.positionMs.toFloat(),
                            onValueChange = { localPosition = it },
                            onValueChangeFinished = {
                                localPosition?.let {
                                    viewModel.seekTo(it.toLong())
                                    localPosition = null
                                }
                            },
                            valueRange = 0f..maxOf(state.durationMs, 1L).toFloat(),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SiloSpacing.xs),
                            track = { sliderState ->
                                val fraction = if (state.durationMs > 0) (sliderState.value / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                                val bufferedFraction = if (state.durationMs > 0) (state.bufferedPositionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                                Canvas(Modifier.fillMaxWidth().height(SiloSpacing.lg)) {
                                    val trackH = 4.dp.toPx()
                                    val top = (size.height - trackH) / 2f
                                    val r = CornerRadius(2.dp.toPx())
                                    drawRoundRect(color = Color(0xFF54333C), topLeft = Offset(0f, top), size = Size(size.width, trackH), cornerRadius = r)
                                    drawRoundRect(color = Color.White.copy(alpha = 0.18f), topLeft = Offset(0f, top), size = Size(size.width * bufferedFraction, trackH), cornerRadius = r)
                                    drawRoundRect(color = SiloColors.YouTubeRed, topLeft = Offset(0f, top), size = Size(size.width * fraction, trackH), cornerRadius = r)
                                }
                            },
                            thumb = {
                                Box(
                                    modifier = Modifier.size(SiloIconSize.Small),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        Modifier
                                            .size(14.dp)
                                            .background(SiloColors.YouTubeRed, CircleShape)
                                            .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                                    )
                                }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = SiloColors.YouTubeRed,
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val currentPos = (localPosition ?: state.positionMs.toFloat()).toLong()
                            val displayTime = when (timeDisplayMode) {
                                1 -> {
                                    val remaining = state.durationMs - currentPos
                                    if (remaining <= 0) "-0s" else "-${formatDuration(remaining)}"
                                }
                                2 -> {
                                    val remaining = state.durationMs - currentPos
                                    val remStr = if (remaining <= 0) "-0s" else "-${formatDuration(remaining)}"
                                    "${formatDuration(currentPos)} / $remStr"
                                }
                                else -> formatDuration(currentPos)
                            }
                            Text(
                                text = displayTime,
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                color = SiloColors.TextPrimary,
                                modifier = Modifier.clickable { timeDisplayMode = (timeDisplayMode + 1) % 3 }
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatDuration(state.durationMs),
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = SiloColors.TextPrimary
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                IconButton(onClick = { isFullScreen = false }) {
                                    Icon(painter = painterResource(R.drawable.ic_mn_fullscreen), contentDescription = "Exit Fullscreen", tint = SiloColors.TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        val videoAspect = if (state.videoWidth > 0 && state.videoHeight > 0) state.videoWidth.toFloat() / state.videoHeight.toFloat() else 16f / 9f
        Scaffold(
            topBar = {
                SiloTopAppBar(
                    title = "",
                    onNavigateBack = onBack,
                    actions = {
                        val watchCount = state.watchCount
                        if (watchCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_eye),
                                    contentDescription = null,
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                                Text(
                                    text = "$watchCount",
                                    color = SiloColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall.tabular()
                                )
                            }
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                        }
                        val quality = state.videoQuality
                        if (!quality.isNullOrEmpty()) {
                            val qualityText = if (state.isLocal) "$quality • Local" else "$quality • Stream"
                            Surface(
                                color = SiloColors.Card,
                                shape = SiloShapes.Keycap
                            ) {
                                Text(
                                    text = qualityText,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = SiloColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                                )
                            }
                            Spacer(Modifier.width(SiloSpacing.xs))
                        }
                        IconButton(onClick = { isFullScreen = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_fullscreen),
                                contentDescription = "Fullscreen",
                                tint = SiloColors.TextPrimary
                            )
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Column(
                    modifier = if (videoAspect < 1f) {
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier.fillMaxSize()
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(videoAspect),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (state.isAudioOnly) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onTap = {
                                                viewModel.togglePlayPause()
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.65f)
                                        .aspectRatio(1f)
                                        .clip(SiloShapes.Panel),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    PlayerThumbnailImage(
                                        thumbnailUrl = state.thumbnailUrl,
                                        contentDescription = state.title,
                                        isNetworkAvailable = isNetworkAvailable,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        modifier = Modifier.padding(bottom = SiloSpacing.md),
                                        shape = SiloShapes.Card,
                                        color = SiloColors.PlayerSurface.copy(alpha = 0.8f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.xs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                                        ) {
                                            AudioEqualizerBars(isPlaying = state.isPlaying)
                                            Text(
                                                text = if (state.isPlaying) "Playing audio" else "Audio paused",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SiloColors.TextPrimary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                },
                                update = { playerView ->
                                    playerView.player = player
                                    playerView.keepScreenOn = state.isPlaying
                                },
                                onRelease = { playerView ->
                                    playerView.player = null
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onDoubleTap = { offset ->
                                                val isLeftHalf = offset.x < size.width / 2f
                                                if (isLeftHalf) {
                                                    showLeftSeekOverlay = true
                                                    leftSeekTrigger++
                                                    viewModel.seekRelative(-10_000L)
                                                } else {
                                                    showRightSeekOverlay = true
                                                    rightSeekTrigger++
                                                    viewModel.seekRelative(10_000L)
                                                }
                                            },
                                            onTap = {
                                                viewModel.togglePlayPause()
                                            }
                                        )
                                    }
                            )

                            showPlayPauseOverlay?.let { playing ->
                                var visible by remember(overlayTrigger) { mutableStateOf(true) }
                                LaunchedEffect(overlayTrigger) {
                                    kotlinx.coroutines.delay(500)
                                    visible = false
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = visible,
                                    enter = fadeIn() + scaleIn(initialScale = 0.5f),
                                    exit = fadeOut() + scaleOut(targetScale = 0.5f),
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    Surface(
                                        shape = androidx.compose.foundation.shape.CircleShape,
                                        color = SiloColors.PlayerSurface.copy(alpha = 0.6f),
                                        modifier = Modifier.size(72.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = painterResource(if (playing) R.drawable.ic_mn_play else R.drawable.ic_mn_pause),
                                                contentDescription = null,
                                                tint = SiloColors.TextPrimary,
                                                modifier = Modifier.size(40.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Left Seek Overlay (Rewind 10s) - opposite side (CenterEnd), no backdrop
                            if (showLeftSeekOverlay) {
                                var visible by remember(leftSeekTrigger) { mutableStateOf(true) }
                                LaunchedEffect(leftSeekTrigger) {
                                    kotlinx.coroutines.delay(650)
                                    visible = false
                                    showLeftSeekOverlay = false
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = visible,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .fillMaxWidth(0.4f)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_rewind10),
                                                contentDescription = null,
                                                tint = SiloColors.TextPrimary,
                                                modifier = Modifier.size(SiloSizes.RowDefault)
                                            )
                                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                                            Text(
                                                text = "-10s",
                                                color = SiloColors.TextPrimary,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabular()
                                            )
                                        }
                                    }
                                }
                            }

                            // Right Seek Overlay (Forward 10s) - opposite side (CenterStart), no backdrop
                            if (showRightSeekOverlay) {
                                var visible by remember(rightSeekTrigger) { mutableStateOf(true) }
                                LaunchedEffect(rightSeekTrigger) {
                                    kotlinx.coroutines.delay(650)
                                    visible = false
                                    showRightSeekOverlay = false
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = visible,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxHeight()
                                        .fillMaxWidth(0.4f)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_forward10),
                                                contentDescription = null,
                                                tint = SiloColors.TextPrimary,
                                                modifier = Modifier.size(SiloSizes.RowDefault)
                                            )
                                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                                            Text(
                                                text = "+10s",
                                                color = SiloColors.TextPrimary,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabular()
                                            )
                                        }
                                    }
                                }
                            }

                            if (state.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.xs)
                    ) {
                        // Meta block: Title, Channel
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = SiloSpacing.ItemGap)
                        ) {
                            Text(
                                text = state.title,
                                maxLines = Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .fillMaxWidth()
                            )
                            if (state.channelName.isNotEmpty()) {
                                Spacer(Modifier.height(SiloSpacing.xs))
                                Text(
                                    text = state.channelName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Slider(
                            value = localPosition ?: state.positionMs.toFloat(),
                            onValueChange = { localPosition = it },
                            onValueChangeFinished = {
                                localPosition?.let {
                                    viewModel.seekTo(it.toLong())
                                    localPosition = null
                                }
                            },
                            valueRange = 0f..maxOf(state.durationMs, 1L).toFloat(),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SiloSpacing.xs),
                            track = { sliderState ->
                                val fraction = if (state.durationMs > 0) (sliderState.value / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                                val bufferedFraction = if (state.durationMs > 0) (state.bufferedPositionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                                Canvas(Modifier.fillMaxWidth().height(SiloSpacing.lg)) {
                                    val trackH = 4.dp.toPx()
                                    val top = (size.height - trackH) / 2f
                                    val r = CornerRadius(2.dp.toPx())
                                    drawRoundRect(color = Color(0xFF54333C), topLeft = Offset(0f, top), size = Size(size.width, trackH), cornerRadius = r)
                                    drawRoundRect(color = Color.White.copy(alpha = 0.18f), topLeft = Offset(0f, top), size = Size(size.width * bufferedFraction, trackH), cornerRadius = r)
                                    drawRoundRect(color = SiloColors.YouTubeRed, topLeft = Offset(0f, top), size = Size(size.width * fraction, trackH), cornerRadius = r)
                                }
                            },
                            thumb = {
                                Box(
                                    modifier = Modifier.size(SiloIconSize.Small),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        Modifier
                                            .size(14.dp)
                                            .background(SiloColors.YouTubeRed, CircleShape)
                                            .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                                    )
                                }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = SiloColors.YouTubeRed,
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val currentPos = (localPosition ?: state.positionMs.toFloat()).toLong()
                            val displayTime = when (timeDisplayMode) {
                                1 -> {
                                    val remaining = state.durationMs - currentPos
                                    if (remaining <= 0) "-0s" else "-${formatDuration(remaining)}"
                                }
                                2 -> {
                                    val remaining = state.durationMs - currentPos
                                    val remStr = if (remaining <= 0) "-0s" else "-${formatDuration(remaining)}"
                                    "${formatDuration(currentPos)} / $remStr"
                                }
                                else -> formatDuration(currentPos)
                            }
                            Text(
                                text = displayTime,
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                modifier = Modifier.clickable { timeDisplayMode = (timeDisplayMode + 1) % 3 }
                            )
                            Text(
                                text = formatDuration(state.durationMs),
                                style = MaterialTheme.typography.bodyMedium.tabular()
                            )
                        }

                        Spacer(Modifier.height(SiloSpacing.xs))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.seekRelative(-30_000L) }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_rewind30), contentDescription = "Rewind 30s", tint = SiloColors.TextPrimary)
                            }
                            IconButton(onClick = { viewModel.seekRelative(-5_000L) }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_rewind5), contentDescription = "Rewind 5s", tint = SiloColors.TextPrimary)
                            }
                            val nfsPrevIdx = currentQueue.indexOfFirst { it.id == state.videoId }
                            if (currentQueue.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        val p = if (nfsPrevIdx > 0) currentQueue.getOrNull(nfsPrevIdx - 1) else null
                                        if (p != null) {
                                            if (onQueueItemClick != null) onQueueItemClick(p) else viewModel.initialize(p.id, p.streamIndex, p.downloadId)
                                        }
                                    },
                                    enabled = nfsPrevIdx > 0
                                ) {
                                    Icon(painter = painterResource(R.drawable.ic_mn_prev), contentDescription = "Previous Track", tint = SiloColors.TextPrimary)
                                }
                            }
                            IconButton(
                                onClick = { viewModel.togglePlayPause() },
                                enabled = !state.isBuffering,
                                modifier = Modifier.size(56.dp)
                            ) {
                                if (state.isBuffering) {
                                    CircularProgressIndicator(
                                        color = SiloColors.Accent,
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(if (state.isPlaying) R.drawable.ic_mn_pause else R.drawable.ic_mn_play),
                                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                                        tint = SiloColors.Accent,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            val nfsNextIdx = currentQueue.indexOfFirst { it.id == state.videoId }
                            if (currentQueue.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        val n = currentQueue.getOrNull(nfsNextIdx + 1)
                                        if (n != null) {
                                            if (onQueueItemClick != null) onQueueItemClick(n) else viewModel.initialize(n.id, n.streamIndex, n.downloadId)
                                        }
                                    },
                                    enabled = nfsNextIdx != -1 && nfsNextIdx + 1 < currentQueue.size
                                ) {
                                    Icon(painter = painterResource(R.drawable.ic_mn_next), contentDescription = "Next Track", tint = SiloColors.TextPrimary)
                                }
                            }
                            IconButton(onClick = { viewModel.seekRelative(5_000L) }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_forward5), contentDescription = "Forward 5s", tint = SiloColors.TextPrimary)
                            }
                            IconButton(onClick = { viewModel.seekRelative(30_000L) }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_forward30), contentDescription = "Forward 30s", tint = SiloColors.TextPrimary)
                            }
                        }

                        Spacer(Modifier.height(SiloSpacing.ItemGap))

                        // Segmented Options Row (Speed / Quality / Queue)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = SiloShapes.Card,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            border = BorderStroke(SiloSizes.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(SiloSizes.RowTouch),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Speed Selector
                                var showSpeedMenu by remember { mutableStateOf(false) }
                                val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .combinedClickable(
                                            onClick = {
                                                val nextSpeedIndex = (speeds.indexOf(state.currentSpeed) + 1) % speeds.size
                                                viewModel.setSpeed(speeds[nextSpeedIndex])
                                            },
                                            onLongClick = { showSpeedMenu = true }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_speed),
                                            contentDescription = "Playback Speed",
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Text(
                                            text = "${state.currentSpeed}x",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular()
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showSpeedMenu,
                                        onDismissRequest = { showSpeedMenu = false }
                                    ) {
                                        speeds.forEach { speed ->
                                            val isSelected = isSpeedSelected(state.currentSpeed, speed)
                                            DropdownMenuItem(
                                                modifier = if (isSelected) {
                                                    Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                                                } else {
                                                    Modifier
                                                },
                                                text = {
                                                    Text(
                                                        text = "${speed}x",
                                                        style = MaterialTheme.typography.bodyMedium.tabular(),
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    viewModel.setSpeed(speed)
                                                    showSpeedMenu = false
                                                }
                                            )
                                        }
                                    }
                                }

                                if (!state.isAudioOnly) {
                                    // Divider between Speed and Quality
                                    androidx.compose.material3.VerticalDivider(
                                        modifier = Modifier.height(SiloSizes.IconBox),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    )

                                    // Quality Selector
                                    var showQualityMenu by remember { mutableStateOf(false) }
                                    val videoStreams = remember(state.availableStreams) {
                                        val recommendedQualities = listOf("1080p", "720p", "480p", "360p", "240p", "144p")
                                        state.availableStreams
                                            .filter { it.format == "video" || it.format == "video_only" }
                                            .groupBy { stream ->
                                                recommendedQualities.firstOrNull { req -> stream.quality.startsWith(req) }
                                                    ?: stream.quality.takeWhile { it.isDigit() }.let { if (it.isEmpty()) "Unknown" else "${it}p" }
                                            }
                                            .mapNotNull { (resName, streams) ->
                                                if (resName == "Unknown") null else {
                                                    streams.maxByOrNull { (it.contentLength ?: 0L) + (if (it.format == "video") 1_000_000_000L else 0L) }
                                                }
                                            }
                                            .sortedByDescending { stream ->
                                                stream.quality.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
                                            }
                                    }
                                    val currentQualityRes = state.videoQuality?.takeWhile { it.isDigit() } ?: ""
                                    val currentIdxInVideo = videoStreams.indexOfFirst { it.quality.startsWith(currentQualityRes) }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .combinedClickable(
                                                enabled = videoStreams.isNotEmpty(),
                                                onClick = {
                                                    if (videoStreams.isNotEmpty()) {
                                                        var nextIdx = (currentIdxInVideo - 1 + videoStreams.size) % videoStreams.size
                                                        var attempts = 0
                                                        while (attempts < videoStreams.size) {
                                                            val candidateStream = videoStreams[nextIdx]
                                                            val candRes = candidateStream.quality.takeWhile { it.isDigit() }
                                                            val isCandDownloaded = state.completedDownloadQualities.any { it.takeWhile { c -> c.isDigit() } == candRes }
                                                            val isOnline = isNetworkAvailable && state.availableStreams.any { it.url.startsWith("http") }
                                                            if (isOnline || isCandDownloaded) {
                                                                val nextStreamIndex = state.availableStreams.indexOf(candidateStream)
                                                                if (nextStreamIndex != -1) {
                                                                    viewModel.changeStreamQuality(nextStreamIndex)
                                                                }
                                                                break
                                                            }
                                                            nextIdx = (nextIdx - 1 + videoStreams.size) % videoStreams.size
                                                            attempts++
                                                        }
                                                    }
                                                },
                                                onLongClick = { showQualityMenu = true }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_sliders),
                                                contentDescription = "Video Quality",
                                                tint = SiloColors.Accent,
                                                modifier = Modifier.size(SiloIconSize.Default)
                                            )
                                            Text(
                                                text = state.videoQuality ?: "Auto",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (videoStreams.isNotEmpty()) {
                                            DropdownMenu(
                                                expanded = showQualityMenu,
                                                onDismissRequest = { showQualityMenu = false }
                                            ) {
                                                videoStreams.forEach { streamSource ->
                                                    val streamRes = streamSource.quality.takeWhile { it.isDigit() }
                                                    val isDownloaded = state.completedDownloadQualities.any { it.takeWhile { c -> c.isDigit() } == streamRes }
                                                    val isSelected = remember(state.videoQuality, streamSource) {
                                                        val currentRes = state.videoQuality?.takeWhile { it.isDigit() } ?: ""
                                                        streamSource.quality.startsWith(currentRes)
                                                    }

                                                    val qualityLabel = if (!streamSource.codec.isNullOrEmpty()) {
                                                        "${streamSource.quality} (${streamSource.codec})"
                                                    } else {
                                                        streamSource.quality
                                                    }
                                                    DropdownMenuItem(
                                                        modifier = if (isSelected) {
                                                            Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                                                        } else {
                                                            Modifier
                                                        },
                                                        text = {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                                                            ) {
                                                                Text(
                                                                    text = qualityLabel,
                                                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                                )
                                                                if (isDownloaded) {
                                                                    Icon(
                                                                        painter = painterResource(R.drawable.ic_mn_check_circle),
                                                                        contentDescription = "Downloaded",
                                                                        tint = SiloColors.Success,
                                                                        modifier = Modifier.size(SiloIconSize.Small)
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        onClick = {
                                                            val targetIndex = state.availableStreams.indexOf(streamSource)
                                                            if (targetIndex != -1) {
                                                                viewModel.changeStreamQuality(targetIndex)
                                                            }
                                                            showQualityMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (hasQueueContext) {
                                    // Divider between Quality (or Speed) and Queue
                                    androidx.compose.material3.VerticalDivider(
                                        modifier = Modifier.height(SiloSizes.IconBox),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    )

                                    // Queue Selector
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .clickable { showQueueSheet = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_playlist),
                                                contentDescription = "Up Next queue",
                                                tint = SiloColors.TextSecondary,
                                                modifier = Modifier.size(SiloIconSize.Default)
                                            )
                                            Text(
                                                text = if (currentQueue.isNotEmpty()) "Queue (${currentQueue.size})" else "Queue",
                                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                                fontWeight = FontWeight.Normal,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                }

                // Floating Alerts Column
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(SiloSpacing.md)
                ) {
                    if (state.historyPositionMs > 5000L && state.historyPositionMs < state.durationMs - 10000L && showResumeButton) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = SiloSpacing.ItemGap),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.95f),
                            shape = SiloShapes.Chip,
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.ItemGap),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Last watched: ${formatDuration(state.historyPositionMs)}",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = SiloSpacing.xs)
                                ) {
                                    TextButton(onClick = {
                                        viewModel.seekTo(state.historyPositionMs)
                                        showResumeButton = false
                                        viewModel.clearHistoryPosition()
                                    }) {
                                        Text("Resume", color = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(SiloSpacing.xs))
                                    TextButton(onClick = {
                                        viewModel.forceSaveCurrentPosition()
                                        showResumeButton = false
                                    }) {
                                        Text("Update", color = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(SiloSpacing.xs))
                                    IconButton(onClick = {
                                        showResumeButton = false
                                        viewModel.clearHistoryPosition()
                                    }) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_close),
                                            contentDescription = "Dismiss",
                                            tint = SiloColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                state.error?.let { errorMsg ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SiloColors.PlayerSurface.copy(alpha = 0.7f))
                            .clickable { viewModel.resetError() },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(errorMsg, color = SiloColors.TextPrimary)
                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                            Button(onClick = { viewModel.retry() }) {
                                Text("Retry")
                            }
                            Spacer(Modifier.height(SiloSpacing.xs))
                            Text("Tap to dismiss", color = SiloColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SiloColors.Raised,
            contentColor = SiloColors.TextPrimary,
            scrimColor = SiloColors.Scrim,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = SiloSpacing.md, bottom = SiloSpacing.xs)
                        .width(SiloSpacing.section)
                        .height(SiloSpacing.xs)
                        .clip(CircleShape)
                        .background(SiloColors.Border)
                )
            },
            shape = SiloShapes.Sheet
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
                    .padding(bottom = SiloSpacing.SectionGap)
            ) {
                // Header: 'Up Next' + count + autoplay toggle inline
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_play),
                        contentDescription = null,
                        tint = SiloColors.Accent,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                    Text(
                        text = "Up Next",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${currentQueue.size}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = SiloColors.TextSecondary
                    )
                    Spacer(Modifier.width(SiloSpacing.md))
                    FullTitlesToggle(
                        checked = fullTitlesQueue,
                        onCheckedChange = { fullTitlesQueue = it }
                    )
                    Spacer(Modifier.width(SiloSpacing.md))
                    Text(
                        text = "Autoplay",
                        style = MaterialTheme.typography.labelSmall,
                        color = SiloColors.TextSecondary
                    )
                    Spacer(Modifier.width(SiloSpacing.xs))
                    SiloSwitch(
                        checked = isAutoplayEnabled,
                        onCheckedChange = {
                            isAutoplayEnabled = it
                            onAutoplayToggle?.invoke(it)
                        },
                        label = "Autoplay"
                    )
                }
                Spacer(Modifier.height(SiloSpacing.md))
                HorizontalDivider(color = SiloColors.Border, thickness = SiloSizes.Hairline)
                Spacer(Modifier.height(SiloSpacing.ItemGap))
                if (currentQueue.isEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nothing in the queue",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SiloColors.TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(
                            items = currentQueue,
                            key = { index, item -> "${item.id}_${item.originalIndex ?: index}" }
                        ) { idx, item ->
                            val isCurrent = item.id == state.videoId
                            val history = playbackHistory.find { it.videoId == item.id }
                            val progressFraction = if (isCurrent) {
                                if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                            } else {
                                val pos = history?.positionMillis ?: 0L
                                if (item.durationSeconds > 0 && pos > 0) {
                                    ((pos.toFloat() / 1000f) / item.durationSeconds.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                            }
                            PlayerQueueItemRow(
                                item = item,
                                index = idx,
                                totalCount = currentQueue.size,
                                isCurrent = isCurrent,
                                isNetworkAvailable = isNetworkAvailable,
                                playbackProgressFraction = progressFraction,
                                fullTitles = fullTitlesQueue,
                                onMoveUp = {
                                    if (idx > 0) {
                                        moveQueueItem(idx, idx - 1)
                                    }
                                },
                                onMoveDown = {
                                    if (idx < currentQueue.size - 1) {
                                        moveQueueItem(idx, idx + 1)
                                    }
                                },
                                onDragMove = { targetIdx -> moveQueueItem(idx, targetIdx) },
                                onClick = {
                                    if (onQueueItemClick != null) onQueueItemClick(item) else viewModel.initialize(
                                        item.id,
                                        item.streamIndex,
                                        item.downloadId
                                    )
                                },
                                onRemove = {
                                    currentQueue = currentQueue.toMutableList().also {
                                        val removed = it.removeAt(idx)
                                        onQueueReordered?.invoke(it)
                                        onRemoveFromQueue?.invoke(removed)
                                    }
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    return com.example.silo.ui.utils.UiUtils.formatDuration(ms / 1000)
}

@Composable
fun AudioEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "EqualizerTransition")

    val h1 by transition.animateFloat(
        initialValue = 4f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq1"
    )
    val h2 by transition.animateFloat(
        initialValue = 18f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, delayMillis = 100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq2"
    )
    val h3 by transition.animateFloat(
        initialValue = 8f,
        targetValue = 24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq3"
    )
    val h4 by transition.animateFloat(
        initialValue = 22f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = 150, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq4"
    )
    val h5 by transition.animateFloat(
        initialValue = 6f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, delayMillis = 50, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq5"
    )

    val heights = if (isPlaying) {
        listOf(h1, h2, h3, h4, h5)
    } else {
        listOf(6f, 12f, 16f, 10f, 6f)
    }

    Row(
        modifier = modifier.height(24.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { heightVal ->
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(heightVal.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(SiloColors.Accent)
            )
        }
    }
}

@Composable
fun WatchCountDisplay(
    count: Int,
    iconColor: Color = MaterialTheme.colorScheme.primary,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium
) {
    var previousCount by remember { mutableStateOf(count) }
    var scaleTrigger by remember { mutableStateOf(false) }

    LaunchedEffect(count) {
        if (count > previousCount) {
            scaleTrigger = true
            kotlinx.coroutines.delay(400)
            scaleTrigger = false
        }
        previousCount = count
    }

    val iconScale by animateFloatAsState(
        targetValue = if (scaleTrigger) 1.25f else 1.0f,
        animationSpec = tween(
            durationMillis = SiloMotion.DurationMedium,
            easing = SiloMotion.EaseOut
        ),
        label = "IconScale"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mn_eye),
            contentDescription = "Watch Count",
            tint = iconColor,
            modifier = Modifier
                .size(SiloIconSize.Action)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        Spacer(Modifier.width(SiloSpacing.InlineGap))

        AnimatedContent(
            targetState = count,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInVertically { height -> height } + fadeIn() togetherWith
                            slideOutVertically { height -> -height } + fadeOut())
                        .using(SizeTransform(clip = false))
                } else {
                    fadeIn() togetherWith fadeOut()
                }
            },
            label = "WatchCountAnimation"
        ) { targetCount ->
            Text(
                text = targetCount.toString(),
                color = textColor,
                style = style.copy(fontWeight = FontWeight.SemiBold).tabular()
            )
        }
    }
}

@Composable
fun PlayerQueueItemRow(
    item: PlayerQueueItem,
    index: Int,
    totalCount: Int,
    isCurrent: Boolean,
    isNetworkAvailable: Boolean = true,
    playbackProgressFraction: Float = 0f,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragMove: (targetIndex: Int) -> Unit,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    fullTitles: Boolean = LocalFullTitles.current,
    modifier: Modifier = Modifier
) {
    var isTitleExpanded by remember(fullTitles) { mutableStateOf(fullTitles) }
    var isDragging by remember { mutableStateOf(false) }
    var dragAccumulator by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val dragThresholdPx = remember(density) { with(density) { 52.dp.toPx() } }

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1.0f,
        animationSpec = tween(
            durationMillis = SiloMotion.DurationFast,
            easing = SiloMotion.EaseOut
        ),
        label = "dragScale"
    )

    val cardBgColor by animateColorAsState(
        targetValue = when {
            isDragging -> SiloColors.Raised
            isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        },
        animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
        label = "cardBgColor"
    )

    val cardBorderColor by animateColorAsState(
        targetValue = when {
            isDragging -> SiloColors.Accent.copy(alpha = 0.85f)
            isCurrent -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        },
        animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
        label = "cardBorderColor"
    )

    val cardElevation by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 0.dp,
        animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
        label = "cardElevation"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 2f else 0f)
            .graphicsLayer {
                scaleX = dragScale
                scaleY = dragScale
            }
            .clickable(onClick = onClick),
        shape = SiloShapes.Card,
        colors = CardDefaults.cardColors(
            containerColor = cardBgColor
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = cardElevation
        ),
        border = BorderStroke(
            width = if (isDragging || isCurrent) 1.5.dp else SiloSizes.Hairline,
            color = cardBorderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SiloSpacing.ItemGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Drag handle with draggable modifier
            Box(
                modifier = Modifier
                    .size(SiloSizes.RowCompact)
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { delta ->
                            dragAccumulator += delta
                            if (dragAccumulator > dragThresholdPx && index < totalCount - 1) {
                                onDragMove(index + 1)
                                dragAccumulator -= dragThresholdPx
                            } else if (dragAccumulator < -dragThresholdPx && index > 0) {
                                onDragMove(index - 1)
                                dragAccumulator += dragThresholdPx
                            }
                        },
                        onDragStarted = {
                            isDragging = true
                            dragAccumulator = 0f
                        },
                        onDragStopped = {
                            isDragging = false
                            dragAccumulator = 0f
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_grip),
                    contentDescription = "Reorder Drag Handle",
                    tint = if (isDragging) SiloColors.Accent else SiloColors.TextSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(SiloIconSize.Default)
                )
            }

            Spacer(Modifier.width(SiloSpacing.xs))

            // Thumbnail with "Now playing" label above it when current
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(72.dp)
            ) {
                if (isCurrent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs),
                        modifier = Modifier.padding(bottom = SiloSpacing.xxs)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_play),
                            contentDescription = null,
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                        Text(
                            text = "Now playing",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(SiloShapes.Keycap)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    PlayerThumbnailImage(
                        thumbnailUrl = item.thumbnailUrl,
                        contentDescription = item.title,
                        isNetworkAvailable = isNetworkAvailable,
                        spinnerSize = SiloIconSize.Action,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (item.durationSeconds > 0L) {
                        Surface(
                            color = SiloColors.PlayerSurface.copy(alpha = 0.75f),
                            shape = SiloShapes.Keycap,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(SiloSpacing.xxs)
                        ) {
                            Text(
                                text = UiUtils.formatDuration(item.durationSeconds),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = SiloColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                            )
                        }
                    }
                    // Playback progress bar (bottom edge of thumbnail)
                    if (playbackProgressFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .align(Alignment.BottomStart)
                                .background(SiloColors.ProgressTrack.copy(alpha = 0.3f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(playbackProgressFraction.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(SiloColors.YouTubeRed)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(SiloSpacing.md))

            // Title & Channel on Row 1, Channel & Controls on Row 2
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = SiloSpacing.xxs)
            ) {
                // Row 1: Full Title with persistent original index
                val itemNumber = item.originalIndex ?: (index + 1)
                Text(
                    text = if (item.title.isNotEmpty()) "$itemNumber. ${item.title}" else item.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                    ).tabular(),
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = if (isTitleExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { isTitleExpanded = !isTitleExpanded }
                )

                Spacer(Modifier.height(SiloSpacing.xs))

                // Row 2: Channel Name & Up / Down / Remove Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.channelName.isNotEmpty()) {
                        Text(
                            text = item.channelName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        Row(
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onMoveUp,
                                enabled = index > 0,
                                modifier = Modifier.size(SiloSizes.RowCompact)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_chevron_up),
                                    contentDescription = "Move Up",
                                    tint = if (index > 0) SiloColors.TextPrimary else SiloColors.TextSecondary.copy(alpha = 0.25f),
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                            IconButton(
                                onClick = onMoveDown,
                                enabled = index < totalCount - 1,
                                modifier = Modifier.size(SiloSizes.RowCompact)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_chevron_down),
                                    contentDescription = "Move Down",
                                    tint = if (index < totalCount - 1) SiloColors.TextPrimary else SiloColors.TextSecondary.copy(alpha = 0.25f),
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                            IconButton(
                                onClick = onRemove,
                                modifier = Modifier.size(SiloSizes.RowCompact)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_close),
                                    contentDescription = "Remove from Queue",
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Returns whether [optionSpeed] matches [currentSpeed] within floating-point tolerance. */
internal fun isSpeedSelected(currentSpeed: Float, optionSpeed: Float): Boolean =
    kotlin.math.abs(currentSpeed - optionSpeed) < 0.01f
