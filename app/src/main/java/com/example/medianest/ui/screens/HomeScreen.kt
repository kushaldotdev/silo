package com.example.medianest.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import com.example.medianest.ui.components.FullWidthBanner
import com.example.medianest.ui.components.MediaNestButton
import com.example.medianest.ui.components.MediaNestButtonSize
import com.example.medianest.ui.components.MediaNestButtonVariant
import com.example.medianest.ui.components.MediaNestSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.example.medianest.R
import com.example.medianest.data.local.entity.DownloadEntity
import com.example.medianest.data.local.entity.DownloadStatus
import com.example.medianest.data.local.entity.FolderEntity
import com.example.medianest.data.local.entity.HistoryEntity
import com.example.medianest.data.local.entity.LinkHistoryEntity
import com.example.medianest.data.local.entity.VideoEntity
import com.example.medianest.data.model.ExtractedPlaylistInfo
import com.example.medianest.data.model.ExtractedVideoInfo
import com.example.medianest.data.model.StreamSource
import com.example.medianest.data.preferences.CollectionsPreferences
import com.example.medianest.ui.viewmodel.ViewMode
import com.example.medianest.ui.components.ChannelOrPlaylistAvatar
import com.example.medianest.ui.components.EndOfListIndicator
import com.example.medianest.ui.components.FullTitlesToggle
import com.example.medianest.ui.components.LoadingState
import com.example.medianest.ui.components.LocalFullTitles
import com.example.medianest.ui.components.MediaNestSnackbarHost
import com.example.medianest.ui.components.MediaNestTopAppBar
import com.example.medianest.ui.components.NotificationBellAction
import com.example.medianest.ui.components.QuickDownloadMenu
import com.example.medianest.ui.components.UnifiedVideoCard
import com.example.medianest.ui.components.UnifiedVideoRow
import com.example.medianest.ui.components.VideoCardConfig
import com.example.medianest.ui.components.WatchCountDialog
import com.example.medianest.ui.theme.MediaNestColors
import com.example.medianest.ui.theme.MediaNestIconSize
import com.example.medianest.ui.theme.MediaNestMotion
import com.example.medianest.ui.theme.MediaNestShapes
import com.example.medianest.ui.theme.MediaNestSizes
import com.example.medianest.ui.theme.MediaNestSpacing
import com.example.medianest.ui.theme.tabular
import com.example.medianest.ui.utils.UiUtils
import com.example.medianest.ui.viewmodel.HomeUiState
import com.example.medianest.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(LocalContext.current as ComponentActivity),
    reselectCount: Int = 0,
    onVideoSelected: (String) -> Unit = {},
    onSubscribe: (sourceType: String, sourceId: String, name: String, thumbnailUrl: String?) -> Unit = { _, _, _, _ -> },
    onNavigateToNotifications: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val linkHistory by viewModel.linkHistory.collectAsStateWithLifecycle()
    val linkHistoryLimit by viewModel.linkHistoryLimit.collectAsStateWithLifecycle()
    val defaultResolution by viewModel.defaultResolution.collectAsStateWithLifecycle()
    val showShorts by viewModel.showShorts.collectAsStateWithLifecycle()
    val favoriteVideoIds by viewModel.favoriteVideoIds.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val videoFolderMap by viewModel.videoFolderMap.collectAsStateWithLifecycle()
    val allDownloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val fetchingStreamsFor by viewModel.fetchingStreamsFor.collectAsStateWithLifecycle()
    val fetchedStreams by viewModel.fetchedStreams.collectAsStateWithLifecycle()
    val playbackHistory by viewModel.playbackHistory.collectAsStateWithLifecycle()
    val watchCounts by viewModel.watchCounts.collectAsStateWithLifecycle()
    val continueWatchingVideos by viewModel.continueWatchingVideos.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()

    val showBulkQualityDialog by viewModel.showBulkQualityDialog.collectAsStateWithLifecycle()

    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    var selectedFormatFilter by remember { mutableStateOf("All") } // "All", "Videos", "Audio"
    var expandedDownloadVideoId by remember { mutableStateOf<String?>(null) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val copyUrlWithFeedback: (String) -> Unit = { url ->
        val copied = UiUtils.copyLink(context, url)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(if (copied) "Link copied to clipboard" else "Failed to copy link")
        }
    }
    val collectionsPreferences = remember(context) { CollectionsPreferences(context.applicationContext) }
    val globalFullTitles by collectionsPreferences.fullTitles.collectAsStateWithLifecycle(
        initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES
    )
    var fullTitlesHome by remember(globalFullTitles) { mutableStateOf(globalFullTitles) }

    // Bottom sheet & dialog states
    var activeVideoForSheet by remember { mutableStateOf<ExtractedVideoInfo?>(null) }
    var showActionSheet by remember { mutableStateOf(false) }
    var showQuickDownloadSheet by remember { mutableStateOf(false) }
    var showMoveToFolderSheet by remember { mutableStateOf(false) }

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var historyItemToDelete by remember { mutableStateOf<LinkHistoryEntity?>(null) }

    var showWatchCountDialog by remember { mutableStateOf(false) }
    var watchCountTargetVideoId by remember { mutableStateOf<String?>(null) }
    var watchCountTargetTitle by remember { mutableStateOf("") }
    var watchCountTargetInitialCount by remember { mutableStateOf(0) }

    val listState = rememberLazyListState()
    var lastHandledReselectCount by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(reselectCount) {
        if (reselectCount > lastHandledReselectCount) {
            lastHandledReselectCount = reselectCount
            keyboardController?.hide()
            focusManager.clearFocus()
            expandedDownloadVideoId = null
            showActionSheet = false
            showQuickDownloadSheet = false
            showMoveToFolderSheet = false
            activeVideoForSheet = null
            showClearHistoryDialog = false
            historyItemToDelete = null
            showWatchCountDialog = false
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.animateScrollToItem(0)
            }
        }
    }

    val shouldLoadMore = remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisibleItem >= totalItems - 5 && totalItems > 0
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value) {
            when (uiState) {
                is HomeUiState.ChannelResult -> viewModel.loadNextPage()
                is HomeUiState.PlaylistResult -> viewModel.loadNextPage()
                else -> {
                    if (!linkHistory.isNullOrEmpty()) {
                        viewModel.loadMoreLinkHistory()
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            HomeTopBar(
                viewMode = viewMode,
                onToggleViewMode = { viewModel.toggleViewMode() },
                onNotificationsClick = onNavigateToNotifications
            )
        },
        containerColor = MediaNestColors.Background,
        contentColor = MediaNestColors.TextPrimary,
        snackbarHost = { MediaNestSnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        val currentHistory = linkHistory
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = MediaNestSpacing.ListBottomClearance)
        ) {
            // 1. Hero URL Extraction Panel (pinned at top so it never jumps on extraction)
            item {
                HeroExtractionPanel(
                    urlValue = urlInput,
                    onUrlChange = { viewModel.setUrlInput(it) },
                    onExtractClick = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        viewModel.onUrlSubmitted(urlInput.trim())
                    },
                    isLoading = uiState is HomeUiState.Loading,
                    modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap),
                    fullTitles = fullTitlesHome,
                    onFullTitlesChange = { fullTitlesHome = it },
                    showClear = urlInput.isNotEmpty() || uiState !is HomeUiState.Idle,
                    onClearAll = {
                        viewModel.setUrlInput("")
                        viewModel.resetState()
                    }
                )
            }

            // 2. Format filter pills (also stationary across Idle / Loading / Error / Results)
            item {
                Box(modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap)) {
                    FormatFilterPills(
                        selectedFilter = selectedFormatFilter,
                        onFilterSelected = { selectedFormatFilter = it }
                    )
                }
            }

            // 3. Continue Watching (Idle only) or Extraction Results / Loading / Error
            when (val state = uiState) {
                is HomeUiState.Idle -> {
                    val currentContinueWatching = continueWatchingVideos
                    if (!currentContinueWatching.isNullOrEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = MediaNestSpacing.xs)
                            ) {
                                SectionHeader(
                                    title = "Continue watching",
                                    modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.xs)
                                )
                                Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = MediaNestSpacing.ScreenHorizontal)
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
                                ) {
                                    currentContinueWatching.forEach { (vEntity, hEntity) ->
                                        key(vEntity.id) {
                                            val totalSec = vEntity.durationSeconds
                                            val posSec = hEntity.positionMillis / 1000L
                                            val progressFraction = if (totalSec > 0) (posSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f) else 0f
                                            val isAudio = vEntity.mediaType.equals("AUDIO", ignoreCase = true)

                                            ContinueWatchingCard(
                                                video = vEntity,
                                                history = hEntity,
                                                isAudio = isAudio,
                                                progressFraction = progressFraction,
                                                posSec = posSec,
                                                onClick = { onVideoSelected(vEntity.id) },
                                                modifier = Modifier.fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is HomeUiState.Loading -> {
                    item {
                        ExtractionLoadingView(modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap))
                    }
                }

                is HomeUiState.Error -> {
                    item {
                        Surface(
                            shape = MediaNestShapes.Hero,
                            color = MediaNestColors.Raised,
                            border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Destructive.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap)
                        ) {
                            Row(
                                modifier = Modifier.padding(MediaNestSpacing.CardPadding),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_warning),
                                    contentDescription = "Error",
                                    tint = MediaNestColors.Destructive,
                                    modifier = Modifier.size(MediaNestIconSize.Nav)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Extraction error",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = MediaNestColors.TextPrimary
                                        )
                                    )
                                    Spacer(Modifier.height(MediaNestSpacing.xs))
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall.copy(color = MediaNestColors.TextSecondary)
                                    )
                                }
                                TextButton(onClick = { viewModel.resetState() }) {
                                    Text("Dismiss", color = MediaNestColors.Accent)
                                }
                            }
                        }
                    }
                }

                is HomeUiState.Success -> {
                    viewModel.cacheResult(state.video)
                    item {
                        val history = playbackHistory.find { it.videoId == state.video.videoId }
                        val positionMillis = history?.positionMillis ?: 0L
                        val progressFraction = if (state.video.durationSeconds > 0 && positionMillis > 0) {
                            ((positionMillis.toFloat() / 1000f) / state.video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val isFavorite = favoriteVideoIds.contains(state.video.videoId)
                        val isDownloaded = allDownloads.any { it.videoId == state.video.videoId && it.status == DownloadStatus.COMPLETED }

                        Column(modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap)) {
                            SectionHeader(
                                title = "Extracted Video",
                                actionText = "Play Video",
                                onActionClick = { onVideoSelected(state.video.videoId) }
                            )
                            Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                            if (viewMode == ViewMode.GRID) {
                                UnifiedVideoCard(
                                    title = state.video.title,
                                    serialNumber = 1,
                                    channelName = state.video.channelName,
                                    thumbnailUrl = state.video.thumbnailUrl,
                                    durationSeconds = state.video.durationSeconds,
                                    uploadDate = state.video.uploadDate,
                                    isFavorite = isFavorite,
                                    isDownloaded = isDownloaded,
                                    playbackProgressFraction = progressFraction,
                                    watchCount = watchCounts[state.video.videoId] ?: 0,
                                    folders = videoFolderMap[state.video.videoId] ?: emptyList(),
                                    mediaType = "VIDEO",
                                    config = VideoCardConfig(
                                        showFavoriteButton = true,
                                        showMoveToFolderButton = true,
                                        showDownloadButton = true,
                                        showFolderBadges = true,
                                        showPlaybackProgress = true,
                                        showDownloadedBadge = true,
                                        showMarkWatchedButton = true,
                                        showMediaTypeBadge = true,
                                        fullTitles = fullTitlesHome
                                    ),
                                    onClick = { onVideoSelected(state.video.videoId) },
                                    onFavoriteToggle = {
                                        viewModel.toggleFavorite(state.video, !isFavorite)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(if (!isFavorite) "Added to favorites" else "Removed from favorites")
                                        }
                                    },
                                    onMoveToFolder = {
                                        activeVideoForSheet = state.video
                                        showMoveToFolderSheet = true
                                    },
                                    onDownloadClick = {
                                        expandedDownloadVideoId = state.video.videoId
                                        viewModel.fetchStreamsFor(state.video.videoId)
                                    },
                                    onMarkWatched = {
                                        val currentCount = watchCounts[state.video.videoId] ?: 0
                                        watchCountTargetVideoId = state.video.videoId
                                        watchCountTargetTitle = state.video.title
                                        watchCountTargetInitialCount = currentCount
                                        showWatchCountDialog = true
                                    },
                                    onCopyLink = {
                                        copyUrlWithFeedback(UiUtils.videoUrl(state.video.videoId))
                                    },
                                    downloadMenuContent = {
                                        QuickDownloadMenu(
                                            isExpanded = expandedDownloadVideoId == state.video.videoId,
                                            onDismiss = { expandedDownloadVideoId = null },
                                            isFetching = fetchingStreamsFor == state.video.videoId,
                                            fetchedStreams = fetchedStreams,
                                            allDownloads = allDownloads,
                                            videoId = state.video.videoId,
                                            onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                            onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                            onExtractAudio = { entity -> viewModel.extractAudio(entity) }
                                        )
                                    }
                                )
                            } else {
                                UnifiedVideoRow(
                                    title = state.video.title,
                                    serialNumber = 1,
                                    channelName = state.video.channelName,
                                    thumbnailUrl = state.video.thumbnailUrl,
                                    durationSeconds = state.video.durationSeconds,
                                    uploadDate = state.video.uploadDate,
                                    isFavorite = isFavorite,
                                    isDownloaded = isDownloaded,
                                    playbackProgressFraction = progressFraction,
                                    watchCount = watchCounts[state.video.videoId] ?: 0,
                                    folders = videoFolderMap[state.video.videoId] ?: emptyList(),
                                    mediaType = "VIDEO",
                                    config = VideoCardConfig(
                                        showFavoriteButton = true,
                                        showMoveToFolderButton = true,
                                        showDownloadButton = true,
                                        showFolderBadges = true,
                                        showPlaybackProgress = true,
                                        showDownloadedBadge = true,
                                        showMarkWatchedButton = true,
                                        showMediaTypeBadge = true,
                                        fullTitles = fullTitlesHome
                                    ),
                                    onClick = { onVideoSelected(state.video.videoId) },
                                    onFavoriteToggle = {
                                        viewModel.toggleFavorite(state.video, !isFavorite)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(if (!isFavorite) "Added to favorites" else "Removed from favorites")
                                        }
                                    },
                                    onMoveToFolder = {
                                        activeVideoForSheet = state.video
                                        showMoveToFolderSheet = true
                                    },
                                    onDownloadClick = {
                                        expandedDownloadVideoId = state.video.videoId
                                        viewModel.fetchStreamsFor(state.video.videoId)
                                    },
                                    onMarkWatched = {
                                        val currentCount = watchCounts[state.video.videoId] ?: 0
                                        watchCountTargetVideoId = state.video.videoId
                                        watchCountTargetTitle = state.video.title
                                        watchCountTargetInitialCount = currentCount
                                        showWatchCountDialog = true
                                    },
                                    onCopyLink = {
                                        copyUrlWithFeedback(UiUtils.videoUrl(state.video.videoId))
                                    },
                                    downloadMenuContent = {
                                        QuickDownloadMenu(
                                            isExpanded = expandedDownloadVideoId == state.video.videoId,
                                            onDismiss = { expandedDownloadVideoId = null },
                                            isFetching = fetchingStreamsFor == state.video.videoId,
                                            fetchedStreams = fetchedStreams,
                                            allDownloads = allDownloads,
                                            videoId = state.video.videoId,
                                            onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                            onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                            onExtractAudio = { entity -> viewModel.extractAudio(entity) }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                is HomeUiState.PlaylistResult -> {
                    item {
                        val isSaved = subscriptions.any { it.sourceId == state.playlist.playlistId }
                        PlaylistResultHeader(
                            playlist = state.playlist,
                            isSaved = isSaved,
                            showShorts = showShorts,
                            hasMore = state.hasMore,
                            onToggleSave = {
                                if (isSaved) {
                                    viewModel.unsubscribe(state.playlist.playlistId)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Removed from Playlist") }
                                } else {
                                    viewModel.subscribe("playlist", state.playlist.playlistId, state.playlist.name, state.playlist.thumbnailUrl)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Added to Playlist") }
                                }
                            },
                            onDownloadAll = { viewModel.setBulkQualityDialogVisible(true) },
                            onToggleShorts = { viewModel.toggleShorts(it) },
                            onCopyLink = {
                                copyUrlWithFeedback(UiUtils.playlistUrl(state.playlist.playlistId))
                            },
                            modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap)
                        )
                    }

                    val baseVideos = if (showShorts) state.playlist.videos else state.playlist.videos.filter { !it.isShort }
                    val filteredVideos = when (selectedFormatFilter) {
                        "Videos" -> baseVideos
                        "Audio" -> emptyList()
                        else -> baseVideos
                    }

                    if (viewMode == ViewMode.GRID) {
                        val chunkedVideos = filteredVideos.chunked(2)
                        itemsIndexed(chunkedVideos, key = { chunkIdx, _ -> "playlist_chunk_$chunkIdx" }) { chunkIdx, chunk ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max)
                                    .padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.xs),
                                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
                            ) {
                                chunk.forEachIndexed { i, video ->
                                    val index = chunkIdx * 2 + i
                                    val history = playbackHistory.find { it.videoId == video.videoId }
                                    val positionMillis = history?.positionMillis ?: 0L
                                    val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                        ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    val isFavorite = favoriteVideoIds.contains(video.videoId)
                                    val isDownloaded = allDownloads.any { it.videoId == video.videoId && it.status == DownloadStatus.COMPLETED }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    ) {
                                        UnifiedVideoCard(
                                            title = video.title,
                                            modifier = Modifier.fillMaxHeight(),
                                            serialNumber = index + 1,
                                            channelName = video.channelName,
                                            thumbnailUrl = video.thumbnailUrl,
                                            durationSeconds = video.durationSeconds,
                                            uploadDate = video.uploadDate,
                                            isFavorite = isFavorite,
                                            isDownloaded = isDownloaded,
                                            playbackProgressFraction = progressFraction,
                                            watchCount = watchCounts[video.videoId] ?: 0,
                                            folders = videoFolderMap[video.videoId] ?: emptyList(),
                                            mediaType = "VIDEO",
                                            config = VideoCardConfig(
                                                showFavoriteButton = true,
                                                showMoveToFolderButton = true,
                                                showDownloadButton = true,
                                                showFolderBadges = true,
                                                showPlaybackProgress = true,
                                                showDownloadedBadge = true,
                                                showMarkWatchedButton = true,
                                                showMediaTypeBadge = true,
                                                fullTitles = fullTitlesHome
                                            ),
                                            onClick = { onVideoSelected(video.videoId) },
                                            onFavoriteToggle = {
                                                viewModel.toggleFavorite(video, !isFavorite)
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(if (!isFavorite) "Added to favorites" else "Removed from favorites")
                                                }
                                            },
                                            onMoveToFolder = {
                                                activeVideoForSheet = video
                                                showMoveToFolderSheet = true
                                            },
                                            onDownloadClick = {
                                                expandedDownloadVideoId = video.videoId
                                                viewModel.fetchStreamsFor(video.videoId)
                                            },
                                            onMarkWatched = {
                                                val currentCount = watchCounts[video.videoId] ?: 0
                                                watchCountTargetVideoId = video.videoId
                                                watchCountTargetTitle = video.title
                                                watchCountTargetInitialCount = currentCount
                                                showWatchCountDialog = true
                                            },
                                            onCopyLink = {
                                                copyUrlWithFeedback(UiUtils.videoUrl(video.videoId))
                                            },
                                            downloadMenuContent = {
                                                QuickDownloadMenu(
                                                    isExpanded = expandedDownloadVideoId == video.videoId,
                                                    onDismiss = { expandedDownloadVideoId = null },
                                                    isFetching = fetchingStreamsFor == video.videoId,
                                                    fetchedStreams = fetchedStreams,
                                                    allDownloads = allDownloads,
                                                    videoId = video.videoId,
                                                    onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                                    onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                                    onExtractAudio = { entity -> viewModel.extractAudio(entity) }
                                                )
                                            }
                                        )
                                    }
                                }
                                if (chunk.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredVideos, key = { _, v -> "playlist_${v.videoId}" }) { index, video ->
                            val history = playbackHistory.find { it.videoId == video.videoId }
                            val positionMillis = history?.positionMillis ?: 0L
                            val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val isFavorite = favoriteVideoIds.contains(video.videoId)
                            val isDownloaded = allDownloads.any { it.videoId == video.videoId && it.status == DownloadStatus.COMPLETED }

                            Box(modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.xs)) {
                                UnifiedVideoRow(
                                    title = video.title,
                                    serialNumber = index + 1,
                                    channelName = video.channelName,
                                    thumbnailUrl = video.thumbnailUrl,
                                    durationSeconds = video.durationSeconds,
                                    uploadDate = video.uploadDate,
                                    isFavorite = isFavorite,
                                    isDownloaded = isDownloaded,
                                    playbackProgressFraction = progressFraction,
                                    watchCount = watchCounts[video.videoId] ?: 0,
                                    folders = videoFolderMap[video.videoId] ?: emptyList(),
                                    mediaType = "VIDEO",
                                    config = VideoCardConfig(
                                        showFavoriteButton = true,
                                        showMoveToFolderButton = true,
                                        showDownloadButton = true,
                                        showFolderBadges = true,
                                        showPlaybackProgress = true,
                                        showDownloadedBadge = true,
                                        showMarkWatchedButton = true,
                                        showMediaTypeBadge = true,
                                        fullTitles = fullTitlesHome
                                    ),
                                    onClick = { onVideoSelected(video.videoId) },
                                    onFavoriteToggle = {
                                        viewModel.toggleFavorite(video, !isFavorite)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(if (!isFavorite) "Added to favorites" else "Removed from favorites")
                                        }
                                    },
                                    onMoveToFolder = {
                                        activeVideoForSheet = video
                                        showMoveToFolderSheet = true
                                    },
                                    onDownloadClick = {
                                        expandedDownloadVideoId = video.videoId
                                        viewModel.fetchStreamsFor(video.videoId)
                                    },
                                    onMarkWatched = {
                                        val currentCount = watchCounts[video.videoId] ?: 0
                                        watchCountTargetVideoId = video.videoId
                                        watchCountTargetTitle = video.title
                                        watchCountTargetInitialCount = currentCount
                                        showWatchCountDialog = true
                                    },
                                    onCopyLink = {
                                        copyUrlWithFeedback(UiUtils.videoUrl(video.videoId))
                                    },
                                    downloadMenuContent = {
                                        QuickDownloadMenu(
                                            isExpanded = expandedDownloadVideoId == video.videoId,
                                            onDismiss = { expandedDownloadVideoId = null },
                                            isFetching = fetchingStreamsFor == video.videoId,
                                            fetchedStreams = fetchedStreams,
                                            allDownloads = allDownloads,
                                            videoId = video.videoId,
                                            onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                            onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                            onExtractAudio = { entity -> viewModel.extractAudio(entity) }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (state.isFetchingNextPage) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MediaNestColors.Accent, modifier = Modifier.size(32.dp))
                            }
                        }
                    } else if (!state.hasMore && filteredVideos.isNotEmpty()) {
                        item {
                            EndOfListIndicator()
                        }
                    }
                }

                is HomeUiState.ChannelResult -> {
                    item {
                        val isSubscribed = subscriptions.any { sub ->
                            sub.sourceType == "channel" && (
                                sub.sourceId == state.channel.channelId ||
                                sub.sourceId == state.channel.url ||
                                sub.sourceId.contains(state.channel.channelId) ||
                                sub.name.equals(state.channel.name, ignoreCase = true) ||
                                (state.channel.url.contains(sub.sourceId.removePrefix("https://").removePrefix("www.youtube.com/").removePrefix("@").removePrefix("channel/").removePrefix("c/").trim()))
                            )
                        }

                        ChannelResultHeader(
                            channel = state.channel,
                            isSubscribed = isSubscribed,
                            showShorts = showShorts,
                            hasMore = state.hasMore,
                            onToggleSubscribe = {
                                if (isSubscribed) {
                                    val matchedSub = subscriptions.firstOrNull { sub ->
                                        sub.sourceType == "channel" && (
                                            sub.sourceId == state.channel.channelId ||
                                            sub.sourceId == state.channel.url ||
                                            sub.sourceId.contains(state.channel.channelId) ||
                                            sub.name.equals(state.channel.name, ignoreCase = true) ||
                                            (state.channel.url.contains(sub.sourceId.removePrefix("https://").removePrefix("www.youtube.com/").removePrefix("@").removePrefix("channel/").removePrefix("c/").trim()))
                                        )
                                    }
                                    val subId = matchedSub?.sourceId ?: state.channel.channelId
                                    viewModel.unsubscribe(subId)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Unsubscribed from Channel") }
                                } else {
                                    viewModel.subscribe("channel", state.channel.channelId, state.channel.name, state.channel.avatarUrl)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Subscribed to Channel") }
                                }
                            },
                            onDownloadAll = { viewModel.setBulkQualityDialogVisible(true) },
                            onToggleShorts = { viewModel.toggleShorts(it) },
                            onCopyLink = {
                                copyUrlWithFeedback(
                                    UiUtils.channelUrl(state.channel.url.ifBlank { state.channel.channelId })
                                )
                            },
                            modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap)
                        )
                    }

                    val baseUploads = if (showShorts) state.channel.uploads else state.channel.uploads.filter { !it.isShort }
                    val filteredUploads = when (selectedFormatFilter) {
                        "Videos" -> baseUploads
                        "Audio" -> emptyList()
                        else -> baseUploads
                    }

                    if (viewMode == ViewMode.GRID) {
                        val chunkedUploads = filteredUploads.chunked(2)
                        itemsIndexed(chunkedUploads, key = { chunkIdx, _ -> "channel_chunk_$chunkIdx" }) { chunkIdx, chunk ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max)
                                    .padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.xs),
                                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
                            ) {
                                chunk.forEachIndexed { i, video ->
                                    val index = chunkIdx * 2 + i
                                    val history = playbackHistory.find { it.videoId == video.videoId }
                                    val positionMillis = history?.positionMillis ?: 0L
                                    val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                        ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    val isFavorite = favoriteVideoIds.contains(video.videoId)
                                    val isDownloaded = allDownloads.any { it.videoId == video.videoId && it.status == DownloadStatus.COMPLETED }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    ) {
                                        UnifiedVideoCard(
                                            title = video.title,
                                            modifier = Modifier.fillMaxHeight(),
                                            serialNumber = index + 1,
                                            channelName = video.channelName,
                                            thumbnailUrl = video.thumbnailUrl,
                                            durationSeconds = video.durationSeconds,
                                            uploadDate = video.uploadDate,
                                            isFavorite = isFavorite,
                                            isDownloaded = isDownloaded,
                                            playbackProgressFraction = progressFraction,
                                            watchCount = watchCounts[video.videoId] ?: 0,
                                            folders = videoFolderMap[video.videoId] ?: emptyList(),
                                            mediaType = "VIDEO",
                                            config = VideoCardConfig(
                                                showFavoriteButton = true,
                                                showMoveToFolderButton = true,
                                                showDownloadButton = true,
                                                showFolderBadges = true,
                                                showPlaybackProgress = true,
                                                showDownloadedBadge = true,
                                                showMarkWatchedButton = true,
                                                showMediaTypeBadge = true,
                                                fullTitles = fullTitlesHome
                                            ),
                                            onClick = { onVideoSelected(video.videoId) },
                                            onFavoriteToggle = {
                                                viewModel.toggleFavorite(video, !isFavorite)
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(if (!isFavorite) "Added to favorites" else "Removed from favorites")
                                                }
                                            },
                                            onMoveToFolder = {
                                                activeVideoForSheet = video
                                                showMoveToFolderSheet = true
                                            },
                                            onDownloadClick = {
                                                expandedDownloadVideoId = video.videoId
                                                viewModel.fetchStreamsFor(video.videoId)
                                            },
                                            onMarkWatched = {
                                                val currentCount = watchCounts[video.videoId] ?: 0
                                                watchCountTargetVideoId = video.videoId
                                                watchCountTargetTitle = video.title
                                                watchCountTargetInitialCount = currentCount
                                                showWatchCountDialog = true
                                            },
                                            onCopyLink = {
                                                copyUrlWithFeedback(UiUtils.videoUrl(video.videoId))
                                            },
                                            downloadMenuContent = {
                                                QuickDownloadMenu(
                                                    isExpanded = expandedDownloadVideoId == video.videoId,
                                                    onDismiss = { expandedDownloadVideoId = null },
                                                    isFetching = fetchingStreamsFor == video.videoId,
                                                    fetchedStreams = fetchedStreams,
                                                    allDownloads = allDownloads,
                                                    videoId = video.videoId,
                                                    onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                                    onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                                    onExtractAudio = { entity -> viewModel.extractAudio(entity) }
                                                )
                                            }
                                        )
                                    }
                                }
                                if (chunk.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredUploads, key = { _, v -> "channel_${v.videoId}" }) { index, video ->
                            val history = playbackHistory.find { it.videoId == video.videoId }
                            val positionMillis = history?.positionMillis ?: 0L
                            val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val isFavorite = favoriteVideoIds.contains(video.videoId)
                            val isDownloaded = allDownloads.any { it.videoId == video.videoId && it.status == DownloadStatus.COMPLETED }

                            Box(modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.xs)) {
                                UnifiedVideoRow(
                                    title = video.title,
                                    serialNumber = index + 1,
                                    channelName = video.channelName,
                                    thumbnailUrl = video.thumbnailUrl,
                                    durationSeconds = video.durationSeconds,
                                    uploadDate = video.uploadDate,
                                    isFavorite = isFavorite,
                                    isDownloaded = isDownloaded,
                                    playbackProgressFraction = progressFraction,
                                    watchCount = watchCounts[video.videoId] ?: 0,
                                    folders = videoFolderMap[video.videoId] ?: emptyList(),
                                    mediaType = "VIDEO",
                                    config = VideoCardConfig(
                                        showFavoriteButton = true,
                                        showMoveToFolderButton = true,
                                        showDownloadButton = true,
                                        showFolderBadges = true,
                                        showPlaybackProgress = true,
                                        showDownloadedBadge = true,
                                        showMarkWatchedButton = true,
                                        showMediaTypeBadge = true,
                                        fullTitles = fullTitlesHome
                                    ),
                                    onClick = { onVideoSelected(video.videoId) },
                                    onFavoriteToggle = {
                                        viewModel.toggleFavorite(video, !isFavorite)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(if (!isFavorite) "Added to favorites" else "Removed from favorites")
                                        }
                                    },
                                    onMoveToFolder = {
                                        activeVideoForSheet = video
                                        showMoveToFolderSheet = true
                                    },
                                    onDownloadClick = {
                                        expandedDownloadVideoId = video.videoId
                                        viewModel.fetchStreamsFor(video.videoId)
                                    },
                                    onMarkWatched = {
                                        val currentCount = watchCounts[video.videoId] ?: 0
                                        watchCountTargetVideoId = video.videoId
                                        watchCountTargetTitle = video.title
                                        watchCountTargetInitialCount = currentCount
                                        showWatchCountDialog = true
                                    },
                                    onCopyLink = {
                                        copyUrlWithFeedback(UiUtils.videoUrl(video.videoId))
                                    },
                                    downloadMenuContent = {
                                        QuickDownloadMenu(
                                            isExpanded = expandedDownloadVideoId == video.videoId,
                                            onDismiss = { expandedDownloadVideoId = null },
                                            isFetching = fetchingStreamsFor == video.videoId,
                                            fetchedStreams = fetchedStreams,
                                            allDownloads = allDownloads,
                                            videoId = video.videoId,
                                            onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                            onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                            onExtractAudio = { entity -> viewModel.extractAudio(entity) }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (state.isFetchingNextPage) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = MediaNestSpacing.GroupGap),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MediaNestColors.Accent, modifier = Modifier.size(MediaNestSizes.RowCompact))
                            }
                        }
                    } else if (!state.hasMore && filteredUploads.isNotEmpty()) {
                        item {
                            EndOfListIndicator()
                        }
                    }
                }
            }

            // 6. Link History / Recent Activity Section
            if (uiState is HomeUiState.Idle) {
                if (currentHistory == null) {
                    item {
                        LoadingState(modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal))
                    }
                } else {
                    val filteredHistory = when (selectedFormatFilter) {
                        "Videos" -> currentHistory.filter { it.linkType.equals("VIDEO", ignoreCase = true) }
                        "Audio" -> currentHistory.filter { it.linkType.equals("AUDIO", ignoreCase = true) }
                        else -> currentHistory
                    }

                    item {
                        Spacer(Modifier.height(MediaNestSpacing.GroupGap))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MediaNestSpacing.ScreenHorizontal),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "History",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MediaNestColors.TextPrimary
                                )
                            )
                            if (filteredHistory.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(MediaNestShapes.Control)
                                        .clickable { showClearHistoryDialog = true }
                                        .padding(horizontal = MediaNestSpacing.sm, vertical = MediaNestSpacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_trash),
                                        contentDescription = null,
                                        tint = MediaNestColors.Destructive,
                                        modifier = Modifier.size(MediaNestIconSize.Small)
                                    )
                                    Text(
                                        text = "Clear all",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = MediaNestColors.Destructive
                                        )
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                    }

                    if (filteredHistory.isEmpty()) {
                        item {
                            Surface(
                                shape = MediaNestShapes.Hero,
                                color = MediaNestColors.Card,
                                border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.ItemGap)
                            ) {
                                Column(
                                    modifier = Modifier.padding(MediaNestSpacing.SectionGap),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_history),
                                        contentDescription = null,
                                        tint = MediaNestColors.Accent.copy(alpha = 0.7f),
                                        modifier = Modifier.size(MediaNestIconSize.EmptyState)
                                    )
                                    Spacer(Modifier.height(MediaNestSpacing.md))
                                    Text(
                                        text = "No link history",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = MediaNestColors.TextPrimary
                                        )
                                    )
                                    Spacer(Modifier.height(MediaNestSpacing.xs))
                                    Text(
                                        text = "Links you extract will appear here for quick re-load",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MediaNestColors.TextSecondary)
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredHistory, key = { "history_${it.url}" }) { item ->
                            Box(modifier = Modifier.padding(horizontal = MediaNestSpacing.ScreenHorizontal, vertical = MediaNestSpacing.xs)) {
                                LinkHistoryItemRow(
                                    item = item,
                                    fullTitles = fullTitlesHome,
                                    onClick = {
                                        copyUrlWithFeedback(item.url)
                                    },
                                    onReExtract = {
                                        viewModel.setUrlInput(item.url)
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                        viewModel.onUrlSubmitted(item.url)
                                        coroutineScope.launch {
                                            listState.animateScrollToItem(0)
                                        }
                                    },
                                    onDelete = { historyItemToDelete = item }
                                )
                            }
                        }

                        if (currentHistory.size < linkHistoryLimit) {
                            item {
                                EndOfListIndicator()
                            }
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Modals, Dialogs & Sheets
    // -------------------------------------------------------------------------

    // 1. Video Action Bottom Sheet (3-dot menu)
    if (showActionSheet && activeVideoForSheet != null) {
        val targetVideo = activeVideoForSheet!!
        val isFav = favoriteVideoIds.contains(targetVideo.videoId)

        ModalBottomSheet(
            onDismissRequest = {
                showActionSheet = false
                activeVideoForSheet = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = MediaNestShapes.Sheet,
            containerColor = MediaNestColors.Raised,
            contentColor = MediaNestColors.TextPrimary,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = MediaNestSpacing.md)
                        .size(width = MediaNestSpacing.section, height = MediaNestSpacing.xs)
                        .background(MediaNestColors.Border, CircleShape)
                )
            }
        ) {
            VideoActionBottomSheetContent(
                video = targetVideo,
                isFavorite = isFav,
                onPlay = {
                    showActionSheet = false
                    onVideoSelected(targetVideo.videoId)
                },
                onDownload = {
                    showActionSheet = false
                    viewModel.fetchStreamsFor(targetVideo.videoId)
                    showQuickDownloadSheet = true
                },
                onMoveToFolder = {
                    showActionSheet = false
                    showMoveToFolderSheet = true
                },
                onMarkWatched = {
                    showActionSheet = false
                    val currentCount = watchCounts[targetVideo.videoId] ?: 0
                    watchCountTargetVideoId = targetVideo.videoId
                    watchCountTargetTitle = targetVideo.title
                    watchCountTargetInitialCount = currentCount
                    showWatchCountDialog = true
                },
                onToggleFavorite = {
                    showActionSheet = false
                    val nextFav = !isFav
                    viewModel.toggleFavorite(targetVideo, nextFav)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(if (nextFav) "Added to favorites" else "Removed from favorites")
                    }
                },
                onCopyLink = {
                    showActionSheet = false
                    copyUrlWithFeedback(UiUtils.videoUrl(targetVideo.videoId))
                }
            )
        }
    }

    // 2. Quick Download Sheet
    if (showQuickDownloadSheet && activeVideoForSheet != null) {
        val targetVideo = activeVideoForSheet!!
        val existingDownloads = allDownloads.filter { it.videoId == targetVideo.videoId }

        ModalBottomSheet(
            onDismissRequest = {
                showQuickDownloadSheet = false
                activeVideoForSheet = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = MediaNestShapes.Sheet,
            containerColor = MediaNestColors.Raised,
            contentColor = MediaNestColors.TextPrimary,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = MediaNestSpacing.md)
                        .size(width = MediaNestSpacing.section, height = MediaNestSpacing.xs)
                        .background(MediaNestColors.Border, CircleShape)
                )
            }
        ) {
            QuickDownloadSheetContent(
                video = targetVideo,
                existingDownloads = existingDownloads,
                isFetching = fetchingStreamsFor == targetVideo.videoId,
                fetchedVideoInfo = fetchedStreams,
                onEnqueue = { stream ->
                    viewModel.enqueueDownload(targetVideo, stream)
                    showQuickDownloadSheet = false
                    activeVideoForSheet = null
                },
                onDelete = { dl ->
                    viewModel.deleteDownload(dl)
                },
                onExtractAudio = { dl ->
                    viewModel.extractAudio(dl)
                }
            )
        }
    }

    // 3. Move To Folder Sheet
    if (showMoveToFolderSheet && activeVideoForSheet != null) {
        val targetVideo = activeVideoForSheet!!

        ModalBottomSheet(
            onDismissRequest = {
                showMoveToFolderSheet = false
                activeVideoForSheet = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = MediaNestShapes.Sheet,
            containerColor = MediaNestColors.Raised,
            contentColor = MediaNestColors.TextPrimary,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = MediaNestSpacing.md)
                        .size(width = MediaNestSpacing.section, height = MediaNestSpacing.xs)
                        .background(MediaNestColors.Border, CircleShape)
                )
            }
        ) {
            MoveToFolderSheetContent(
                video = targetVideo,
                folders = folders,
                onSelectFolder = { folder ->
                    viewModel.moveVideoToFolder(targetVideo, folder.id)
                    showMoveToFolderSheet = false
                    activeVideoForSheet = null
                    coroutineScope.launch { snackbarHostState.showSnackbar("Moved to ${folder.name}") }
                }
            )
        }
    }

    // 4. Delete History Item Dialog
    if (historyItemToDelete != null) {
        val itemToDelete = historyItemToDelete
        AlertDialog(
            onDismissRequest = { historyItemToDelete = null },
            containerColor = MediaNestColors.Raised,
            title = {
                Text(
                    text = "Delete history item",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    )
                )
            },
            text = {
                Text(
                    text = "Remove this link from your history?",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MediaNestColors.TextSecondary)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        itemToDelete?.let { viewModel.deleteHistoryItem(it.url) }
                        historyItemToDelete = null
                        coroutineScope.launch { snackbarHostState.showSnackbar("History item removed") }
                    }
                ) {
                    Text("Delete", color = MediaNestColors.Destructive, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { historyItemToDelete = null }) {
                    Text("Cancel", color = MediaNestColors.TextSecondary)
                }
            }
        )
    }

    // 5. Clear All History Dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = MediaNestColors.Raised,
            title = {
                Text(
                    text = "Clear link history",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    )
                )
            },
            text = {
                Text(
                    text = "Remove all link history entries? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MediaNestColors.TextSecondary)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllLinkHistory()
                        showClearHistoryDialog = false
                        coroutineScope.launch { snackbarHostState.showSnackbar("Link history cleared") }
                    }
                ) {
                    Text("Clear all", color = MediaNestColors.Destructive, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = MediaNestColors.TextSecondary)
                }
            }
        )
    }

    // 6. Watch Count Dialog
    if (showWatchCountDialog) {
        WatchCountDialog(
            videoTitle = watchCountTargetTitle,
            initialCount = watchCountTargetInitialCount,
            onDismiss = { showWatchCountDialog = false },
            onConfirm = { newCount ->
                watchCountTargetVideoId?.let { videoId ->
                    viewModel.updateWatchCount(videoId, newCount)
                    coroutineScope.launch { snackbarHostState.showSnackbar("Watch count set to $newCount") }
                }
            }
        )
    }

    // 7. Bulk Quality Selection Dialog
    if (showBulkQualityDialog) {
        val qualities = listOf("1080p", "720p", "480p", "360p", "Audio")
        var selectedQuality by remember(defaultResolution) { mutableStateOf(defaultResolution) }

        AlertDialog(
            onDismissRequest = { viewModel.setBulkQualityDialogVisible(false) },
            containerColor = MediaNestColors.Raised,
            title = {
                Text(
                    text = "Download All by Resolution",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)) {
                    Text(
                        text = "Select target resolution/format:",
                        style = MaterialTheme.typography.bodySmall.copy(color = MediaNestColors.TextSecondary)
                    )
                    Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                    qualities.forEach { quality ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MediaNestShapes.Control)
                                .clickable { selectedQuality = quality }
                                .padding(vertical = MediaNestSpacing.ItemGap, horizontal = MediaNestSpacing.ItemGap)
                        ) {
                            RadioButton(
                                selected = (selectedQuality == quality),
                                onClick = { selectedQuality = quality },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MediaNestColors.Accent,
                                    unselectedColor = MediaNestColors.TextSecondary
                                )
                            )
                            Spacer(Modifier.width(MediaNestSpacing.InlineGap))
                            Icon(
                                painter = painterResource(if (quality == "Audio") R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                                contentDescription = null,
                                tint = if (selectedQuality == quality) MediaNestColors.Accent else MediaNestColors.TextSecondary,
                                modifier = Modifier.size(MediaNestIconSize.Default)
                            )
                            Spacer(Modifier.width(MediaNestSpacing.InlineGap))
                            Text(
                                text = when (quality) {
                                    "1080p" -> "1080p (Full HD)"
                                    "720p" -> "720p (High Definition)"
                                    "480p" -> "480p (Standard Definition)"
                                    "360p" -> "360p (Low Data Usage)"
                                    "Audio" -> "Audio Only (Opus/M4A 128kbps)"
                                    else -> quality
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selectedQuality == quality) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selectedQuality == quality) MediaNestColors.TextPrimary else MediaNestColors.TextSecondary
                                ).tabular()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val videos = when (val state = uiState) {
                            is HomeUiState.PlaylistResult -> if (showShorts) state.playlist.videos else state.playlist.videos.filter { !it.isShort }
                            is HomeUiState.ChannelResult -> if (showShorts) state.channel.uploads else state.channel.uploads.filter { !it.isShort }
                            else -> emptyList()
                        }
                        viewModel.setBulkQualityDialogVisible(false)
                        viewModel.startBulkFetch(videos, selectedQuality)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MediaNestColors.Accent, contentColor = MediaNestColors.OnAccent),
                    shape = MediaNestShapes.Panel
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setBulkQualityDialogVisible(false) }) {
                    Text("Cancel", color = MediaNestColors.TextSecondary)
                }
            }
        )
    }
}

