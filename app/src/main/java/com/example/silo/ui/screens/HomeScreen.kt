package com.example.silo.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import com.example.silo.ui.components.FullWidthBanner
import com.example.silo.ui.components.SiloButton
import com.example.silo.ui.components.SiloButtonSize
import com.example.silo.ui.components.SiloButtonVariant
import com.example.silo.ui.components.SiloSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.silo.R
import com.example.silo.ui.components.RemoveContinueWatchingDialog
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.local.entity.FolderEntity
import com.example.silo.data.local.entity.HistoryEntity
import com.example.silo.data.local.entity.LinkHistoryEntity
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.model.ExtractedPlaylistInfo
import com.example.silo.data.model.ExtractedVideoInfo
import com.example.silo.data.model.StreamSource
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.ui.viewmodel.ViewMode
import com.example.silo.ui.components.CardDateMode
import com.example.silo.ui.components.ChannelOrPlaylistAvatar
import com.example.silo.ui.components.EndOfListIndicator
import com.example.silo.ui.components.FullTitlesToggle
import com.example.silo.ui.components.LoadingState
import com.example.silo.ui.components.LocalFullTitles
import com.example.silo.ui.components.SiloChip
import com.example.silo.ui.components.SiloIconButton
import com.example.silo.ui.components.SiloIconButtonSize
import com.example.silo.ui.components.SiloSnackbarHost
import com.example.silo.ui.components.SiloTopAppBar
import com.example.silo.ui.components.NotificationBellAction
import com.example.silo.ui.components.QuickDownloadMenu
import com.example.silo.ui.components.ThumbnailSelectionOverlay
import com.example.silo.ui.components.UnifiedVideoCard
import com.example.silo.ui.components.UnifiedVideoRow
import com.example.silo.ui.components.VideoCardConfig
import com.example.silo.ui.components.WatchCountDialog
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloMotion
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils
import com.example.silo.ui.viewmodel.HomeUiState
import com.example.silo.ui.viewmodel.HomeViewModel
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
    var continueWatchingToRemove by remember { mutableStateOf<VideoEntity?>(null) }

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
    var isHistorySelectionMode by remember { mutableStateOf(false) }
    var selectedHistoryUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteHistoryDialog by remember { mutableStateOf(false) }

    val toggleHistorySelection: (String) -> Unit = { url ->
        val next = if (selectedHistoryUrls.contains(url)) selectedHistoryUrls - url else selectedHistoryUrls + url
        selectedHistoryUrls = next
        if (next.isEmpty()) {
            isHistorySelectionMode = false
        }
    }
    val enterHistorySelectionWith: (String) -> Unit = { url ->
        isHistorySelectionMode = true
        selectedHistoryUrls = selectedHistoryUrls + url
    }
    val clearHistorySelection: () -> Unit = {
        isHistorySelectionMode = false
        selectedHistoryUrls = emptySet()
    }

    BackHandler(enabled = isHistorySelectionMode) {
        clearHistorySelection()
    }

    DisposableEffect(Unit) {
        onDispose {
            isHistorySelectionMode = false
            selectedHistoryUrls = emptySet()
        }
    }

    LaunchedEffect(uiState, selectedFormatFilter) {
        if (uiState !is HomeUiState.Idle) {
            clearHistorySelection()
        }
    }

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
            clearHistorySelection()
            showBatchDeleteHistoryDialog = false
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

    val filteredHistoryForBar = remember(linkHistory, selectedFormatFilter) {
        val current = linkHistory ?: emptyList()
        when (selectedFormatFilter) {
            "Videos" -> current.filter { it.linkType.equals("VIDEO", ignoreCase = true) }
            "Audio" -> current.filter { it.linkType.equals("AUDIO", ignoreCase = true) }
            else -> current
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
        bottomBar = {
            if (isHistorySelectionMode && uiState is HomeUiState.Idle) {
                val allUrls = filteredHistoryForBar.map { it.url }
                val isAllSelected = allUrls.isNotEmpty() && selectedHistoryUrls.containsAll(allUrls)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.sm),
                    shape = SiloShapes.Hero,
                    color = SiloColors.Raised,
                    border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                    shadowElevation = SiloSpacing.sm
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SiloSpacing.CardPadding, vertical = SiloSpacing.CardPaddingCompact),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Text(
                                text = "${selectedHistoryUrls.size} selected",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ).tabular()
                            )
                            SiloChip(
                                label = if (isAllSelected) "Deselect" else "Select All",
                                selected = isAllSelected,
                                onClick = {
                                    if (isAllSelected) {
                                        clearHistorySelection()
                                    } else {
                                        selectedHistoryUrls = allUrls.toSet()
                                    }
                                },
                                shape = SiloShapes.Chip
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SiloIconButton(
                                onClick = { showBatchDeleteHistoryDialog = true },
                                size = SiloIconButtonSize.Small,
                                enabled = selectedHistoryUrls.isNotEmpty(),
                                tint = SiloColors.Destructive,
                                contentDescription = "Delete selected history items"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_trash),
                                    contentDescription = null,
                                    tint = if (selectedHistoryUrls.isNotEmpty()) SiloColors.Destructive else SiloColors.Destructive.copy(alpha = 0.4f),
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                            SiloIconButton(
                                onClick = clearHistorySelection,
                                size = SiloIconButtonSize.Small,
                                contentDescription = "Cancel selection"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_close),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        }
                    }
                }
            }
        },
        containerColor = SiloColors.Background,
        contentColor = SiloColors.TextPrimary,
        snackbarHost = { SiloSnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        val currentHistory = linkHistory
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = SiloSpacing.ListBottomClearance)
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
                    modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap),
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
                Box(modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap)) {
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
                                    .padding(vertical = SiloSpacing.xs)
                            ) {
                                SectionHeader(
                                    title = "Continue watching",
                                    modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.xs)
                                )
                                Spacer(Modifier.height(SiloSpacing.ItemGap))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = SiloSpacing.ScreenHorizontal)
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                                                onRemove = { continueWatchingToRemove = vEntity },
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
                        ExtractionLoadingView(modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap))
                    }
                }

                is HomeUiState.Error -> {
                    item {
                        Surface(
                            shape = SiloShapes.Hero,
                            color = SiloColors.Raised,
                            border = BorderStroke(SiloSizes.Hairline, SiloColors.Destructive.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap)
                        ) {
                            Row(
                                modifier = Modifier.padding(SiloSpacing.CardPadding),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_warning),
                                    contentDescription = "Error",
                                    tint = SiloColors.Destructive,
                                    modifier = Modifier.size(SiloIconSize.Nav)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Extraction error",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = SiloColors.TextPrimary
                                        )
                                    )
                                    Spacer(Modifier.height(SiloSpacing.xs))
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall.copy(color = SiloColors.TextSecondary)
                                    )
                                }
                                TextButton(onClick = { viewModel.resetState() }) {
                                    Text("Dismiss", color = SiloColors.Accent)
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

                        Column(modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap)) {
                            SectionHeader(
                                title = "Extracted Video",
                                actionText = "Play Video",
                                onActionClick = { onVideoSelected(state.video.videoId) }
                            )
                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                            if (viewMode == ViewMode.GRID) {
                                UnifiedVideoCard(
                                    title = state.video.title,
                                    serialNumber = 1,
                                    channelName = state.video.channelName,
                                    thumbnailUrl = state.video.thumbnailUrl,
                                    durationSeconds = state.video.durationSeconds,
                                    uploadDate = state.video.uploadDate,
                                    lastWatchedAt = history?.playedAt,
                                    dateMode = CardDateMode.PUBLISHED,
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
                                    lastWatchedAt = history?.playedAt,
                                    dateMode = CardDateMode.PUBLISHED,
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
                            modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap)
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
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.xs),
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                                            lastWatchedAt = history?.playedAt,
                                            dateMode = CardDateMode.PUBLISHED,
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

                            Box(modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.xs)) {
                                UnifiedVideoRow(
                                    title = video.title,
                                    serialNumber = index + 1,
                                    channelName = video.channelName,
                                    thumbnailUrl = video.thumbnailUrl,
                                    durationSeconds = video.durationSeconds,
                                    uploadDate = video.uploadDate,
                                    lastWatchedAt = history?.playedAt,
                                    dateMode = CardDateMode.PUBLISHED,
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
                                CircularProgressIndicator(color = SiloColors.Accent, modifier = Modifier.size(32.dp))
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
                            modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap)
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
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.xs),
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                                            lastWatchedAt = history?.playedAt,
                                            dateMode = CardDateMode.PUBLISHED,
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

                            Box(modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.xs)) {
                                UnifiedVideoRow(
                                    title = video.title,
                                    serialNumber = index + 1,
                                    channelName = video.channelName,
                                    thumbnailUrl = video.thumbnailUrl,
                                    durationSeconds = video.durationSeconds,
                                    uploadDate = video.uploadDate,
                                    lastWatchedAt = history?.playedAt,
                                    dateMode = CardDateMode.PUBLISHED,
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
                                    .padding(vertical = SiloSpacing.GroupGap),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = SiloColors.Accent, modifier = Modifier.size(SiloSizes.RowCompact))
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
                        LoadingState(modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal))
                    }
                } else {
                    val filteredHistory = when (selectedFormatFilter) {
                        "Videos" -> currentHistory.filter { it.linkType.equals("VIDEO", ignoreCase = true) }
                        "Audio" -> currentHistory.filter { it.linkType.equals("AUDIO", ignoreCase = true) }
                        else -> currentHistory
                    }

                    item {
                        Spacer(Modifier.height(SiloSpacing.GroupGap))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SiloSpacing.ScreenHorizontal),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "History",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                            if (filteredHistory.isNotEmpty() && !isHistorySelectionMode) {
                                Row(
                                    modifier = Modifier
                                        .clip(SiloShapes.Control)
                                        .clickable { showClearHistoryDialog = true }
                                        .padding(horizontal = SiloSpacing.sm, vertical = SiloSpacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_trash),
                                        contentDescription = null,
                                        tint = SiloColors.Destructive,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                    Text(
                                        text = "Clear all",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = SiloColors.Destructive
                                        )
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(SiloSpacing.ItemGap))
                    }

                    if (filteredHistory.isEmpty()) {
                        item {
                            Surface(
                                shape = SiloShapes.Hero,
                                color = SiloColors.Card,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.ItemGap)
                            ) {
                                Column(
                                    modifier = Modifier.padding(SiloSpacing.SectionGap),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_history),
                                        contentDescription = null,
                                        tint = SiloColors.Accent.copy(alpha = 0.7f),
                                        modifier = Modifier.size(SiloIconSize.EmptyState)
                                    )
                                    Spacer(Modifier.height(SiloSpacing.md))
                                    Text(
                                        text = "No link history",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = SiloColors.TextPrimary
                                        )
                                    )
                                    Spacer(Modifier.height(SiloSpacing.xs))
                                    Text(
                                        text = "Links you extract will appear here for quick re-load",
                                        style = MaterialTheme.typography.bodySmall.copy(color = SiloColors.TextSecondary)
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredHistory, key = { "history_${it.url}" }) { item ->
                            Box(modifier = Modifier.padding(horizontal = SiloSpacing.ScreenHorizontal, vertical = SiloSpacing.xs)) {
                                LinkHistoryItemRow(
                                    item = item,
                                    fullTitles = fullTitlesHome,
                                    isSelectionMode = isHistorySelectionMode,
                                    isSelected = selectedHistoryUrls.contains(item.url),
                                    onClick = {
                                        if (isHistorySelectionMode) {
                                            toggleHistorySelection(item.url)
                                        } else {
                                            copyUrlWithFeedback(item.url)
                                        }
                                    },
                                    onLongClick = { enterHistorySelectionWith(item.url) },
                                    onToggleSelection = { toggleHistorySelection(item.url) },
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
            shape = SiloShapes.Sheet,
            containerColor = SiloColors.Raised,
            contentColor = SiloColors.TextPrimary,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = SiloSpacing.md)
                        .size(width = SiloSpacing.section, height = SiloSpacing.xs)
                        .background(SiloColors.Border, CircleShape)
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
            shape = SiloShapes.Sheet,
            containerColor = SiloColors.Raised,
            contentColor = SiloColors.TextPrimary,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = SiloSpacing.md)
                        .size(width = SiloSpacing.section, height = SiloSpacing.xs)
                        .background(SiloColors.Border, CircleShape)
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
            shape = SiloShapes.Sheet,
            containerColor = SiloColors.Raised,
            contentColor = SiloColors.TextPrimary,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = SiloSpacing.md)
                        .size(width = SiloSpacing.section, height = SiloSpacing.xs)
                        .background(SiloColors.Border, CircleShape)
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
            containerColor = SiloColors.Raised,
            title = {
                Text(
                    text = "Delete history item",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    )
                )
            },
            text = {
                Text(
                    text = "Remove this link from your history?",
                    style = MaterialTheme.typography.bodyMedium.copy(color = SiloColors.TextSecondary)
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
                    Text("Delete", color = SiloColors.Destructive, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { historyItemToDelete = null }) {
                    Text("Cancel", color = SiloColors.TextSecondary)
                }
            }
        )
    }

    continueWatchingToRemove?.let { target ->
        RemoveContinueWatchingDialog(
            videoTitle = target.title,
            onDismiss = { continueWatchingToRemove = null },
            onConfirm = { alsoRemoveFromHistory ->
                viewModel.removeFromContinueWatching(target.id, alsoRemoveFromHistory)
                continueWatchingToRemove = null
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (alsoRemoveFromHistory) "Removed from Continue Watching & History"
                        else "Removed from Continue Watching"
                    )
                }
            }
        )
    }

    // 5. Clear All History Dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = SiloColors.Raised,
            title = {
                Text(
                    text = "Clear link history",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    )
                )
            },
            text = {
                Text(
                    text = "Remove all link history entries? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = SiloColors.TextSecondary)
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
                    Text("Clear all", color = SiloColors.Destructive, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = SiloColors.TextSecondary)
                }
            }
        )
    }

    // 6. Batch Delete History Dialog
    if (showBatchDeleteHistoryDialog) {
        val count = selectedHistoryUrls.size
        AlertDialog(
            onDismissRequest = { showBatchDeleteHistoryDialog = false },
            containerColor = SiloColors.Raised,
            title = {
                Text(
                    text = "Delete $count ${if (count == 1) "history item" else "history items"}?",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    ).tabular()
                )
            },
            text = {
                Text(
                    text = "Remove the selected links from your history?",
                    style = MaterialTheme.typography.bodyMedium.copy(color = SiloColors.TextSecondary)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteHistoryItems(selectedHistoryUrls.toList())
                        clearHistorySelection()
                        showBatchDeleteHistoryDialog = false
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Removed $count ${if (count == 1) "history item" else "history items"}")
                        }
                    }
                ) {
                    Text("Delete", color = SiloColors.Destructive, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteHistoryDialog = false }) {
                    Text("Cancel", color = SiloColors.TextSecondary)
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
            containerColor = SiloColors.Raised,
            title = {
                Text(
                    text = "Download All by Resolution",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.xs)) {
                    Text(
                        text = "Select target resolution/format:",
                        style = MaterialTheme.typography.bodySmall.copy(color = SiloColors.TextSecondary)
                    )
                    Spacer(Modifier.height(SiloSpacing.ItemGap))
                    qualities.forEach { quality ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SiloShapes.Control)
                                .clickable { selectedQuality = quality }
                                .padding(vertical = SiloSpacing.ItemGap, horizontal = SiloSpacing.ItemGap)
                        ) {
                            RadioButton(
                                selected = (selectedQuality == quality),
                                onClick = { selectedQuality = quality },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = SiloColors.Accent,
                                    unselectedColor = SiloColors.TextSecondary
                                )
                            )
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                            Icon(
                                painter = painterResource(if (quality == "Audio") R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                                contentDescription = null,
                                tint = if (selectedQuality == quality) SiloColors.Accent else SiloColors.TextSecondary,
                                modifier = Modifier.size(SiloIconSize.Default)
                            )
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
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
                                    color = if (selectedQuality == quality) SiloColors.TextPrimary else SiloColors.TextSecondary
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
                    colors = ButtonDefaults.buttonColors(containerColor = SiloColors.Accent, contentColor = SiloColors.OnAccent),
                    shape = SiloShapes.Panel
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setBulkQualityDialogVisible(false) }) {
                    Text("Cancel", color = SiloColors.TextSecondary)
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
    SiloTopAppBar(
        title = "Silo",
        subtitle = "Offline Media Hub",
        modifier = modifier,
        titleContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = "Silo Icon",
                    modifier = Modifier
                        .size(SiloSpacing.section)
                        .clip(SiloShapes.Control)
                )
                Column {
                    Text(
                        text = "Silo",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = SiloColors.TextPrimary
                        )
                    )
                    Text(
                        text = "Offline Media Hub",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = SiloColors.TextSecondary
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
                    tint = SiloColors.TextPrimary
                )
            }
            NotificationBellAction(onClick = onNotificationsClick)
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueWatchingCard(
    video: VideoEntity,
    history: HistoryEntity,
    isAudio: Boolean,
    progressFraction: Float,
    posSec: Long,
    onClick: () -> Unit,
    onRemove: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        shape = SiloShapes.Hero,
        color = SiloColors.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = modifier
            .width(220.dp)
            .clip(SiloShapes.Hero)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onRemove
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(SiloSpacing.sm),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                // 16:9 Thumbnail Preview with Type Badge, Centered Play Overlay & YouTube Red Progress Strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(SiloShapes.Chip)
                        .background(SiloColors.PlayerSurface)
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
                                    modifier = Modifier.size(SiloSizes.RowCompact),
                                    color = SiloColors.Accent,
                                    strokeWidth = 3.dp
                                )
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
                            .padding(SiloSpacing.xs)
                            .background(SiloColors.PlayerSurface.copy(alpha = 0.75f), SiloShapes.Keycap)
                            .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                    ) {
                        Icon(
                            painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                            contentDescription = if (isAudio) "Audio" else "Video",
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }

                    // Top-Right Remove from Continue Watching button
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(SiloSpacing.xs)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(SiloColors.PlayerSurface.copy(alpha = 0.78f))
                            .clickable(onClick = onRemove),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_close),
                            contentDescription = "Remove from continue watching",
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    // Centered Play Button Overlay
                    Box(
                        modifier = Modifier
                            .size(SiloSizes.RowDefault)
                            .align(Alignment.Center)
                            .background(SiloColors.PlayerSurface.copy(alpha = 0.8f), CircleShape)
                            .border(SiloSizes.Hairline, SiloColors.GlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_play),
                            contentDescription = "Resume",
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                    }

                    // Bottom-Right Position Badge
                    if (posSec > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = SiloSpacing.xs, end = SiloSpacing.xs)
                                .background(SiloColors.PlayerSurface.copy(alpha = 0.8f), SiloShapes.Keycap)
                                .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                        ) {
                            Text(
                                text = UiUtils.formatDuration(posSec),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = SiloColors.TextPrimary,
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
                                .background(SiloColors.ProgressTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .background(SiloColors.YouTubeRed)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(SiloSpacing.ItemGap))

                // Video Title
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Channel / Meta line
            Text(
                text = if (posSec > 0) "Left off at ${UiUtils.formatDuration(posSec)}" else video.channelName,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = SiloColors.TextSecondary
                ).tabular(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = SiloSpacing.xxs)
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
        shape = SiloShapes.Panel,
        color = SiloColors.Raised,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SiloSpacing.CardPaddingFeatured)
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
                                color = SiloColors.Accent
                            )
                        )
                        Spacer(Modifier.height(SiloSpacing.xs))
                        Text(
                            text = "Silo",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextPrimary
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
                Spacer(Modifier.height(SiloSpacing.xs))
                Text(
                    text = "Download, organize and play your YouTube library — even offline.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SiloColors.TextSecondary
                    )
                )

                Spacer(Modifier.height(SiloSpacing.GroupGap))

                // Quick-Paste & Search Pill
                QuickPasteSearchPill(
                    value = urlValue,
                    onValueChange = onUrlChange,
                    onExtractClick = onExtractClick,
                    isLoading = isLoading
                )

                if (showClear && onClearAll != null) {
                    Spacer(Modifier.height(SiloSpacing.ItemGap))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Row(
                            modifier = Modifier
                                .clip(SiloShapes.Control)
                                .clickable { onClearAll() }
                                .padding(horizontal = SiloSpacing.sm, vertical = SiloSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_close),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                            Text(
                                "Clear",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.Accent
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
            color = SiloColors.Card,
            border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .height(SiloSizes.ButtonHero)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = SiloSpacing.lg, end = SiloSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_youtube),
                    contentDescription = null,
                    tint = SiloColors.YouTubeRed,
                    modifier = Modifier.size(SiloIconSize.Action)
                )
                Spacer(Modifier.width(SiloSpacing.InlineGap))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = "Search or paste URL...",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = SiloColors.TextSecondary.copy(alpha = 0.75f)
                            )
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = SiloColors.TextPrimary
                        ),
                        cursorBrush = SolidColor(SiloColors.Accent),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { onExtractClick() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (value.isNotEmpty()) {
                    Spacer(Modifier.width(SiloSpacing.xs))
                    IconButton(
                        onClick = { onValueChange("") },
                        modifier = Modifier.size(SiloSizes.RowCompact)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_close),
                            contentDescription = "Clear",
                            tint = SiloColors.TextSecondary,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(SiloSpacing.md))

        // Row 2: Balanced Action Row — compact secondary Paste + dominant solid Extract
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SiloButton(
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
                variant = SiloButtonVariant.Secondary,
                size = SiloButtonSize.Standard,
                shape = CircleShape,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_paste),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(SiloSizes.ButtonDefault)
            )

            SiloButton(
                onClick = onExtractClick,
                enabled = !isLoading,
                variant = SiloButtonVariant.Primary,
                size = SiloButtonSize.Standard,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1.75f)
                    .height(SiloSizes.ButtonDefault)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = SiloColors.OnAccent,
                        modifier = Modifier.size(SiloIconSize.Small),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                    Text(
                        text = "Extracting…",
                        style = SiloButtonSize.Standard.textStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_extract),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                    Text(
                        text = "Extract",
                        style = SiloButtonSize.Standard.textStyle,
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
        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
    ) {
        filters.forEach { (id, label, iconRes) ->
            val isSelected = selectedFilter == id
            Surface(
                shape = SiloShapes.Panel,
                color = if (isSelected) SiloColors.AccentDeep else SiloColors.Card,
                border = BorderStroke(
                    SiloSizes.Hairline,
                    if (isSelected) SiloColors.AccentDeep else SiloColors.Border
                ),
                modifier = Modifier
                    .height(SiloSizes.ButtonCompact)
                    .clickable { onFilterSelected(id) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = SiloSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                ) {
                    if (iconRes != null) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (isSelected) SiloColors.TextPrimary else SiloColors.TextSecondary,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) SiloColors.TextPrimary else SiloColors.TextSecondary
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
    actionColor: Color = SiloColors.Accent,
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
                color = SiloColors.TextPrimary
            )
        )

        if (actionText != null && onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(SiloShapes.Control)
                    .clickable { onActionClick() }
                    .padding(horizontal = SiloSpacing.sm, vertical = SiloSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
            ) {
                if (actionIconRes != null) {
                    Icon(
                        painter = painterResource(actionIconRes),
                        contentDescription = null,
                        tint = actionColor,
                        modifier = Modifier.size(SiloIconSize.Small)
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
                        modifier = Modifier.size(SiloIconSize.Small)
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
        shape = SiloShapes.Panel,
        color = SiloColors.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(SiloSpacing.CardPadding)) {
            // Cover Image
            val coverUrl = UiUtils.upgradePlaylistThumbnail(playlist.thumbnailUrl, playlist.videos.firstOrNull()?.thumbnailUrl)
            if (!coverUrl.isNullOrBlank()) {
                FullWidthBanner(
                    model = coverUrl,
                    contentDescription = playlist.name,
                    cornerRadius = SiloSpacing.md
                )
                Spacer(Modifier.height(SiloSpacing.md))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Playlist",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = SiloColors.Accent
                        )
                    )
                    Spacer(Modifier.height(SiloSpacing.xxs))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = SiloColors.TextPrimary
                        )
                    )
                }
                IconButton(
                    onClick = onCopyLink,
                    modifier = Modifier.size(SiloSizes.RowDefault)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_copy),
                        contentDescription = "Copy link",
                        tint = SiloColors.TextSecondary,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
            }
            Spacer(Modifier.height(SiloSpacing.xxs))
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
                style = MaterialTheme.typography.bodySmall.copy(color = SiloColors.TextSecondary).tabular()
            )

            if (!description.isNullOrBlank()) {
                Spacer(Modifier.height(SiloSpacing.xs))
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary.copy(alpha = 0.8f)),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(SiloSpacing.md))

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
            ) {
                Button(
                    onClick = onToggleSave,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) SiloColors.Raised else SiloColors.Accent,
                        contentColor = if (isSaved) SiloColors.TextPrimary else SiloColors.OnAccent
                    ),
                    shape = SiloShapes.Panel,
                    modifier = Modifier.weight(1f).height(SiloSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(if (isSaved) R.drawable.ic_mn_check else R.drawable.ic_mn_playlist),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                    Spacer(Modifier.width(SiloSpacing.xs))
                    Text(
                        text = if (isSaved) "Saved" else "Add to Playlist",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Button(
                    onClick = onDownloadAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SiloColors.AccentDeep,
                        contentColor = SiloColors.TextPrimary
                    ),
                    shape = SiloShapes.Panel,
                    modifier = Modifier.weight(1f).height(SiloSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_download),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                    Spacer(Modifier.width(SiloSpacing.xs))
                    Text(
                        text = "Download All",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            Spacer(Modifier.height(SiloSpacing.md))

            // Show Shorts Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show Shorts",
                    style = MaterialTheme.typography.bodySmall.copy(color = SiloColors.TextSecondary)
                )
                SiloSwitch(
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
    channel: com.example.silo.data.model.ChannelInfo,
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
        shape = SiloShapes.Panel,
        color = SiloColors.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(SiloSpacing.CardPadding)) {
            // Channel Banner (only if real banner exists)
            val bannerUrl = channel.bannerUrl?.takeIf { it.isNotBlank() && it != channel.avatarUrl }
            if (!bannerUrl.isNullOrBlank()) {
                FullWidthBanner(
                    model = UiUtils.upgradeBannerUrl(bannerUrl),
                    contentDescription = "Channel Banner",
                    cornerRadius = SiloSpacing.md
                )
                Spacer(Modifier.height(SiloSpacing.md))
            }

            // Channel Avatar & Title Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                            color = SiloColors.Accent
                        )
                    )
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = SiloColors.TextPrimary
                        )
                    )
                    val videoCountText = if (hasMore) {
                        "Videos: ${channel.uploads.size} loaded • Scroll to load more"
                    } else {
                        "Videos: ${channel.uploads.size}"
                    }
                    Text(
                        text = videoCountText,
                        style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary).tabular()
                    )
                }

                IconButton(
                    onClick = onCopyLink,
                    modifier = Modifier.size(SiloSizes.RowDefault)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_copy),
                        contentDescription = "Copy link",
                        tint = SiloColors.TextSecondary,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
            }

            if (!channel.description.isNullOrBlank() && channel.description != "Offline Fallback") {
                Spacer(Modifier.height(SiloSpacing.ItemGap))
                Text(
                    text = channel.description,
                    style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary.copy(alpha = 0.8f)),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(SiloSpacing.md))

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
            ) {
                Button(
                    onClick = onToggleSubscribe,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSubscribed) SiloColors.Raised else SiloColors.YouTubeRed,
                        contentColor = SiloColors.TextPrimary
                    ),
                    shape = SiloShapes.Panel,
                    modifier = Modifier.weight(1f).height(SiloSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(if (isSubscribed) R.drawable.ic_mn_check else R.drawable.ic_mn_youtube),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                    Spacer(Modifier.width(SiloSpacing.xs))
                    Text(
                        text = if (isSubscribed) "Subscribed" else "Subscribe",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Button(
                    onClick = onDownloadAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SiloColors.AccentDeep,
                        contentColor = SiloColors.TextPrimary
                    ),
                    shape = SiloShapes.Panel,
                    modifier = Modifier.weight(1f).height(SiloSizes.ButtonCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_download),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                    Spacer(Modifier.width(SiloSpacing.xs))
                    Text(
                        text = "Download All",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            Spacer(Modifier.height(SiloSpacing.md))

            // Show Shorts Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show Shorts",
                    style = MaterialTheme.typography.bodySmall.copy(color = SiloColors.TextSecondary)
                )
                SiloSwitch(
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
        shape = SiloShapes.Hero,
        color = SiloColors.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SiloSpacing.CardPaddingCompact),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 16:9 Thumbnail with nested radius, duration badge, progress strip
            Box(
                modifier = Modifier
                    .width(116.dp)
                    .aspectRatio(16f / 9f)
                    .clip(SiloShapes.Keycap)
                    .background(SiloColors.PlayerSurface)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    placeholder = ColorPainter(SiloColors.ThumbnailPlaceholder),
                    error = ColorPainter(SiloColors.ThumbnailPlaceholder),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-Left Media Type Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(SiloSpacing.xs)
                        .background(SiloColors.PlayerSurface.copy(alpha = 0.7f), SiloShapes.Keycap)
                        .padding(SiloSpacing.xxs)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_video),
                        contentDescription = null,
                        tint = SiloColors.TextPrimary,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }

                // Bottom-Left Watch Count Badge
                if (watchCount > 0) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(SiloSpacing.xs)
                            .background(SiloColors.PlayerSurface.copy(alpha = 0.8f), SiloShapes.Keycap)
                            .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xxs)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_eye),
                            contentDescription = null,
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                        Text(
                            text = "$watchCount",
                            style = TextStyle(fontSize = 9.sp, color = SiloColors.TextPrimary, fontWeight = FontWeight.SemiBold).tabular()
                        )
                    }
                }

                // Bottom-Right Duration Badge
                if (video.durationSeconds > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(SiloSpacing.xs)
                            .background(SiloColors.PlayerSurface.copy(alpha = 0.8f), SiloShapes.Keycap)
                            .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                    ) {
                        Text(
                            text = UiUtils.formatDuration(video.durationSeconds),
                            style = TextStyle(fontSize = 9.sp, color = SiloColors.TextPrimary, fontWeight = FontWeight.Medium).tabular()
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
                            .background(SiloColors.ProgressTrack)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(playbackProgressFraction.coerceIn(0f, 1f))
                                .height(2.dp)
                                .background(SiloColors.YouTubeRed)
                        )
                    }
                }
            }

            Spacer(Modifier.width(SiloSpacing.md))

            // Body Column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(
                        animationSpec = tween(
                            durationMillis = SiloMotion.DurationMedium,
                            easing = SiloMotion.EaseOut
                        )
                    )
            ) {
                val displayTitle = if (serialNumber != null) "$serialNumber. ${video.title}" else video.title

                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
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
                    Spacer(Modifier.height(SiloSpacing.xxs))
                    Text(
                        text = video.description,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = SiloColors.TextSecondary
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(SiloSpacing.xs))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (video.channelName.isNotBlank()) {
                        Text(
                            text = video.channelName,
                            style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary),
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
                                    color = SiloColors.TextSecondary.copy(alpha = 0.7f)
                                ).tabular(),
                                maxLines = if (isTitleExpanded) Int.MAX_VALUE else 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(SiloSpacing.xs))

            // Actions: Favorite & 3-dot More
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onFavoriteToggle,
                    modifier = Modifier.size(SiloSizes.RowCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_heart),
                        contentDescription = "Favorite",
                        tint = if (isFavorite) SiloColors.Accent else SiloColors.TextSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(SiloSizes.RowCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_more),
                        contentDescription = "More",
                        tint = SiloColors.TextSecondary,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkHistoryItemRow(
    item: LinkHistoryEntity,
    onClick: () -> Unit,
    onReExtract: () -> Unit,
    onDelete: () -> Unit,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: () -> Unit = {},
    onToggleSelection: () -> Unit = {},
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
        shape = SiloShapes.Card,
        color = SiloColors.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = modifier
            .fillMaxWidth()
            .clip(SiloShapes.Card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloSpacing.CardPaddingCompact, vertical = SiloSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(SiloSizes.RowDefault)
                    .clip(SiloShapes.Chip)
                    .background(SiloColors.Raised, SiloShapes.Chip)
                    .border(SiloSizes.Hairline, SiloColors.Border, SiloShapes.Chip),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(typeIconRes),
                    contentDescription = typeLabel,
                    tint = SiloColors.Accent,
                    modifier = Modifier.size(SiloIconSize.Default)
                )
                if (isSelectionMode) {
                    ThumbnailSelectionOverlay(
                        isSelected = isSelected,
                        onToggle = onToggleSelection
                    )
                }
            }

            Spacer(Modifier.width(SiloSpacing.md))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    ),
                    maxLines = if (isTitleExpanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = !isSelectionMode) { isTitleExpanded = !isTitleExpanded }
                )
                Spacer(Modifier.height(SiloSpacing.xxs))
                Text(
                    text = "$typeLabel · ${item.url}",
                    style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isSelectionMode) {
                IconButton(
                    onClick = onReExtract,
                    modifier = Modifier.size(SiloSizes.RowCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_play),
                        contentDescription = "Load",
                        tint = SiloColors.Accent,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(SiloSizes.RowCompact)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_trash),
                        contentDescription = "Delete",
                        tint = SiloColors.Destructive,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }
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
                color = SiloColors.Accent
            ),
            modifier = Modifier.padding(bottom = SiloSpacing.md)
        )
        CircularProgressIndicator(
            color = SiloColors.Accent,
            modifier = Modifier.size(SiloSizes.RowCompact),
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
            .padding(horizontal = SiloSpacing.xl, vertical = SiloSpacing.ItemGap)
            .padding(bottom = SiloSpacing.xxxl)
    ) {
        // Video Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                placeholder = ColorPainter(SiloColors.ThumbnailPlaceholder),
                error = ColorPainter(SiloColors.ThumbnailPlaceholder),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 64.dp, height = SiloSizes.RowDefault)
                    .clip(SiloShapes.Chip)
                    .background(SiloColors.PlayerSurface)
            )
            Spacer(Modifier.width(SiloSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.channelName,
                    style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(SiloSpacing.GroupGap))
        Box(modifier = Modifier.fillMaxWidth().height(SiloSizes.Hairline).background(SiloColors.Border))
        Spacer(Modifier.height(SiloSpacing.ItemGap))

        // Action Rows
        ActionRowItem(iconRes = R.drawable.ic_mn_play, title = "Play Video", onClick = onPlay)
        ActionRowItem(iconRes = R.drawable.ic_mn_download, title = "Download / Formats", onClick = onDownload)
        ActionRowItem(iconRes = R.drawable.ic_mn_folder, title = "Move to Folder", onClick = onMoveToFolder)
        ActionRowItem(iconRes = R.drawable.ic_mn_copy, title = "Copy link", onClick = onCopyLink)
        ActionRowItem(iconRes = R.drawable.ic_mn_eye, title = "Set as watched", onClick = onMarkWatched)
        ActionRowItem(
            iconRes = if (isFavorite) R.drawable.ic_mn_heart_filled else R.drawable.ic_mn_heart,
            title = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
            iconTint = if (isFavorite) SiloColors.Accent else SiloColors.TextPrimary,
            onClick = onToggleFavorite
        )
    }
}

