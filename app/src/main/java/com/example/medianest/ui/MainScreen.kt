package com.example.medianest.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.painterResource
import com.example.medianest.R
import com.example.medianest.ui.components.MediaNestBottomNavigation
import com.example.medianest.ui.theme.MediaNestColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.medianest.data.preferences.CollectionsPreferences
import com.example.medianest.data.preferences.ThemePreferences
import com.example.medianest.ui.components.LocalFullTitles
import com.example.medianest.ui.navigation.AppNavigation
import com.example.medianest.ui.navigation.BottomNavItem
import com.example.medianest.ui.navigation.NavigationRoutes
import com.example.medianest.ui.theme.MediaNestIconSize
import com.example.medianest.ui.theme.MediaNestMotion
import com.example.medianest.ui.theme.MediaNestShapes
import com.example.medianest.ui.theme.MediaNestSizes
import com.example.medianest.ui.theme.MediaNestSpacing
import com.example.medianest.ui.theme.MediaNestTheme
import com.example.medianest.ui.viewmodel.HomeViewModel
import com.example.medianest.ui.viewmodel.LibraryViewModel
import com.example.medianest.ui.viewmodel.PendingRestartConfirmation
import com.example.medianest.ui.screens.PlayerQueueItem
import com.example.medianest.ui.viewmodel.PlayerViewModel
import kotlin.math.roundToInt

private fun androidx.navigation.NavHostController.navigateToNotificationTab(targetRoute: String) {
    val targetGraph = graph.findNode(targetRoute) as? NavGraph
    val targetStartId = targetGraph?.findStartDestination()?.id
    val currentId = currentBackStackEntry?.destination?.id
    if (targetStartId != null && currentId != targetStartId) {
        navigate(targetRoute) {
            popUpTo(graph.id) {
                saveState = false
            }
            launchSingleTop = true
            restoreState = false
        }
    }
}

private fun androidx.navigation.NavHostController.popToTabRoot(tabRoute: String) {
    val tabGraph = graph.findNode(tabRoute) as? NavGraph ?: return
    val startDestId = tabGraph.findStartDestination().id
    if (currentBackStackEntry?.destination?.id != startDestId) {
        popBackStack(startDestId, inclusive = false)
    }
}

private fun android.content.Context.findActivity(): androidx.activity.ComponentActivity? {
    var context = this
    while (context is android.content.ContextWrapper) {
        if (context is androidx.activity.ComponentActivity) return context
        context = context.baseContext
    }
    return null
}