// -----------------------------------------------------------------------------
// Component Implementations
// -----------------------------------------------------------------------------

@Composable
fun HomeTopBar(
    viewMode: ViewMode = ViewMode.GRID,
    onToggleViewMode: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    MediaNestTopAppBar(
        title = "MediaNest",
        subtitle = "Offline Media Hub",
        modifier = modifier,
        titleContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = "MediaNest Icon",
                    modifier = Modifier
                        .size(MediaNestSpacing.section)
                        .clip(MediaNestShapes.Control)
                )
                Column {
                    Text(
                        text = "MediaNest",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MediaNestColors.TextPrimary
                        )
                    )
                    Text(
                        text = "Offline Media Hub",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MediaNestColors.TextSecondary
                        )
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onToggleViewMode) {
                Icon(
                    painter = painterResource(if (viewMode == ViewMode.GRID) R.drawable.ic_mn_list else R.drawable.ic_mn_grid),
                    contentDescription = if (viewMode == ViewMode.GRID) "Switch to list view" else "Switch to grid view",
                    tint = MediaNestColors.TextPrimary
                )
            }
            NotificationBellAction(onClick = onNotificationsClick)
        }
    )
}

@Composable
fun ContinueWatchingCard(
    video: VideoEntity,
    history: HistoryEntity,
    isAudio: Boolean,
    progressFraction: Float,
    posSec: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MediaNestShapes.Hero,
        color = MediaNestColors.Card,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
        modifier = modifier
            .width(220.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(MediaNestSpacing.sm),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                // 16:9 Thumbnail Preview with Type Badge, Centered Play Overlay & YouTube Red Progress Strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(MediaNestShapes.Chip)
                        .background(MediaNestColors.PlayerSurface)
                ) {
                    SubcomposeAsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        loading = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(MediaNestSizes.RowCompact),
                                    color = MediaNestColors.Accent,
                                    strokeWidth = 3.dp
                                )
                            }
                        },
                        error = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MediaNestColors.ThumbnailPlaceholder)
                            )
                        },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Dark vignette overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                                )
                            )
                    )

                    // Top-Left Media Type Badge (ic_mn_video or ic_mn_music)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(MediaNestSpacing.xs)
                            .background(MediaNestColors.PlayerSurface.copy(alpha = 0.75f), MediaNestShapes.Keycap)
                            .padding(horizontal = MediaNestSpacing.xs, vertical = MediaNestSpacing.xxs)
                    ) {
                        Icon(
                            painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                            contentDescription = if (isAudio) "Audio" else "Video",
                            tint = MediaNestColors.TextPrimary,
                            modifier = Modifier.size(MediaNestIconSize.Small)
                        )
                    }

                    // Centered Play Button Overlay
                    Box(
                        modifier = Modifier
                            .size(MediaNestSizes.RowDefault)
                            .align(Alignment.Center)
                            .background(MediaNestColors.PlayerSurface.copy(alpha = 0.8f), CircleShape)
                            .border(MediaNestSizes.Hairline, MediaNestColors.GlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_play),
                            contentDescription = "Resume",
                            tint = MediaNestColors.Accent,
                            modifier = Modifier.size(MediaNestIconSize.Default)
                        )
                    }

                    // Bottom-Right Position Badge
                    if (posSec > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = MediaNestSpacing.xs, end = MediaNestSpacing.xs)
                                .background(MediaNestColors.PlayerSurface.copy(alpha = 0.8f), MediaNestShapes.Keycap)
                                .padding(horizontal = MediaNestSpacing.xs, vertical = MediaNestSpacing.xxs)
                        ) {
                            Text(
                                text = UiUtils.formatDuration(posSec),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = MediaNestColors.TextPrimary,
                                    fontWeight = FontWeight.Medium
                                ).tabular()
                            )
                        }
                    }

                    // Bottom 3dp YouTube Red Progress Strip
                    if (progressFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .align(Alignment.BottomCenter)
                                .background(MediaNestColors.ProgressTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .background(MediaNestColors.YouTubeRed)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(MediaNestSpacing.ItemGap))

                // Video Title
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Channel / Meta line
            Text(
                text = if (posSec > 0) "Left off at ${UiUtils.formatDuration(posSec)}" else video.channelName,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MediaNestColors.TextSecondary
                ).tabular(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = MediaNestSpacing.xxs)
            )
        }
    }
}