@Composable
fun ActionRowItem(
    iconRes: Int,
    title: String,
    iconTint: Color = SiloColors.TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloShapes.Card)
            .clickable { onClick() }
            .padding(vertical = SiloSpacing.ControlVertical, horizontal = SiloSpacing.ItemGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(SiloIconSize.Action)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                color = SiloColors.TextPrimary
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
            .padding(horizontal = SiloSpacing.xl, vertical = SiloSpacing.ItemGap)
            .padding(bottom = SiloSpacing.xxxl)
    ) {
        Text(
            text = "Download Options",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = SiloColors.TextPrimary
            )
        )
        Spacer(Modifier.height(SiloSpacing.xs))
        Text(
            text = video.title,
            style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(SiloSpacing.md))

        // Existing Downloads Section
        if (existingDownloads.isNotEmpty()) {
            Text(
                text = "Downloaded formats",
                style = MaterialTheme.typography.labelMedium.copy(color = SiloColors.Accent)
            )
            Spacer(Modifier.height(SiloSpacing.ItemGap))
            existingDownloads.forEach { dl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = SiloSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = dl.quality,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextPrimary
                            ).tabular()
                        )
                        Text(
                            text = "Status: ${dl.status}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (dl.status == DownloadStatus.COMPLETED) SiloColors.Success else SiloColors.Accent
                            )
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)) {
                        if (dl.format == "video" && dl.status == DownloadStatus.COMPLETED) {
                            IconButton(onClick = { onExtractAudio(dl) }) {
                                Icon(painter = painterResource(R.drawable.ic_mn_music), contentDescription = "Extract Audio", tint = SiloColors.Accent)
                            }
                        }
                        IconButton(onClick = { onDelete(dl) }) {
                            Icon(painter = painterResource(R.drawable.ic_mn_trash), contentDescription = "Delete", tint = SiloColors.Destructive)
                        }
                    }
                }
            }
            Spacer(Modifier.height(SiloSpacing.md))
            Box(modifier = Modifier.fillMaxWidth().height(SiloSizes.Hairline).background(SiloColors.Border))
            Spacer(Modifier.height(SiloSpacing.md))
        }

        // Available Streams Section
        Text(
            text = "Available qualities",
            style = MaterialTheme.typography.labelMedium.copy(color = SiloColors.Accent)
        )
        Spacer(Modifier.height(SiloSpacing.ItemGap))

        if (isFetching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = SiloSpacing.SectionGap),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = SiloColors.Accent, modifier = Modifier.size(SiloSizes.RowCompact))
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
        shape = SiloShapes.Card,
        color = SiloColors.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = SiloSpacing.xs)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloSpacing.ControlHorizontal, vertical = SiloSpacing.ControlVertical),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
            ) {
                Icon(
                    painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                    contentDescription = null,
                    tint = SiloColors.Accent,
                    modifier = Modifier.size(SiloIconSize.Default)
                )
                Text(
                    text = if (isAudio) "Audio Only (${source.quality})" else "${source.quality} (${source.codec.ifBlank { "mp4" }})",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    ).tabular()
                )
            }
            Text(
                text = sizeText,
                style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary).tabular()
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
            .padding(horizontal = SiloSpacing.xl, vertical = SiloSpacing.ItemGap)
            .padding(bottom = SiloSpacing.xxxl)
    ) {
        Text(
            text = "Move to Folder",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = SiloColors.TextPrimary
            )
        )
        Spacer(Modifier.height(SiloSpacing.xs))
        Text(
            text = video.title,
            style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(SiloSpacing.GroupGap))

        if (folders.isEmpty()) {
            Surface(
                shape = SiloShapes.Card,
                color = SiloColors.Card,
                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPaddingFeatured),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_folder),
                        contentDescription = null,
                        tint = SiloColors.Accent,
                        modifier = Modifier.size(SiloIconSize.EmptyState)
                    )
                    Spacer(Modifier.height(SiloSpacing.ItemGap))
                    Text(
                        text = "No folders found",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = SiloColors.TextPrimary
                        )
                    )
                    Text(
                        text = "Create folders in the Collections tab first",
                        style = MaterialTheme.typography.labelSmall.copy(color = SiloColors.TextSecondary)
                    )
                }
            }
        } else {
            folders.forEach { folder ->
                Surface(
                    shape = SiloShapes.Card,
                    color = SiloColors.Card,
                    border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = SiloSpacing.xs)
                        .clickable { onSelectFolder(folder) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SiloSpacing.ControlHorizontal, vertical = SiloSpacing.ControlVertical),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_folder),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Default)
                            )
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_chevron_right),
                            contentDescription = null,
                            tint = SiloColors.TextSecondary,
                            modifier = Modifier.size(SiloIconSize.Small)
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