@Composable
fun MainScreen() {
    val rootContext = LocalContext.current
    val themePrefs = remember(rootContext) { ThemePreferences(rootContext.applicationContext) }
    val activeTheme by themePrefs.themeOption.collectAsStateWithLifecycle(initialValue = ThemePreferences.DEFAULT_THEME)

    MediaNestTheme(themeOption = activeTheme) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val context = LocalContext.current
        val collectionsPrefs = remember(context) { CollectionsPreferences(context.applicationContext) }
        val fullTitles by collectionsPrefs.fullTitles.collectAsStateWithLifecycle(initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES)
        val activity = context.findActivity() ?: error("Activity not found")
        val playerViewModel: PlayerViewModel = hiltViewModel(activity)
        val homeViewModel: HomeViewModel = hiltViewModel(activity)
        val libraryViewModel: LibraryViewModel = hiltViewModel(activity)
        val playerUiState by playerViewModel.uiState.collectAsStateWithLifecycle()

        var homeReselectCount by remember { mutableIntStateOf(0) }
        var collectionsReselectCount by remember { mutableIntStateOf(0) }
        var downloadsReselectCount by remember { mutableIntStateOf(0) }
        var settingsReselectCount by remember { mutableIntStateOf(0) }

        val pendingRestart by PendingRestartConfirmation.pendingRestart.collectAsStateWithLifecycle()
        val pendingNavigateToDownloads by PendingRestartConfirmation.navigateToDownloads.collectAsStateWithLifecycle()
        val pendingNavigateToUpdates by PendingRestartConfirmation.navigateToUpdates.collectAsStateWithLifecycle()
        val pendingNavigateToSettings by PendingRestartConfirmation.navigateToSettings.collectAsStateWithLifecycle()
        val pendingNavigateToCollections by PendingRestartConfirmation.navigateToCollections.collectAsStateWithLifecycle()
        val pendingNavigateToHome by PendingRestartConfirmation.navigateToHome.collectAsStateWithLifecycle()

        LaunchedEffect(pendingRestart) {
            if (pendingRestart != null) {
                navController.navigateToNotificationTab(BottomNavItem.Downloads.route)
            }
        }
        LaunchedEffect(pendingNavigateToDownloads) {
            if (pendingNavigateToDownloads) {
                navController.navigateToNotificationTab(BottomNavItem.Downloads.route)
                PendingRestartConfirmation.consumeNavigateToDownloads()
            }
        }
        LaunchedEffect(pendingNavigateToUpdates) {
            if (pendingNavigateToUpdates) {
                navController.navigateToNotificationTab(BottomNavItem.Settings.route)
                PendingRestartConfirmation.consumeNavigateToUpdates()
            }
        }
        LaunchedEffect(pendingNavigateToSettings) {
            if (pendingNavigateToSettings) {
                navController.navigateToNotificationTab(BottomNavItem.Settings.route)
                PendingRestartConfirmation.consumeNavigateToSettings()
            }
        }
        LaunchedEffect(pendingNavigateToCollections) {
            if (pendingNavigateToCollections) {
                navController.navigateToNotificationTab(BottomNavItem.Collections.route)
                PendingRestartConfirmation.consumeNavigateToCollections()
            }
        }
        LaunchedEffect(pendingNavigateToHome) {
            if (pendingNavigateToHome) {
                navController.navigateToNotificationTab(BottomNavItem.Home.route)
                PendingRestartConfirmation.consumeNavigateToHome()
            }
        }

        val showBottomBar = navBackStackEntry?.destination?.route?.let { route ->
            route != NavigationRoutes.PLAYER_ONLINE && route != NavigationRoutes.PLAYER_OFFLINE
        } ?: true

        val currentRoute = navBackStackEntry?.destination?.route
        val showMiniPlayer = playerUiState.videoId != null &&
                currentRoute != NavigationRoutes.PLAYER_ONLINE &&
                currentRoute != NavigationRoutes.PLAYER_OFFLINE

        CompositionLocalProvider(
            LocalFullTitles provides fullTitles
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val maxHeightPx = with(density) { maxHeight.toPx() }

            var offsetX by remember { mutableStateOf(0f) }
            var offsetY by remember { mutableStateOf(0f) }

            LaunchedEffect(playerUiState.videoId) {
                offsetX = 0f
                offsetY = 0f
            }

            Scaffold { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AppNavigation(
                        navController = navController,
                        modifier = Modifier.fillMaxSize(),
                        homeReselectCount = homeReselectCount,
                        collectionsReselectCount = collectionsReselectCount,
                        downloadsReselectCount = downloadsReselectCount,
                        settingsReselectCount = settingsReselectCount
                    )

                    AnimatedVisibility(
                        visible = showBottomBar,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        MediaNestBottomNavigation(
                            currentRoute = currentDestination?.route,
                            currentDestination = currentDestination,
                            onNavigate = { route ->
                                navController.navigate(route) {
                                    popUpTo(navController.graph.id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onReselect = { route ->
                                navController.popToTabRoot(route)
                                when (route) {
                                    BottomNavItem.Home.route -> {
                                        homeViewModel.resetToRoot()
                                        homeReselectCount++
                                    }
                                    BottomNavItem.Collections.route -> {
                                        libraryViewModel.resetToRoot()
                                        collectionsReselectCount++
                                    }
                                    BottomNavItem.Downloads.route -> {
                                        downloadsReselectCount++
                                    }
                                    BottomNavItem.Settings.route -> {
                                        settingsReselectCount++
                                    }
                                }
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showMiniPlayer,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
            ) {
                var miniPlayerWidth by remember { mutableStateOf(0) }
                var miniPlayerHeight by remember { mutableStateOf(0) }
                val bottomPadding = if (showBottomBar) 88.dp else MediaNestSpacing.lg

                MiniPlayer(
                    title = playerUiState.title,
                    channelName = playerUiState.channelName,
                    thumbnailUrl = playerUiState.thumbnailUrl,
                    isPlaying = playerUiState.isPlaying,
                    isBuffering = playerUiState.isBuffering && !playerUiState.isLocal,
                    positionMs = playerUiState.positionMs,
                    durationMs = playerUiState.durationMs,
                    bufferedPositionMs = playerUiState.bufferedPositionMs,
                    onTogglePlay = { playerViewModel.togglePlayPause() },
                    onClose = { playerViewModel.stopPlayback() },
                    onClick = {
                        val route = if (playerUiState.isLocal) {
                            "downloads/player/${playerUiState.videoId}?downloadId=${playerUiState.downloadId ?: -1L}"
                        } else {
                            "player/${playerUiState.videoId}?streamIndex=${playerUiState.streamIndex}"
                        }
                        navController.navigate(route)
                    },
                    modifier = Modifier
                        .padding(bottom = bottomPadding, start = MediaNestSpacing.lg, end = MediaNestSpacing.lg)
                        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                        .onGloballyPositioned { coordinates ->
                            miniPlayerWidth = coordinates.size.width
                            miniPlayerHeight = coordinates.size.height
                        }
                        .pointerInput(playerUiState.videoId) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                offsetX += dragAmount.x
                                offsetY += dragAmount.y

                                val defaultX = (maxWidthPx - miniPlayerWidth) / 2f
                                val bottomPaddingPx = with(density) { bottomPadding.toPx() }
                                val defaultY = maxHeightPx - miniPlayerHeight - bottomPaddingPx

                                offsetX = offsetX.coerceIn(-defaultX, maxWidthPx - miniPlayerWidth - defaultX)
                                offsetY = offsetY.coerceIn(-defaultY, maxHeightPx - miniPlayerHeight - defaultY)
                            }
                        }
                )
            }
        }
    }
}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniPlayer(
    title: String,
    channelName: String,
    thumbnailUrl: String?,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    positionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    onTogglePlay: () -> Unit,
    onClose: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context.findActivity() ?: return
    val playerViewModel: PlayerViewModel = hiltViewModel(activity)
    val queue by playerViewModel.queue.collectAsStateWithLifecycle()
    val currentVideoId = playerViewModel.uiState.collectAsStateWithLifecycle().value.videoId
    val q = queue
    val idx = q.indexOfFirst { it.id == currentVideoId }
    val canPrev = idx > 0
    val canNext = idx != -1 && idx + 1 < q.size

    val cardShape = MediaNestShapes.Hero

    Card(
        modifier = modifier
            .widthIn(max = 500.dp)
            .fillMaxWidth()
            .clickable { onClick() },
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MediaNestColors.Raised,
            contentColor = MediaNestColors.TextPrimary
        ),
        border = null,
        elevation = CardDefaults.cardElevation(defaultElevation = MediaNestSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MediaNestColors.Raised,
                            MediaNestColors.Card
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = MediaNestSpacing.md, top = MediaNestSpacing.sm, end = MediaNestSpacing.sm, bottom = MediaNestSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    placeholder = ColorPainter(MediaNestColors.ThumbnailPlaceholder),
                    error = ColorPainter(MediaNestColors.ThumbnailPlaceholder),
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(MediaNestSpacing.xs, MediaNestShapes.Chip, clip = false)
                        .clip(MediaNestShapes.Chip),
                    contentScale = ContentScale.Crop
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = MediaNestSpacing.md, end = MediaNestSpacing.xxs),
                    verticalArrangement = Arrangement.Center
                ) {
                    // Row 1: Video Title (Full width across the card)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MediaNestColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(MediaNestSpacing.xs))

                    // Row 2: Channel Name & Media Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (channelName.isNotEmpty()) {
                            Text(
                                text = channelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MediaNestColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(end = MediaNestSpacing.sm)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xxs, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                                IconButton(
                                    onClick = onTogglePlay,
                                    enabled = !isBuffering,
                                    modifier = Modifier.size(MediaNestSizes.RowCompact)
                                ) {
                                    if (isBuffering) {
                                        CircularProgressIndicator(
                                            color = MediaNestColors.Accent,
                                            modifier = Modifier.size(MediaNestIconSize.Small),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(if (isPlaying) R.drawable.ic_mn_pause else R.drawable.ic_mn_play),
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = MediaNestColors.Accent,
                                            modifier = Modifier.size(MediaNestIconSize.Default)
                                        )
                                    }
                                }

                                if (q.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val p = q.getOrNull(idx - 1)
                                            if (p != null) playerViewModel.initialize(p.id, p.streamIndex, p.downloadId)
                                        },
                                        enabled = canPrev,
                                        modifier = Modifier.size(MediaNestSizes.RowCompact)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_prev),
                                            contentDescription = "Previous",
                                            tint = if (canPrev) MediaNestColors.TextPrimary else MediaNestColors.TextSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(MediaNestIconSize.Small)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val n = q.getOrNull(idx + 1)
                                            if (n != null) playerViewModel.initialize(n.id, n.streamIndex, n.downloadId)
                                        },
                                        enabled = canNext,
                                        modifier = Modifier.size(MediaNestSizes.RowCompact)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_next),
                                            contentDescription = "Next",
                                            tint = if (canNext) MediaNestColors.TextPrimary else MediaNestColors.TextSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(MediaNestIconSize.Small)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier.size(MediaNestSizes.RowCompact)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_close),
                                        contentDescription = "Close",
                                        tint = MediaNestColors.TextSecondary,
                                        modifier = Modifier.size(MediaNestIconSize.Small)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val progress = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f
            val bufferProgress = if (durationMs > 0) bufferedPositionMs.toFloat() / durationMs.toFloat() else 0f

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(MediaNestSpacing.xxs)
            ) {
                LinearProgressIndicator(
                    progress = { bufferProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize(),
                    color = MediaNestColors.ProgressTrack,
                    trackColor = MediaNestColors.ProgressTrack.copy(alpha = 0.5f),
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize(),
                    color = MediaNestColors.YouTubeRed,
                    trackColor = Color.Transparent,
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
            }
        }
    }
}