@Composable
fun HeroExtractionPanel(
    urlValue: String,
    onUrlChange: (String) -> Unit,
    onExtractClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    fullTitles: Boolean = false,
    onFullTitlesChange: ((Boolean) -> Unit)? = null,
    onClearAll: (() -> Unit)? = null,
    showClear: Boolean = false
) {
    Surface(
        shape = MediaNestShapes.Panel,
        color = MediaNestColors.Raised,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MediaNestSpacing.CardPaddingFeatured)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "Offline-first",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MediaNestColors.Accent
                            )
                        )
                        Spacer(Modifier.height(MediaNestSpacing.xs))
                        Text(
                            text = "MediaNest",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MediaNestColors.TextPrimary
                            )
                        )
                    }

                    if (onFullTitlesChange != null) {
                        FullTitlesToggle(
                            checked = fullTitles,
                            onCheckedChange = onFullTitlesChange
                        )
                    }
                }
                Spacer(Modifier.height(MediaNestSpacing.xs))
                Text(
                    text = "Download, organize and play your YouTube library — even offline.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MediaNestColors.TextSecondary
                    )
                )

                Spacer(Modifier.height(MediaNestSpacing.GroupGap))

                // Quick-Paste & Search Pill
                QuickPasteSearchPill(
                    value = urlValue,
                    onValueChange = onUrlChange,
                    onExtractClick = onExtractClick,
                    isLoading = isLoading
                )

                if (showClear && onClearAll != null) {
                    Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Row(
                            modifier = Modifier
                                .clip(MediaNestShapes.Control)
                                .clickable { onClearAll() }
                                .padding(horizontal = MediaNestSpacing.sm, vertical = MediaNestSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_close),
                                contentDescription = null,
                                tint = MediaNestColors.Accent,
                                modifier = Modifier.size(MediaNestIconSize.Small)
                            )
                            Text(
                                "Clear",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MediaNestColors.Accent
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickPasteSearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    onExtractClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Row 1: Full-width Search / URL Input Pill for maximum URL visibility
        Surface(
            shape = CircleShape,
            color = MediaNestColors.Card,
            border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .height(MediaNestSizes.ButtonHero)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = MediaNestSpacing.lg, end = MediaNestSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_youtube),
                    contentDescription = null,
                    tint = MediaNestColors.YouTubeRed,
                    modifier = Modifier.size(MediaNestIconSize.Action)
                )
                Spacer(Modifier.width(MediaNestSpacing.InlineGap))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = "Search or paste URL...",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MediaNestColors.TextSecondary.copy(alpha = 0.75f)
                            )
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MediaNestColors.TextPrimary
                        ),
                        cursorBrush = SolidColor(MediaNestColors.Accent),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { onExtractClick() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (value.isNotEmpty()) {
                    Spacer(Modifier.width(MediaNestSpacing.xs))
                    IconButton(
                        onClick = { onValueChange("") },
                        modifier = Modifier.size(MediaNestSizes.RowCompact)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_close),
                            contentDescription = "Clear",
                            tint = MediaNestColors.TextSecondary,
                            modifier = Modifier.size(MediaNestIconSize.Small)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(MediaNestSpacing.md))

        // Row 2: Balanced Action Row — compact secondary Paste + dominant solid Extract
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.ItemGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaNestButton(
                text = "Paste",
                onClick = {
                    try {
                        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = clipboardManager?.primaryClip
                        if (clip != null && clip.itemCount > 0) {
                            val text = clip.getItemAt(0)?.coerceToText(context)?.toString()
                            if (!text.isNullOrEmpty()) {
                                onValueChange(text)
                            }
                        }
                    } catch (_: Exception) {
                    }
                },
                variant = MediaNestButtonVariant.Secondary,
                size = MediaNestButtonSize.Standard,
                shape = CircleShape,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_paste),
                        contentDescription = null,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(MediaNestSizes.ButtonDefault)
            )

            MediaNestButton(
                onClick = onExtractClick,
                enabled = !isLoading,
                variant = MediaNestButtonVariant.Primary,
                size = MediaNestButtonSize.Standard,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1.75f)
                    .height(MediaNestSizes.ButtonDefault)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = MediaNestColors.OnAccent,
                        modifier = Modifier.size(MediaNestIconSize.Small),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(MediaNestSpacing.InlineGap))
                    Text(
                        text = "Extracting…",
                        style = MediaNestButtonSize.Standard.textStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_extract),
                        contentDescription = null,
                        modifier = Modifier.size(MediaNestIconSize.Default)
                    )
                    Spacer(Modifier.width(MediaNestSpacing.InlineGap))
                    Text(
                        text = "Extract",
                        style = MediaNestButtonSize.Standard.textStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FormatFilterPills(
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filters: List<Triple<String, String, Int?>> = listOf(
        Triple("All", "All", null),
        Triple("Videos", "Videos", R.drawable.ic_mn_video),
        Triple("Audio", "Audio", R.drawable.ic_mn_music)
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.ItemGap)
    ) {
        filters.forEach { (id, label, iconRes) ->
            val isSelected = selectedFilter == id
            Surface(
                shape = MediaNestShapes.Panel,
                color = if (isSelected) MediaNestColors.AccentDeep else MediaNestColors.Card,
                border = BorderStroke(
                    MediaNestSizes.Hairline,
                    if (isSelected) MediaNestColors.AccentDeep else MediaNestColors.Border
                ),
                modifier = Modifier
                    .height(MediaNestSizes.ButtonCompact)
                    .clickable { onFilterSelected(id) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = MediaNestSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)
                ) {
                    if (iconRes != null) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (isSelected) MediaNestColors.TextPrimary else MediaNestColors.TextSecondary,
                            modifier = Modifier.size(MediaNestIconSize.Small)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) MediaNestColors.TextPrimary else MediaNestColors.TextSecondary
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    actionIconRes: Int? = null,
    actionColor: Color = MediaNestColors.Accent,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                color = MediaNestColors.TextPrimary
            )
        )

        if (actionText != null && onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(MediaNestShapes.Control)
                    .clickable { onActionClick() }
                    .padding(horizontal = MediaNestSpacing.sm, vertical = MediaNestSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)
            ) {
                if (actionIconRes != null) {
                    Icon(
                        painter = painterResource(actionIconRes),
                        contentDescription = null,
                        tint = actionColor,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                }
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = actionColor
                    )
                )
                if (actionIconRes == null) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_chevron_right),
                        contentDescription = null,
                        tint = actionColor,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistResultHeader(
    playlist: ExtractedPlaylistInfo,
    isSaved: Boolean,
    showShorts: Boolean,
    onToggleSave: () -> Unit,
    onDownloadAll: () -> Unit,
    onToggleShorts: (Boolean) -> Unit,
    hasMore: Boolean = false,
    description: String? = null,
    onCopyLink: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MediaNestShapes.Panel,
        color = MediaNestColors.Card,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(MediaNestSpacing.CardPadding)) {
            // Cover Image
            val coverUrl = UiUtils.upgradePlaylistThumbnail(playlist.thumbnailUrl, playlist.videos.firstOrNull()?.thumbnailUrl)
            if (!coverUrl.isNullOrBlank()) {
                FullWidthBanner(
                    model = coverUrl,
                    contentDescription = playlist.name,
                    cornerRadius = MediaNestSpacing.md
                )
                Spacer(Modifier.height(MediaNestSpacing.md))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Playlist",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MediaNestColors.Accent
                        )
                    )
                    Spacer(Modifier.height(MediaNestSpacing.xxs))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MediaNestColors.TextPrimary
                        )
                    )
                }
                IconButton(
                    onClick = onCopyLink,
                    modifier = Modifier.size(MediaNestSizes.RowDefault)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_copy),
                        contentDescription = "Copy link",
                        tint = MediaNestColors.TextSecondary,
                        modifier = Modifier.size(MediaNestIconSize.Default)
                    )
                }
            }
            Spacer(Modifier.height(MediaNestSpacing.xxs))
            val videoCountText = if (hasMore) {
                if (playlist.videoCount > playlist.videos.size) {
                    "Videos: ${playlist.videos.size} loaded of ${playlist.videoCount} • Scroll to load more"
                } else {
                    "Videos: ${playlist.videos.size} loaded • Scroll to load more"
                }
            } else {
                "Videos: ${if (playlist.videos.isNotEmpty()) playlist.videos.size else playlist.videoCount}"
            } + if (!playlist.uploaderName.isNullOrBlank()) " · ${playlist.uploaderName}" else ""

            Text(
                text = videoCountText,
                style = MaterialTheme.typography.bodySmall.copy(color = MediaNestColors.TextSecondary).tabular()
            )

            if (!description.isNullOrBlank()) {
                Spacer(Modifier.height(MediaNestSpacing.xs))
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary.copy(alpha = 0.8f)),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(MediaNestSpacing.md))

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.ItemGap)
            ) {
                Button(
                    onClick = onToggleSave,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) MediaNestColors.Raised else MediaNestColors.Accent,
                        contentColor = if (isSaved) MediaNestColors.TextPrimary else MediaNestColors.OnAccent
                    ),
                    shape = MediaNestShapes.Panel,
                    modifier = Modifier.weight(1f).height(MediaNestSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(if (isSaved) R.drawable.ic_mn_check else R.drawable.ic_mn_playlist),
                        contentDescription = null,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                    Spacer(Modifier.width(MediaNestSpacing.xs))
                    Text(
                        text = if (isSaved) "Saved" else "Add to Playlist",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Button(
                    onClick = onDownloadAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MediaNestColors.AccentDeep,
                        contentColor = MediaNestColors.TextPrimary
                    ),
                    shape = MediaNestShapes.Panel,
                    modifier = Modifier.weight(1f).height(MediaNestSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_download),
                        contentDescription = null,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                    Spacer(Modifier.width(MediaNestSpacing.xs))
                    Text(
                        text = "Download All",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            Spacer(Modifier.height(MediaNestSpacing.md))

            // Show Shorts Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show Shorts",
                    style = MaterialTheme.typography.bodySmall.copy(color = MediaNestColors.TextSecondary)
                )
                MediaNestSwitch(
                    checked = showShorts,
                    onCheckedChange = onToggleShorts,
                    label = "Show Shorts"
                )
            }
        }
    }
}

@Composable
fun ChannelResultHeader(
    channel: com.example.medianest.data.model.ChannelInfo,
    isSubscribed: Boolean,
    showShorts: Boolean,
    onToggleSubscribe: () -> Unit,
    onDownloadAll: () -> Unit,
    onToggleShorts: (Boolean) -> Unit,
    hasMore: Boolean = false,
    onCopyLink: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MediaNestShapes.Panel,
        color = MediaNestColors.Card,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(MediaNestSpacing.CardPadding)) {
            // Channel Banner (only if real banner exists)
            val bannerUrl = channel.bannerUrl?.takeIf { it.isNotBlank() && it != channel.avatarUrl }
            if (!bannerUrl.isNullOrBlank()) {
                FullWidthBanner(
                    model = UiUtils.upgradeBannerUrl(bannerUrl),
                    contentDescription = "Channel Banner",
                    cornerRadius = MediaNestSpacing.md
                )
                Spacer(Modifier.height(MediaNestSpacing.md))
            }

            // Channel Avatar & Title Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
            ) {
                ChannelOrPlaylistAvatar(
                    model = UiUtils.upgradeAvatarUrl(channel.avatarUrl),
                    name = channel.name,
                    isPlaylist = false,
                    size = 52.dp
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Channel",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MediaNestColors.Accent
                        )
                    )
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MediaNestColors.TextPrimary
                        )
                    )
                    val videoCountText = if (hasMore) {
                        "Videos: ${channel.uploads.size} loaded • Scroll to load more"
                    } else {
                        "Videos: ${channel.uploads.size}"
                    }
                    Text(
                        text = videoCountText,
                        style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary).tabular()
                    )
                }

                IconButton(
                    onClick = onCopyLink,
                    modifier = Modifier.size(MediaNestSizes.RowDefault)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_copy),
                        contentDescription = "Copy link",
                        tint = MediaNestColors.TextSecondary,
                        modifier = Modifier.size(MediaNestIconSize.Default)
                    )
                }
            }

            if (!channel.description.isNullOrBlank() && channel.description != "Offline Fallback") {
                Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                Text(
                    text = channel.description,
                    style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary.copy(alpha = 0.8f)),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(MediaNestSpacing.md))

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.ItemGap)
            ) {
                Button(
                    onClick = onToggleSubscribe,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSubscribed) MediaNestColors.Raised else MediaNestColors.YouTubeRed,
                        contentColor = MediaNestColors.TextPrimary
                    ),
                    shape = MediaNestShapes.Panel,
                    modifier = Modifier.weight(1f).height(MediaNestSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(if (isSubscribed) R.drawable.ic_mn_check else R.drawable.ic_mn_youtube),
                        contentDescription = null,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                    Spacer(Modifier.width(MediaNestSpacing.xs))
                    Text(
                        text = if (isSubscribed) "Subscribed" else "Subscribe",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Button(
                    onClick = onDownloadAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MediaNestColors.AccentDeep,
                        contentColor = MediaNestColors.TextPrimary
                    ),
                    shape = MediaNestShapes.Panel,
                    modifier = Modifier.weight(1f).height(MediaNestSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_download),
                        contentDescription = null,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                    Spacer(Modifier.width(MediaNestSpacing.xs))
                    Text(
                        text = "Download All",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            Spacer(Modifier.height(MediaNestSpacing.md))

            // Show Shorts Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show Shorts",
                    style = MaterialTheme.typography.bodySmall.copy(color = MediaNestColors.TextSecondary)
                )
                MediaNestSwitch(
                    checked = showShorts,
                    onCheckedChange = onToggleShorts,
                    label = "Show Shorts"
                )
            }
        }
    }
}

@Composable
fun HomeMediaRow(
    video: ExtractedVideoInfo,
    serialNumber: Int? = null,
    isFavorite: Boolean = false,
    playbackProgressFraction: Float = 0f,
    watchCount: Int = 0,
    isExpanded: Boolean? = null,
    onTitleToggle: () -> Unit = {},
    onClick: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onMoreClick: () -> Unit,
    fullTitles: Boolean = LocalFullTitles.current,
    modifier: Modifier = Modifier
) {
    var isTitleExpanded by remember(fullTitles, isExpanded) { mutableStateOf(isExpanded ?: fullTitles) }

    Surface(
        shape = MediaNestShapes.Hero,
        color = MediaNestColors.Card,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MediaNestSpacing.CardPaddingCompact),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 16:9 Thumbnail with nested radius, duration badge, progress strip
            Box(
                modifier = Modifier
                    .width(116.dp)
                    .aspectRatio(16f / 9f)
                    .clip(MediaNestShapes.Keycap)
                    .background(MediaNestColors.PlayerSurface)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    placeholder = ColorPainter(MediaNestColors.ThumbnailPlaceholder),
                    error = ColorPainter(MediaNestColors.ThumbnailPlaceholder),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-Left Media Type Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(MediaNestSpacing.xs)
                        .background(MediaNestColors.PlayerSurface.copy(alpha = 0.7f), MediaNestShapes.Keycap)
                        .padding(MediaNestSpacing.xxs)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_video),
                        contentDescription = null,
                        tint = MediaNestColors.TextPrimary,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                }

                // Bottom-Left Watch Count Badge
                if (watchCount > 0) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(MediaNestSpacing.xs)
                            .background(MediaNestColors.PlayerSurface.copy(alpha = 0.8f), MediaNestShapes.Keycap)
                            .padding(horizontal = MediaNestSpacing.xs, vertical = MediaNestSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xxs)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_eye),
                            contentDescription = null,
                            tint = MediaNestColors.TextPrimary,
                            modifier = Modifier.size(MediaNestIconSize.Small)
                        )
                        Text(
                            text = "$watchCount",
                            style = TextStyle(fontSize = 9.sp, color = MediaNestColors.TextPrimary, fontWeight = FontWeight.SemiBold).tabular()
                        )
                    }
                }

                // Bottom-Right Duration Badge
                if (video.durationSeconds > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(MediaNestSpacing.xs)
                            .background(MediaNestColors.PlayerSurface.copy(alpha = 0.8f), MediaNestShapes.Keycap)
                            .padding(horizontal = MediaNestSpacing.xs, vertical = MediaNestSpacing.xxs)
                    ) {
                        Text(
                            text = UiUtils.formatDuration(video.durationSeconds),
                            style = TextStyle(fontSize = 9.sp, color = MediaNestColors.TextPrimary, fontWeight = FontWeight.Medium).tabular()
                        )
                    }
                }

                // Bottom Edge YouTube Red Progress Strip
                if (playbackProgressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .align(Alignment.BottomCenter)
                            .background(MediaNestColors.ProgressTrack)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(playbackProgressFraction.coerceIn(0f, 1f))
                                .height(2.dp)
                                .background(MediaNestColors.YouTubeRed)
                        )
                    }
                }
            }

            Spacer(Modifier.width(MediaNestSpacing.md))

            // Body Column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(
                        animationSpec = tween(
                            durationMillis = MediaNestMotion.DurationMedium,
                            easing = MediaNestMotion.EaseOut
                        )
                    )
            ) {
                val displayTitle = if (serialNumber != null) "$serialNumber. ${video.title}" else video.title

                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    ),
                    maxLines = if (isTitleExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isTitleExpanded = !isTitleExpanded
                        onTitleToggle()
                    }
                )

                if (!video.description.isNullOrBlank()) {
                    Spacer(Modifier.height(MediaNestSpacing.xxs))
                    Text(
                        text = video.description,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MediaNestColors.TextSecondary
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(MediaNestSpacing.xs))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (video.channelName.isNotBlank()) {
                        Text(
                            text = video.channelName,
                            style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary),
                            maxLines = if (isTitleExpanded) Int.MAX_VALUE else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (!video.uploadDate.isNullOrBlank()) {
                        val formattedDate = UiUtils.formatReleaseDate(video.uploadDate)
                        if (!formattedDate.isNullOrBlank()) {
                            Text(
                                text = "· $formattedDate",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MediaNestColors.TextSecondary.copy(alpha = 0.7f)
                                ).tabular(),
                                maxLines = if (isTitleExpanded) Int.MAX_VALUE else 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(MediaNestSpacing.xs))

            // Actions: Favorite & 3-dot More
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onFavoriteToggle,
                    modifier = Modifier.size(MediaNestSizes.RowCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_heart),
                        contentDescription = "Favorite",
                        tint = if (isFavorite) MediaNestColors.Accent else MediaNestColors.TextSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(MediaNestSizes.RowCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_more),
                        contentDescription = "More",
                        tint = MediaNestColors.TextSecondary,
                        modifier = Modifier.size(MediaNestIconSize.Small)
                    )
                }
            }
        }
    }
}

@Composable
fun LinkHistoryItemRow(
    item: LinkHistoryEntity,
    onClick: () -> Unit,
    onReExtract: () -> Unit,
    onDelete: () -> Unit,
    fullTitles: Boolean = LocalFullTitles.current,
    modifier: Modifier = Modifier
) {
    var isTitleExpanded by remember(fullTitles) { mutableStateOf(fullTitles) }

    val (typeIconRes, typeLabel) = when (item.linkType.uppercase()) {
        "VIDEO" -> Pair(R.drawable.ic_mn_video, "Video")
        "PLAYLIST" -> Pair(R.drawable.ic_mn_playlist, "Playlist")
        "CHANNEL" -> Pair(R.drawable.ic_mn_channel, "Channel")
        else -> Pair(R.drawable.ic_mn_file, "Link")
    }

    Surface(
        shape = MediaNestShapes.Card,
        color = MediaNestColors.Card,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MediaNestSpacing.CardPaddingCompact, vertical = MediaNestSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(MediaNestSizes.RowDefault)
                    .background(MediaNestColors.Raised, MediaNestShapes.Chip)
                    .border(MediaNestSizes.Hairline, MediaNestColors.Border, MediaNestShapes.Chip),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(typeIconRes),
                    contentDescription = typeLabel,
                    tint = MediaNestColors.Accent,
                    modifier = Modifier.size(MediaNestIconSize.Default)
                )
            }

            Spacer(Modifier.width(MediaNestSpacing.md))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    ),
                    maxLines = if (isTitleExpanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { isTitleExpanded = !isTitleExpanded }
                )
                Spacer(Modifier.height(MediaNestSpacing.xxs))
                Text(
                    text = "$typeLabel · ${item.url}",
                    style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onReExtract,
                modifier = Modifier.size(MediaNestSizes.RowCompact)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_play),
                    contentDescription = "Load",
                    tint = MediaNestColors.Accent,
                    modifier = Modifier.size(MediaNestIconSize.Small)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(MediaNestSizes.RowCompact)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_trash),
                    contentDescription = "Delete",
                    tint = MediaNestColors.Destructive,
                    modifier = Modifier.size(MediaNestIconSize.Small)
                )
            }
        }
    }
}

@Composable
fun ExtractionLoadingView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Extracting…",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                color = MediaNestColors.Accent
            ),
            modifier = Modifier.padding(bottom = MediaNestSpacing.md)
        )
        CircularProgressIndicator(
            color = MediaNestColors.Accent,
            modifier = Modifier.size(MediaNestSizes.RowCompact),
            strokeWidth = 3.dp
        )
    }
}

@Composable
fun VideoActionBottomSheetContent(
    video: ExtractedVideoInfo,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onMoveToFolder: () -> Unit,
    onMarkWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCopyLink: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MediaNestSpacing.xl, vertical = MediaNestSpacing.ItemGap)
            .padding(bottom = MediaNestSpacing.xxxl)
    ) {
        // Video Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                placeholder = ColorPainter(MediaNestColors.ThumbnailPlaceholder),
                error = ColorPainter(MediaNestColors.ThumbnailPlaceholder),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 64.dp, height = MediaNestSizes.RowDefault)
                    .clip(MediaNestShapes.Chip)
                    .background(MediaNestColors.PlayerSurface)
            )
            Spacer(Modifier.width(MediaNestSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.channelName,
                    style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(MediaNestSpacing.GroupGap))
        Box(modifier = Modifier.fillMaxWidth().height(MediaNestSizes.Hairline).background(MediaNestColors.Border))
        Spacer(Modifier.height(MediaNestSpacing.ItemGap))

        // Action Rows
        ActionRowItem(iconRes = R.drawable.ic_mn_play, title = "Play Video", onClick = onPlay)
        ActionRowItem(iconRes = R.drawable.ic_mn_download, title = "Download / Formats", onClick = onDownload)
        ActionRowItem(iconRes = R.drawable.ic_mn_folder, title = "Move to Folder", onClick = onMoveToFolder)
        ActionRowItem(iconRes = R.drawable.ic_mn_copy, title = "Copy link", onClick = onCopyLink)
        ActionRowItem(iconRes = R.drawable.ic_mn_eye, title = "Set as watched", onClick = onMarkWatched)
        ActionRowItem(
            iconRes = if (isFavorite) R.drawable.ic_mn_heart_filled else R.drawable.ic_mn_heart,
            title = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
            iconTint = if (isFavorite) MediaNestColors.Accent else MediaNestColors.TextPrimary,
            onClick = onToggleFavorite
        )
    }
}

@Composable
fun ActionRowItem(
    iconRes: Int,
    title: String,
    iconTint: Color = MediaNestColors.TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MediaNestShapes.Card)
            .clickable { onClick() }
            .padding(vertical = MediaNestSpacing.ControlVertical, horizontal = MediaNestSpacing.ItemGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(MediaNestIconSize.Action)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                color = MediaNestColors.TextPrimary
            )
        )
    }
}

@Composable
fun QuickDownloadSheetContent(
    video: ExtractedVideoInfo,
    existingDownloads: List<DownloadEntity>,
    isFetching: Boolean,
    fetchedVideoInfo: ExtractedVideoInfo?,
    onEnqueue: (StreamSource) -> Unit,
    onDelete: (DownloadEntity) -> Unit,
    onExtractAudio: (DownloadEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MediaNestSpacing.xl, vertical = MediaNestSpacing.ItemGap)
            .padding(bottom = MediaNestSpacing.xxxl)
    ) {
        Text(
            text = "Download Options",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = MediaNestColors.TextPrimary
            )
        )
        Spacer(Modifier.height(MediaNestSpacing.xs))
        Text(
            text = video.title,
            style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(MediaNestSpacing.md))

        // Existing Downloads Section
        if (existingDownloads.isNotEmpty()) {
            Text(
                text = "Downloaded formats",
                style = MaterialTheme.typography.labelMedium.copy(color = MediaNestColors.Accent)
            )
            Spacer(Modifier.height(MediaNestSpacing.ItemGap))
            existingDownloads.forEach { dl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = MediaNestSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = dl.quality,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MediaNestColors.TextPrimary
                            ).tabular()
                        )
                        Text(
                            text = "Status: ${dl.status}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (dl.status == DownloadStatus.COMPLETED) MediaNestColors.Success else MediaNestColors.Accent
                            )
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)) {
                        if (dl.format == "video" && dl.status == DownloadStatus.COMPLETED) {
                            IconButton(onClick = { onExtractAudio(dl) }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_music), contentDescription = "Extract Audio", tint = MediaNestColors.Accent)
                            }
                        }
                        IconButton(onClick = { onDelete(dl) }) {
                            Icon(painter = painterResource(R.drawable.ic_mn_trash), contentDescription = "Delete", tint = MediaNestColors.Destructive)
                        }
                    }
                }
            }
            Spacer(Modifier.height(MediaNestSpacing.md))
            Box(modifier = Modifier.fillMaxWidth().height(MediaNestSizes.Hairline).background(MediaNestColors.Border))
            Spacer(Modifier.height(MediaNestSpacing.md))
        }

        // Available Streams Section
        Text(
            text = "Available qualities",
            style = MaterialTheme.typography.labelMedium.copy(color = MediaNestColors.Accent)
        )
        Spacer(Modifier.height(MediaNestSpacing.ItemGap))

        if (isFetching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MediaNestSpacing.SectionGap),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MediaNestColors.Accent, modifier = Modifier.size(MediaNestSizes.RowCompact))
            }
        } else {
            val sources = fetchedVideoInfo?.streamSources ?: video.streamSources
            if (sources.isEmpty()) {
                // Fallback default stream list
                val defaultQualities = listOf("1080p", "720p", "480p", "360p", "Audio")
                defaultQualities.forEach { q ->
                    val isAudio = q == "Audio"
                    val mockSource = StreamSource(
                        url = "https://www.youtube.com/watch?v=${video.videoId}",
                        format = if (isAudio) "audio" else "video",
                        quality = if (isAudio) "128kbps (opus)" else q,
                        mimeType = "",
                        codec = if (isAudio) "opus" else "vp9",
                        contentLength = null
                    )
                    StreamRowButton(
                        source = mockSource,
                        durationSec = video.durationSeconds,
                        onClick = { onEnqueue(mockSource) }
                    )
                }
            } else {
                sources.forEach { stream ->
                    StreamRowButton(
                        source = stream,
                        durationSec = video.durationSeconds,
                        onClick = { onEnqueue(stream) }
                    )
                }
            }
        }
    }
}

@Composable
fun StreamRowButton(
    source: StreamSource,
    durationSec: Long,
    onClick: () -> Unit
) {
    val isAudio = source.format.contains("audio", ignoreCase = true)
    val sizeText = source.contentLength?.let {
        Formatter.formatShortFileSize(LocalContext.current, it)
    } ?: run {
        val estBitrate = when (source.quality) {
            "1080p" -> 4500000L
            "720p" -> 2500000L
            "480p" -> 1200000L
            "360p" -> 800000L
            else -> 128000L
        }
        val bytes = (durationSec * estBitrate) / 8
        Formatter.formatShortFileSize(LocalContext.current, bytes)
    }

    Surface(
        shape = MediaNestShapes.Card,
        color = MediaNestColors.Card,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MediaNestSpacing.xs)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MediaNestSpacing.ControlHorizontal, vertical = MediaNestSpacing.ControlVertical),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.InlineGap)
            ) {
                Icon(
                    painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                    contentDescription = null,
                    tint = MediaNestColors.Accent,
                    modifier = Modifier.size(MediaNestIconSize.Default)
                )
                Text(
                    text = if (isAudio) "Audio Only (${source.quality})" else "${source.quality} (${source.codec.ifBlank { "mp4" }})",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MediaNestColors.TextPrimary
                    ).tabular()
                )
            }
            Text(
                text = sizeText,
                style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary).tabular()
            )
        }
    }
}

@Composable
fun MoveToFolderSheetContent(
    video: ExtractedVideoInfo,
    folders: List<FolderEntity>,
    onSelectFolder: (FolderEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MediaNestSpacing.xl, vertical = MediaNestSpacing.ItemGap)
            .padding(bottom = MediaNestSpacing.xxxl)
    ) {
        Text(
            text = "Move to Folder",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = MediaNestColors.TextPrimary
            )
        )
        Spacer(Modifier.height(MediaNestSpacing.xs))
        Text(
            text = video.title,
            style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(MediaNestSpacing.GroupGap))

        if (folders.isEmpty()) {
            Surface(
                shape = MediaNestShapes.Card,
                color = MediaNestColors.Card,
                border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(MediaNestSpacing.CardPaddingFeatured),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_folder),
                        contentDescription = null,
                        tint = MediaNestColors.Accent,
                        modifier = Modifier.size(MediaNestIconSize.EmptyState)
                    )
                    Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                    Text(
                        text = "No folders found",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MediaNestColors.TextPrimary
                        )
                    )
                    Text(
                        text = "Create folders in the Collections tab first",
                        style = MaterialTheme.typography.labelSmall.copy(color = MediaNestColors.TextSecondary)
                    )
                }
            }
        } else {
            folders.forEach { folder ->
                Surface(
                    shape = MediaNestShapes.Card,
                    color = MediaNestColors.Card,
                    border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = MediaNestSpacing.xs)
                        .clickable { onSelectFolder(folder) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MediaNestSpacing.ControlHorizontal, vertical = MediaNestSpacing.ControlVertical),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_folder),
                                contentDescription = null,
                                tint = MediaNestColors.Accent,
                                modifier = Modifier.size(MediaNestIconSize.Default)
                            )
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MediaNestColors.TextPrimary
                                )
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_chevron_right),
                            contentDescription = null,
                            tint = MediaNestColors.TextSecondary,
                            modifier = Modifier.size(MediaNestIconSize.Small)
                        )
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Backwards-Compatible Composables (for InlineSubscriptionScreen.kt and other callers)
// -----------------------------------------------------------------------------

@Composable
fun VideoResultCard(
    video: ExtractedVideoInfo,
    isFavorite: Boolean,
    folders: List<FolderEntity> = emptyList(),
    playbackProgressFraction: Float = 0f,
    watchCount: Int = 0,
    onSelectQuality: () -> Unit,
    onFavoriteToggle: ((ExtractedVideoInfo, Boolean) -> Unit)? = null,
    onMarkWatched: () -> Unit = {},
    fullTitles: Boolean = LocalFullTitles.current
) {
    HomeMediaRow(
        video = video,
        isFavorite = isFavorite,
        playbackProgressFraction = playbackProgressFraction,
        watchCount = watchCount,
        onClick = onSelectQuality,
        onFavoriteToggle = { onFavoriteToggle?.invoke(video, !isFavorite) },
        onMoreClick = onSelectQuality,
        fullTitles = fullTitles
    )
}

@Composable
fun VideoListItem(
    video: ExtractedVideoInfo,
    isFavorite: Boolean,
    folders: List<FolderEntity> = emptyList(),
    playbackProgressFraction: Float = 0f,
    watchCount: Int = 0,
    onClick: () -> Unit,
    showChannelName: Boolean = true,
    onFavoriteToggle: ((ExtractedVideoInfo, Boolean) -> Unit)? = null,
    onMoveToFolder: ((ExtractedVideoInfo) -> Unit)? = null,
    onDownloadClick: ((String) -> Unit)? = null,
    downloadMenuContent: (@Composable () -> Unit)? = null,
    serialNumber: Int? = null,
    onMarkWatched: () -> Unit = {},
    fullTitles: Boolean = LocalFullTitles.current
) {
    HomeMediaRow(
        video = video,
        serialNumber = serialNumber,
        isFavorite = isFavorite,
        playbackProgressFraction = playbackProgressFraction,
        watchCount = watchCount,
        onClick = onClick,
        onFavoriteToggle = { onFavoriteToggle?.invoke(video, !isFavorite) },
        onMoreClick = { onDownloadClick?.invoke(video.videoId) },
        fullTitles = fullTitles
    )
}
