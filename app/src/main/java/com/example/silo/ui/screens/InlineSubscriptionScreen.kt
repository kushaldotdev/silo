package com.example.silo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import com.example.silo.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import com.example.silo.ui.components.SiloSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.silo.data.model.ChannelInfo
import com.example.silo.data.model.ExtractedPlaylistInfo
import com.example.silo.data.model.ExtractedVideoInfo
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.ui.components.CardDateMode
import com.example.silo.ui.components.ChannelOrPlaylistAvatar
import com.example.silo.ui.components.GlassCard
import com.example.silo.ui.components.FullTitlesToggle
import com.example.silo.ui.components.FullWidthBanner
import com.example.silo.ui.components.LocalFullTitles
import com.example.silo.ui.components.SiloButton
import com.example.silo.ui.components.SiloButtonSize
import com.example.silo.ui.components.SiloButtonVariant
import com.example.silo.ui.components.SiloChip
import com.example.silo.ui.components.SiloIconButton
import com.example.silo.ui.components.SiloIconButtonSize
import com.example.silo.ui.components.SiloSnackbarHost
import com.example.silo.ui.components.SiloSortBottomSheet
import com.example.silo.ui.components.SiloSortOption
import com.example.silo.ui.components.SiloTopAppBar
import com.example.silo.ui.components.QuickDownloadMenu
import com.example.silo.ui.components.UnifiedVideoCard
import com.example.silo.ui.components.UnifiedVideoRow
import com.example.silo.ui.components.VideoCardConfig
import com.example.silo.ui.components.WatchCountDialog
import com.example.silo.ui.components.YoutubeSubscribeButton
import com.example.silo.ui.components.EndOfListIndicator
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.viewmodel.HomeUiState
import com.example.silo.ui.viewmodel.HomeViewModel
import com.example.silo.ui.viewmodel.SortCategory
import com.example.silo.ui.viewmodel.SortDirection
import com.example.silo.ui.viewmodel.ViewMode
import com.example.silo.ui.utils.UiUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InlineSubscriptionScreen(
    sourceType: String,
    sourceId: String,
    onBack: () -> Unit,
    onVideoClick: (String) -> Unit,
    onPlayFromList: (List<ExtractedVideoInfo>, startIndex: Int) -> Unit = { _, _ -> },
    viewModel: HomeViewModel = hiltViewModel()
) {
    BackHandler(enabled = true, onBack = onBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val showShorts by viewModel.showShorts.collectAsStateWithLifecycle()
    val favoriteVideoIds by viewModel.favoriteVideoIds.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val videoFolderMap by viewModel.videoFolderMap.collectAsStateWithLifecycle()
    val allDownloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val fetchingStreamsFor by viewModel.fetchingStreamsFor.collectAsStateWithLifecycle()
    val fetchedStreams by viewModel.fetchedStreams.collectAsStateWithLifecycle()
    val playbackHistory by viewModel.playbackHistory.collectAsStateWithLifecycle()
    val watchCounts by viewModel.watchCounts.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val showBulkQualityDialog by viewModel.showBulkQualityDialog.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val copyUrlWithFeedback: (String) -> Unit = { urlToCopy ->
        val copied = UiUtils.copyLink(context, urlToCopy)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(if (copied) "Link copied to clipboard" else "Failed to copy link")
        }
    }
    val listKey = if (sourceType.equals("playlist", ignoreCase = true)) {
        CollectionsPreferences.LIST_PLAYLISTS
    } else {
        CollectionsPreferences.LIST_CHANNELS
    }
    val collectionsPreferences = remember(context) { CollectionsPreferences(context.applicationContext) }
    val globalFullTitles by collectionsPreferences.fullTitles.collectAsStateWithLifecycle(
        initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES
    )
    var fullTitles by remember(listKey, globalFullTitles) { mutableStateOf(globalFullTitles) }

    var showMoveToFolderDialog by remember { mutableStateOf(false) }
    var videoToMove by remember { mutableStateOf<ExtractedVideoInfo?>(null) }
    var expandedDownloadVideoId by remember { mutableStateOf<String?>(null) }

    var showWatchCountDialog by remember { mutableStateOf(false) }
    var watchCountTargetVideoId by remember { mutableStateOf<String?>(null) }
    var watchCountTargetTitle by remember { mutableStateOf("") }
    var watchCountTargetInitialCount by remember { mutableStateOf(0) }

    var sortCategory by remember { mutableStateOf(SortCategory.DATE_PUBLISHED) }
    var sortDirection by remember { mutableStateOf(SortDirection.DESC) }
    var showSortSheet by remember { mutableStateOf(false) }

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedVideoIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchMoveToFolderDialog by remember { mutableStateOf(false) }
    var showBatchDownloadQualityDialog by remember { mutableStateOf(false) }

    val clearSelection: () -> Unit = {
        isSelectionMode = false
        selectedVideoIds = emptySet()
    }
    val toggleVideoSelection: (String) -> Unit = { videoId ->
        val next = if (selectedVideoIds.contains(videoId)) selectedVideoIds - videoId else selectedVideoIds + videoId
        selectedVideoIds = next
        if (next.isEmpty()) {
            isSelectionMode = false
        }
    }
    val enterSelectionWith: (ExtractedVideoInfo) -> Unit = { video ->
        isSelectionMode = true
        selectedVideoIds = selectedVideoIds + video.videoId
    }

    BackHandler(enabled = isSelectionMode) {
        clearSelection()
    }

    LaunchedEffect(sourceType, sourceId) {
        clearSelection()
    }

    DisposableEffect(Unit) {
        onDispose {
            isSelectionMode = false
            selectedVideoIds = emptySet()
        }
    }

    val url = remember(sourceType, sourceId) {
        val trimmed = sourceId.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else if (sourceType == "playlist") {
            val cleanId = if (trimmed.contains("list=")) {
                trimmed.substringAfter("list=").substringBefore("&")
            } else {
                trimmed
            }
            "https://www.youtube.com/playlist?list=$cleanId"
        } else {
            // channel
            if (trimmed.startsWith("UC")) {
                "https://www.youtube.com/channel/$trimmed/videos"
            } else if (trimmed.startsWith("@")) {
                "https://www.youtube.com/$trimmed/videos"
            } else {
                val cleanId = trimmed.removePrefix("/").removePrefix("channel/").removePrefix("c/")
                "https://www.youtube.com/channel/$cleanId/videos"
            }
        }
    }

    LaunchedEffect(url) {
        viewModel.onUrlSubmitted(url)
    }

    val gridListState = rememberLazyListState()
    val listState = rememberLazyListState()
    val shouldLoadMoreGrid by remember {
        derivedStateOf {
            val lastVisible = gridListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = gridListState.layoutInfo.totalItemsCount
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }
    val shouldLoadMoreList by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(shouldLoadMoreGrid, shouldLoadMoreList) {
        if (shouldLoadMoreGrid || shouldLoadMoreList) {
            viewModel.loadNextPage()
        }
    }

    val currentVideos: List<ExtractedVideoInfo> = when (val state = uiState) {
        is HomeUiState.PlaylistResult -> if (showShorts) state.playlist.videos else state.playlist.videos.filter { !it.isShort }
        is HomeUiState.ChannelResult -> if (showShorts) state.channel.uploads else state.channel.uploads.filter { !it.isShort }
        else -> emptyList()
    }

    Scaffold(
        snackbarHost = { SiloSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (isSelectionMode) {
                val allVideoIds = currentVideos.map { it.videoId }
                val isAllSelected = allVideoIds.isNotEmpty() && selectedVideoIds.containsAll(allVideoIds)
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
                                text = "${selectedVideoIds.size} selected",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ).tabular()
                            )
                            SiloChip(
                                label = if (isAllSelected) "Deselect" else "Select All",
                                selected = isAllSelected,
                                onClick = {
                                    selectedVideoIds = if (isAllSelected) emptySet() else allVideoIds.toSet()
                                },
                                shape = SiloShapes.Chip
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SiloButton(
                                text = "Download",
                                onClick = { showBatchDownloadQualityDialog = true },
                                variant = SiloButtonVariant.Primary,
                                size = SiloButtonSize.Small,
                                enabled = selectedVideoIds.isNotEmpty(),
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_download),
                                        contentDescription = "Download selected",
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                }
                            )
                            SiloIconButton(
                                onClick = { showBatchMoveToFolderDialog = true },
                                size = SiloIconButtonSize.Small,
                                enabled = selectedVideoIds.isNotEmpty(),
                                tint = SiloColors.TextPrimary,
                                contentDescription = "Move selected to folder"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_move),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                            }
                            SiloIconButton(
                                onClick = clearSelection,
                                size = SiloIconButtonSize.Small,
                                tint = SiloColors.TextSecondary,
                                contentDescription = "Cancel selection"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_close),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                            }
                        }
                    }
                }
            }
        },
        topBar = {
            SiloTopAppBar(
                title = "",
                onNavigateBack = onBack,
                showBottomDivider = true,
                actions = {
                    IconButton(onClick = { viewModel.toggleViewMode() }) {
                        Icon(
                            painter = painterResource(if (viewMode == ViewMode.GRID) R.drawable.ic_mn_list else R.drawable.ic_mn_grid),
                            contentDescription = if (viewMode == ViewMode.GRID) "Switch to list view" else "Switch to grid view",
                            tint = SiloColors.TextPrimary
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (val state = uiState) {
                is HomeUiState.Loading, is HomeUiState.Idle -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is HomeUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(SiloSpacing.ScreenHorizontal),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = SiloShapes.Card,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(SiloSpacing.CardPadding),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(SiloSpacing.GroupGap))
                                Button(
                                    onClick = { viewModel.onUrlSubmitted(url) }
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                is HomeUiState.PlaylistResult -> {
                    val isSaved = subscriptions.any { it.sourceType == "playlist" && it.sourceId == state.playlist.playlistId }
                    val playlistVideos = state.playlist.videos
                    val filteredVideos = if (showShorts) {
                        playlistVideos
                    } else {
                        playlistVideos.filter { !it.isShort }
                    }
                    val sortedVideos = remember(filteredVideos, sortCategory, sortDirection, playbackHistory) {
                        val isAsc = sortDirection == SortDirection.ASC
                        val comparator: Comparator<ExtractedVideoInfo> = when (sortCategory) {
                            SortCategory.DATE_PUBLISHED -> UiUtils.nullsLastComparator(isAsc) { UiUtils.parseUploadDate(it.uploadDate)?.time }
                            SortCategory.LAST_WATCHED -> UiUtils.nullsLastComparator(isAsc) { v -> playbackHistory.find { it.videoId == v.videoId }?.playedAt }
                            SortCategory.NAME -> if (isAsc) compareBy(String.CASE_INSENSITIVE_ORDER) { it.title } else compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }
                            SortCategory.DURATION -> if (isAsc) compareBy { it.durationSeconds } else compareByDescending { it.durationSeconds }
                            SortCategory.SIZE -> if (isAsc) compareBy { (it.durationSeconds * 2500000L) / 8L } else compareByDescending { (it.durationSeconds * 2500000L) / 8L }
                            else -> Comparator { _, _ -> 0 }
                        }
                        if (sortCategory == SortCategory.DATE_ADDED) {
                            if (isAsc) filteredVideos else filteredVideos.reversed()
                        } else {
                            filteredVideos.sortedWith(comparator)
                        }
                    }

                    ExtractedVideoListContent(
                        videos = sortedVideos,
                        viewMode = viewMode,
                        gridListState = gridListState,
                        listState = listState,
                        fullTitles = fullTitles,
                        dateMode = if (sortCategory == SortCategory.LAST_WATCHED) CardDateMode.LAST_WATCHED else CardDateMode.PUBLISHED,
                        headerContent = {
                            PlaylistHeader(
                                playlist = state.playlist,
                                isSaved = isSaved,
                                hasMore = state.hasMore,
                                onToggleSave = {
                                    if (isSaved) {
                                        viewModel.unsubscribe(state.playlist.playlistId)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Removed from Playlist")
                                        }
                                    } else {
                                        viewModel.subscribe(
                                            "playlist",
                                            state.playlist.playlistId,
                                            state.playlist.name,
                                            state.playlist.thumbnailUrl
                                        )
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Added to Playlist")
                                        }
                                    }
                                },
                                onDownloadAll = {
                                    viewModel.setBulkQualityDialogVisible(true)
                                },
                                showShorts = showShorts,
                                onToggleShorts = { viewModel.toggleShorts(it) },
                                onCopyLink = {
                                    copyUrlWithFeedback(UiUtils.playlistUrl(state.playlist.playlistId))
                                }
                            )
                        },
                        sortContent = {
                            if (filteredVideos.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                                ) {
                                    val sortLabel = sortCategory.label
                                    val sortDirectionSymbol = if (sortDirection == SortDirection.ASC) "↑" else "↓"
                                    SiloChip(
                                        label = "$sortLabel $sortDirectionSymbol",
                                        selected = false,
                                        onClick = { showSortSheet = true },
                                        shape = SiloShapes.Chip,
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_sort),
                                                contentDescription = "Sort",
                                                tint = SiloColors.TextSecondary,
                                                modifier = Modifier.size(SiloIconSize.Small)
                                            )
                                        }
                                    )
                                    FullTitlesToggle(
                                        checked = fullTitles,
                                        onCheckedChange = { checked -> fullTitles = checked }
                                    )
                                }
                            }
                        },
                        playbackHistory = playbackHistory,
                        favoriteVideoIds = favoriteVideoIds,
                        allDownloads = allDownloads,
                        watchCounts = watchCounts,
                        videoFolderMap = videoFolderMap,
                        expandedDownloadVideoId = expandedDownloadVideoId,
                        fetchingStreamsFor = fetchingStreamsFor,
                        fetchedStreams = fetchedStreams,
                        isFetchingNextPage = state.isFetchingNextPage,
                        hasMore = state.hasMore,
                        onVideoClick = { video ->
                            onVideoClick(video.videoId)
                        },
                        onPlayClick = { video ->
                            onPlayFromList(sortedVideos, sortedVideos.indexOfFirst { it.videoId == video.videoId }.coerceAtLeast(0))
                        },
                        onFavoriteToggle = { video, fav ->
                            viewModel.toggleFavorite(video, fav)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(if (fav) "Added to favorites" else "Removed from favorites")
                            }
                        },
                        onMoveToFolder = { video ->
                            videoToMove = video
                            showMoveToFolderDialog = true
                        },
                        onDownloadClick = { id ->
                            expandedDownloadVideoId = id
                            viewModel.fetchStreamsFor(id)
                        },
                        onMarkWatched = { video ->
                            val currentCount = watchCounts[video.videoId] ?: 0
                            watchCountTargetVideoId = video.videoId
                            watchCountTargetTitle = video.title
                            watchCountTargetInitialCount = currentCount
                            showWatchCountDialog = true
                        },
                        onDismissDownloadMenu = { expandedDownloadVideoId = null },
                        onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                        onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                        onExtractAudio = { entity -> viewModel.extractAudio(entity) },
                        onCopyLink = { video -> copyUrlWithFeedback(UiUtils.videoUrl(video.videoId)) },
                        isSelectionMode = isSelectionMode,
                        selectedVideoIds = selectedVideoIds,
                        onVideoLongClick = enterSelectionWith,
                        onToggleSelection = toggleVideoSelection
                    )

                    if (showSortSheet) {
                        SiloSortBottomSheet(
                            onDismissRequest = { showSortSheet = false },
                            selectedSortBy = when (sortCategory) {
                                SortCategory.DATE_PUBLISHED -> "DATE_PUBLISHED"
                                SortCategory.DATE_ADDED -> "DATE_ADDED"
                                SortCategory.LAST_WATCHED -> "LAST_WATCHED"
                                SortCategory.NAME -> "TITLE"
                                SortCategory.DURATION -> "DURATION"
                                SortCategory.SIZE -> "SIZE"
                                else -> "DATE_PUBLISHED"
                            },
                            isAscending = sortDirection == SortDirection.ASC,
                            onSortSelected = { sortBy, isAscending ->
                                sortCategory = when (sortBy.uppercase()) {
                                    "DATE_PUBLISHED" -> SortCategory.DATE_PUBLISHED
                                    "DATE_ADDED", "DATE" -> SortCategory.DATE_ADDED
                                    "LAST_WATCHED" -> SortCategory.LAST_WATCHED
                                    "TITLE", "NAME" -> SortCategory.NAME
                                    "DURATION" -> SortCategory.DURATION
                                    "SIZE" -> SortCategory.SIZE
                                    else -> SortCategory.DATE_PUBLISHED
                                }
                                sortDirection = if (isAscending) SortDirection.ASC else SortDirection.DESC
                                showSortSheet = false
                            },
                            options = SiloSortOption.DefaultMediaOptions
                        )
                    }
                }

                is HomeUiState.ChannelResult -> {
                    val isSubscribed = subscriptions.any { sub ->
                        sub.sourceType == "channel" && (
                            sub.sourceId == state.channel.channelId ||
                            sub.sourceId == state.channel.url ||
                            sub.sourceId.contains(state.channel.channelId) ||
                            sub.name.equals(state.channel.name, ignoreCase = true) ||
                            (state.channel.url.isNotBlank() && state.channel.url.contains(
                                sub.sourceId.removePrefix("https://").removePrefix("www.youtube.com/").removePrefix("@").removePrefix("channel/").removePrefix("c/").trim()
                            ))
                        )
                    }
                    val channelUploads = state.channel.uploads
                    val filteredVideos = if (showShorts) {
                        channelUploads
                    } else {
                        channelUploads.filter { !it.isShort }
                    }
                    val sortedVideos = remember(filteredVideos, sortCategory, sortDirection, playbackHistory) {
                        val isAsc = sortDirection == SortDirection.ASC
                        val comparator: Comparator<ExtractedVideoInfo> = when (sortCategory) {
                            SortCategory.DATE_PUBLISHED -> UiUtils.nullsLastComparator(isAsc) { UiUtils.parseUploadDate(it.uploadDate)?.time }
                            SortCategory.LAST_WATCHED -> UiUtils.nullsLastComparator(isAsc) { v -> playbackHistory.find { it.videoId == v.videoId }?.playedAt }
                            SortCategory.NAME -> if (isAsc) compareBy(String.CASE_INSENSITIVE_ORDER) { it.title } else compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }
                            SortCategory.DURATION -> if (isAsc) compareBy { it.durationSeconds } else compareByDescending { it.durationSeconds }
                            SortCategory.SIZE -> if (isAsc) compareBy { (it.durationSeconds * 2500000L) / 8L } else compareByDescending { (it.durationSeconds * 2500000L) / 8L }
                            else -> Comparator { _, _ -> 0 }
                        }
                        if (sortCategory == SortCategory.DATE_ADDED) {
                            if (isAsc) filteredVideos else filteredVideos.reversed()
                        } else {
                            filteredVideos.sortedWith(comparator)
                        }
                    }

                    ExtractedVideoListContent(
                        videos = sortedVideos,
                        viewMode = viewMode,
                        gridListState = gridListState,
                        listState = listState,
                        fullTitles = fullTitles,
                        dateMode = if (sortCategory == SortCategory.LAST_WATCHED) CardDateMode.LAST_WATCHED else CardDateMode.PUBLISHED,
                        headerContent = {
                            ChannelHeader(
                                channel = state.channel,
                                isSubscribed = isSubscribed,
                                hasMore = state.hasMore,
                                onToggleSubscribe = {
                                    if (isSubscribed) {
                                        val matchedSub = subscriptions.firstOrNull { sub ->
                                            sub.sourceType == "channel" && (
                                                sub.sourceId == state.channel.channelId ||
                                                sub.sourceId == state.channel.url ||
                                                sub.sourceId.contains(state.channel.channelId) ||
                                                sub.name.equals(state.channel.name, ignoreCase = true) ||
                                                (state.channel.url.isNotBlank() && state.channel.url.contains(
                                                    sub.sourceId.removePrefix("https://").removePrefix("www.youtube.com/").removePrefix("@").removePrefix("channel/").removePrefix("c/").trim()
                                                ))
                                            )
                                        }
                                        val subId = matchedSub?.sourceId ?: state.channel.channelId
                                        viewModel.unsubscribe(subId)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Unsubscribed from Channel")
                                        }
                                    } else {
                                        viewModel.subscribe(
                                            "channel",
                                            state.channel.channelId,
                                            state.channel.name,
                                            state.channel.avatarUrl
                                        )
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Subscribed to Channel")
                                        }
                                    }
                                },
                                onDownloadAll = {
                                    viewModel.setBulkQualityDialogVisible(true)
                                },
                                showShorts = showShorts,
                                onToggleShorts = { viewModel.toggleShorts(it) },
                                onCopyLink = {
                                    copyUrlWithFeedback(
                                        UiUtils.channelUrl(state.channel.url.ifBlank { state.channel.channelId })
                                    )
                                }
                            )
                        },
                        sortContent = {
                            if (filteredVideos.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                                ) {
                                    val sortLabel = sortCategory.label
                                    val sortDirectionSymbol = if (sortDirection == SortDirection.ASC) "↑" else "↓"
                                    SiloChip(
                                        label = "$sortLabel $sortDirectionSymbol",
                                        selected = false,
                                        onClick = { showSortSheet = true },
                                        shape = SiloShapes.Chip,
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_sort),
                                                contentDescription = "Sort",
                                                tint = SiloColors.TextSecondary,
                                                modifier = Modifier.size(SiloIconSize.Small)
                                            )
                                        }
                                    )
                                    FullTitlesToggle(
                                        checked = fullTitles,
                                        onCheckedChange = { checked -> fullTitles = checked }
                                    )
                                }
                            }
                        },
                        playbackHistory = playbackHistory,
                        favoriteVideoIds = favoriteVideoIds,
                        allDownloads = allDownloads,
                        watchCounts = watchCounts,
                        videoFolderMap = videoFolderMap,
                        expandedDownloadVideoId = expandedDownloadVideoId,
                        fetchingStreamsFor = fetchingStreamsFor,
                        fetchedStreams = fetchedStreams,
                        isFetchingNextPage = state.isFetchingNextPage,
                        hasMore = state.hasMore,
                        onVideoClick = { video ->
                            onVideoClick(video.videoId)
                        },
                        onPlayClick = { video ->
                            onPlayFromList(sortedVideos, sortedVideos.indexOfFirst { it.videoId == video.videoId }.coerceAtLeast(0))
                        },
                        onFavoriteToggle = { video, fav ->
                            viewModel.toggleFavorite(video, fav)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(if (fav) "Added to favorites" else "Removed from favorites")
                            }
                        },
                        onMoveToFolder = { video ->
                            videoToMove = video
                            showMoveToFolderDialog = true
                        },
                        onDownloadClick = { id ->
                            expandedDownloadVideoId = id
                            viewModel.fetchStreamsFor(id)
                        },
                        onMarkWatched = { video ->
                            val currentCount = watchCounts[video.videoId] ?: 0
                            watchCountTargetVideoId = video.videoId
                            watchCountTargetTitle = video.title
                            watchCountTargetInitialCount = currentCount
                            showWatchCountDialog = true
                        },
                        onDismissDownloadMenu = { expandedDownloadVideoId = null },
                        onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                        onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                        onExtractAudio = { entity -> viewModel.extractAudio(entity) },
                        onCopyLink = { video -> copyUrlWithFeedback(UiUtils.videoUrl(video.videoId)) },
                        isSelectionMode = isSelectionMode,
                        selectedVideoIds = selectedVideoIds,
                        onVideoLongClick = enterSelectionWith,
                        onToggleSelection = toggleVideoSelection
                    )

                    if (showSortSheet) {
                        SiloSortBottomSheet(
                            onDismissRequest = { showSortSheet = false },
                            selectedSortBy = when (sortCategory) {
                                SortCategory.DATE_PUBLISHED -> "DATE_PUBLISHED"
                                SortCategory.DATE_ADDED -> "DATE_ADDED"
                                SortCategory.LAST_WATCHED -> "LAST_WATCHED"
                                SortCategory.NAME -> "TITLE"
                                SortCategory.DURATION -> "DURATION"
                                SortCategory.SIZE -> "SIZE"
                                else -> "DATE_PUBLISHED"
                            },
                            isAscending = sortDirection == SortDirection.ASC,
                            onSortSelected = { sortBy, isAscending ->
                                sortCategory = when (sortBy.uppercase()) {
                                    "DATE_PUBLISHED" -> SortCategory.DATE_PUBLISHED
                                    "DATE_ADDED", "DATE" -> SortCategory.DATE_ADDED
                                    "LAST_WATCHED" -> SortCategory.LAST_WATCHED
                                    "TITLE", "NAME" -> SortCategory.NAME
                                    "DURATION" -> SortCategory.DURATION
                                    "SIZE" -> SortCategory.SIZE
                                    else -> SortCategory.DATE_PUBLISHED
                                }
                                sortDirection = if (isAscending) SortDirection.ASC else SortDirection.DESC
                                showSortSheet = false
                            },
                            options = SiloSortOption.DefaultMediaOptions
                        )
                    }
                }

                is HomeUiState.Success -> {
                    viewModel.cacheResult(state.video)
                    val singleList = listOf(state.video)

                    ExtractedVideoListContent(
                        videos = singleList,
                        viewMode = viewMode,
                        gridListState = gridListState,
                        listState = listState,
                        fullTitles = fullTitles,
                        headerContent = {},
                        playbackHistory = playbackHistory,
                        favoriteVideoIds = favoriteVideoIds,
                        allDownloads = allDownloads,
                        watchCounts = watchCounts,
                        videoFolderMap = videoFolderMap,
                        expandedDownloadVideoId = expandedDownloadVideoId,
                        fetchingStreamsFor = fetchingStreamsFor,
                        fetchedStreams = fetchedStreams,
                        isFetchingNextPage = false,
                        hasMore = false,
                        onVideoClick = { video -> onVideoClick(video.videoId) },
                        onPlayClick = { video -> onPlayFromList(singleList, 0) },
                        onFavoriteToggle = { video, fav ->
                            viewModel.toggleFavorite(video, fav)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(if (fav) "Added to favorites" else "Removed from favorites")
                            }
                        },
                        onMoveToFolder = { video ->
                            videoToMove = video
                            showMoveToFolderDialog = true
                        },
                        onDownloadClick = { id ->
                            expandedDownloadVideoId = id
                            viewModel.fetchStreamsFor(id)
                        },
                        onMarkWatched = { video ->
                            val currentCount = watchCounts[video.videoId] ?: 0
                            watchCountTargetVideoId = video.videoId
                            watchCountTargetTitle = video.title
                            watchCountTargetInitialCount = currentCount
                            showWatchCountDialog = true
                        },
                        onDismissDownloadMenu = { expandedDownloadVideoId = null },
                        onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                        onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                        onExtractAudio = { entity -> viewModel.extractAudio(entity) },
                        onCopyLink = { video -> copyUrlWithFeedback(UiUtils.videoUrl(video.videoId)) },
                        isSelectionMode = isSelectionMode,
                        selectedVideoIds = selectedVideoIds,
                        onVideoLongClick = enterSelectionWith,
                        onToggleSelection = toggleVideoSelection
                    )
                }
            }
        }
    }

    if (showBulkQualityDialog || showBatchDownloadQualityDialog) {
        val isBatchDownload = showBatchDownloadQualityDialog
        val qualities = listOf("1080p", "720p", "480p", "360p", "Audio")
        var selectedQuality by remember { mutableStateOf("720p") }
        AlertDialog(
            onDismissRequest = {
                viewModel.setBulkQualityDialogVisible(false)
                showBatchDownloadQualityDialog = false
            },
            title = {
                Text(if (isBatchDownload) "Download ${selectedVideoIds.size} selected" else "Download all by resolution")
            },
            text = {
                Column {
                    Text("Select target resolution or format")
                    Spacer(Modifier.height(SiloSpacing.ItemGap))
                    qualities.forEach { quality ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedQuality = quality }
                                .padding(vertical = SiloSpacing.ItemGap)
                        ) {
                            RadioButton(
                                selected = (selectedQuality == quality),
                                onClick = { selectedQuality = quality }
                            )
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                            Text(
                                text = when (quality) {
                                    "1080p" -> "1080p (Highest video quality)"
                                    "720p" -> "720p (High definition)"
                                    "480p" -> "480p (Standard definition)"
                                    "360p" -> "360p (Low data usage)"
                                    "Audio" -> "Audio only (M4A/WebM)"
                                    else -> quality
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val videos = if (isBatchDownload) {
                        currentVideos.filter { selectedVideoIds.contains(it.videoId) }
                    } else {
                        currentVideos
                    }
                    viewModel.setBulkQualityDialogVisible(false)
                    showBatchDownloadQualityDialog = false
                    if (isBatchDownload) {
                        clearSelection()
                    }
                    if (videos.isNotEmpty()) {
                        viewModel.startBulkFetch(videos, selectedQuality)
                    }
                }) {
                    Text("Done")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.setBulkQualityDialogVisible(false)
                    showBatchDownloadQualityDialog = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    if ((showMoveToFolderDialog && videoToMove != null) || showBatchMoveToFolderDialog) {
        val isBatchMove = showBatchMoveToFolderDialog
        AlertDialog(
            onDismissRequest = {
                showMoveToFolderDialog = false
                showBatchMoveToFolderDialog = false
                videoToMove = null
            },
            title = { Text("Move to Folder") },
            text = {
                LazyColumn {
                    items(folders) { folder ->
                        TextButton(
                            onClick = {
                                if (isBatchMove) {
                                    val toMove = currentVideos.filter { selectedVideoIds.contains(it.videoId) }
                                    toMove.forEach { vid ->
                                        viewModel.moveVideoToFolder(vid, folder.id)
                                    }
                                    showBatchMoveToFolderDialog = false
                                    clearSelection()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Moved ${toMove.size} videos to ${folder.name}")
                                    }
                                } else {
                                    videoToMove?.let { vid ->
                                        viewModel.moveVideoToFolder(vid, folder.id)
                                    }
                                    showMoveToFolderDialog = false
                                    videoToMove = null
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Moved to ${folder.name}")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    showMoveToFolderDialog = false
                    showBatchMoveToFolderDialog = false
                    videoToMove = null
                }) { Text("Cancel") }
            }
        )
    }

    if (showWatchCountDialog) {
        WatchCountDialog(
            videoTitle = watchCountTargetTitle,
            initialCount = watchCountTargetInitialCount,
            onDismiss = { showWatchCountDialog = false },
            onConfirm = { newCount ->
                watchCountTargetVideoId?.let { videoId ->
                    viewModel.updateWatchCount(videoId, newCount)
                }
            }
        )
    }
}

@Composable
private fun ExtractedVideoListContent(
    videos: List<ExtractedVideoInfo>,
    viewMode: ViewMode,
    gridListState: LazyListState,
    listState: LazyListState,
    headerContent: @Composable () -> Unit,
    sortContent: (@Composable () -> Unit)? = null,
    playbackHistory: List<com.example.silo.data.local.entity.HistoryEntity>,
    favoriteVideoIds: Set<String>,
    allDownloads: List<com.example.silo.data.local.entity.DownloadEntity>,
    watchCounts: Map<String, Int>,
    videoFolderMap: Map<String, List<com.example.silo.data.local.entity.FolderEntity>>,
    expandedDownloadVideoId: String?,
    fetchingStreamsFor: String?,
    fetchedStreams: ExtractedVideoInfo?,
    isFetchingNextPage: Boolean,
    hasMore: Boolean,
    onVideoClick: (ExtractedVideoInfo) -> Unit,
    onPlayClick: ((ExtractedVideoInfo) -> Unit)? = null,
    onFavoriteToggle: (ExtractedVideoInfo, Boolean) -> Unit,
    onMoveToFolder: (ExtractedVideoInfo) -> Unit,
    onDownloadClick: (String) -> Unit,
    onMarkWatched: (ExtractedVideoInfo) -> Unit,
    onDismissDownloadMenu: () -> Unit,
    onEnqueueDownload: (ExtractedVideoInfo, com.example.silo.data.model.StreamSource) -> Unit,
    onDeleteDownload: (com.example.silo.data.local.entity.DownloadEntity) -> Unit,
    onExtractAudio: (com.example.silo.data.local.entity.DownloadEntity) -> Unit,
    onCopyLink: (ExtractedVideoInfo) -> Unit = {},
    isSelectionMode: Boolean = false,
    selectedVideoIds: Set<String> = emptySet(),
    onVideoLongClick: (ExtractedVideoInfo) -> Unit = {},
    onToggleSelection: (String) -> Unit = {},
    fullTitles: Boolean = LocalFullTitles.current,
    dateMode: CardDateMode = CardDateMode.PUBLISHED
) {
    if (viewMode == ViewMode.GRID) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SiloSpacing.ScreenHorizontal)
        ) {
            val columns = (maxWidth / 160.dp).toInt().coerceAtLeast(1)
            val chunkedVideos = remember(videos, columns) { videos.chunked(columns) }
            LazyColumn(
                state = gridListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = SiloSpacing.lg, bottom = SiloSpacing.ListBottomClearance),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
            ) {
                item {
                    headerContent()
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = SiloSpacing.GroupGap, bottom = SiloSpacing.ItemGap),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Videos",
                            style = MaterialTheme.typography.titleMedium,
                            color = SiloColors.TextPrimary
                        )
                        sortContent?.invoke()
                    }
                }
                if (videos.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SiloSpacing.xxxl),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No videos found",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = chunkedVideos,
                        key = { _, row -> row.joinToString(separator = "|") { it.videoId } }
                    ) { rowIndex, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                        ) {
                            row.forEachIndexed { colIndex, video ->
                                val index = rowIndex * columns + colIndex
                                val history = playbackHistory.find { it.videoId == video.videoId }
                                val positionMillis = history?.positionMillis ?: 0L
                                val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                    ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                                } else 0f

                                val isFavorite = favoriteVideoIds.contains(video.videoId)
                                val isDownloaded = allDownloads.any { it.videoId == video.videoId && it.status == DownloadStatus.COMPLETED }

                                UnifiedVideoCard(
                                    title = video.title,
                                    serialNumber = index + 1,
                                    channelName = video.channelName,
                                    thumbnailUrl = video.thumbnailUrl,
                                    durationSeconds = video.durationSeconds,
                                    uploadDate = video.uploadDate,
                                    lastWatchedAt = history?.playedAt,
                                    dateMode = dateMode,
                                    isFavorite = isFavorite,
                                    isDownloaded = isDownloaded,
                                    isSelected = selectedVideoIds.contains(video.videoId),
                                    playbackProgressFraction = progressFraction,
                                    watchCount = watchCounts[video.videoId] ?: 0,
                                    folders = videoFolderMap[video.videoId] ?: emptyList(),
                                    mediaType = "VIDEO",
                                    config = VideoCardConfig(
                                        showFavoriteButton = !isSelectionMode,
                                        showPlayButton = !isSelectionMode,
                                        showMoveToFolderButton = !isSelectionMode,
                                        showDownloadButton = !isSelectionMode,
                                        showSelectionCheckbox = isSelectionMode,
                                        showFolderBadges = true,
                                        showPlaybackProgress = true,
                                        showDownloadedBadge = true,
                                        showMarkWatchedButton = !isSelectionMode,
                                        showMediaTypeBadge = true,
                                        fullTitles = fullTitles
                                    ),
                                    onClick = {
                                        if (isSelectionMode) onToggleSelection(video.videoId) else onVideoClick(video)
                                    },
                                    onLongClick = { onVideoLongClick(video) },
                                    onSelectionToggle = { onToggleSelection(video.videoId) },
                                    onPlayClick = onPlayClick?.let { cb -> { cb(video) } },
                                    onFavoriteToggle = { onFavoriteToggle(video, !isFavorite) },
                                    onMoveToFolder = { onMoveToFolder(video) },
                                    onDownloadClick = { onDownloadClick(video.videoId) },
                                    onMarkWatched = { onMarkWatched(video) },
                                    onCopyLink = { onCopyLink(video) },
                                    downloadMenuContent = {
                                        QuickDownloadMenu(
                                            isExpanded = expandedDownloadVideoId == video.videoId,
                                            onDismiss = onDismissDownloadMenu,
                                            isFetching = fetchingStreamsFor == video.videoId,
                                            fetchedStreams = fetchedStreams,
                                            allDownloads = allDownloads,
                                            videoId = video.videoId,
                                            onEnqueueDownload = onEnqueueDownload,
                                            onDeleteDownload = onDeleteDownload,
                                            onExtractAudio = onExtractAudio
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            repeat(columns - row.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (isFetchingNextPage) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SiloSpacing.lg),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (!hasMore && videos.isNotEmpty()) {
                    item {
                        EndOfListIndicator()
                    }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SiloSpacing.ScreenHorizontal),
            contentPadding = PaddingValues(top = SiloSpacing.lg, bottom = SiloSpacing.ListBottomClearance),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
        ) {
            item {
                headerContent()
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = SiloSpacing.GroupGap, bottom = SiloSpacing.ItemGap),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Videos",
                        style = MaterialTheme.typography.titleMedium,
                        color = SiloColors.TextPrimary
                    )
                    sortContent?.invoke()
                }
            }
            if (videos.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = SiloSpacing.xxxl),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No videos found",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = videos,
                    key = { _, video -> video.videoId }
                ) { index, video ->
                    val history = playbackHistory.find { it.videoId == video.videoId }
                    val positionMillis = history?.positionMillis ?: 0L
                    val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                        ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    val isFavorite = favoriteVideoIds.contains(video.videoId)
                    val isDownloaded = allDownloads.any { it.videoId == video.videoId && it.status == DownloadStatus.COMPLETED }

                    UnifiedVideoRow(
                        title = video.title,
                        serialNumber = index + 1,
                        channelName = video.channelName,
                        thumbnailUrl = video.thumbnailUrl,
                        durationSeconds = video.durationSeconds,
                        uploadDate = video.uploadDate,
                        lastWatchedAt = history?.playedAt,
                        dateMode = dateMode,
                        isFavorite = isFavorite,
                        isDownloaded = isDownloaded,
                        isSelected = selectedVideoIds.contains(video.videoId),
                        playbackProgressFraction = progressFraction,
                        watchCount = watchCounts[video.videoId] ?: 0,
                        folders = videoFolderMap[video.videoId] ?: emptyList(),
                        mediaType = "VIDEO",
                        config = VideoCardConfig(
                            showFavoriteButton = !isSelectionMode,
                            showPlayButton = !isSelectionMode,
                            showMoveToFolderButton = !isSelectionMode,
                            showDownloadButton = !isSelectionMode,
                            showSelectionCheckbox = isSelectionMode,
                            showFolderBadges = true,
                            showPlaybackProgress = true,
                            showDownloadedBadge = true,
                            showMarkWatchedButton = !isSelectionMode,
                            showMediaTypeBadge = true,
                            fullTitles = fullTitles
                        ),
                        onClick = {
                            if (isSelectionMode) onToggleSelection(video.videoId) else onVideoClick(video)
                        },
                        onLongClick = { onVideoLongClick(video) },
                        onSelectionToggle = { onToggleSelection(video.videoId) },
                        onPlayClick = onPlayClick?.let { cb -> { cb(video) } },
                        onFavoriteToggle = { onFavoriteToggle(video, !isFavorite) },
                        onMoveToFolder = { onMoveToFolder(video) },
                        onDownloadClick = { onDownloadClick(video.videoId) },
                        onMarkWatched = { onMarkWatched(video) },
                        onCopyLink = { onCopyLink(video) },
                        downloadMenuContent = {
                            QuickDownloadMenu(
                                isExpanded = expandedDownloadVideoId == video.videoId,
                                onDismiss = onDismissDownloadMenu,
                                isFetching = fetchingStreamsFor == video.videoId,
                                fetchedStreams = fetchedStreams,
                                allDownloads = allDownloads,
                                videoId = video.videoId,
                                onEnqueueDownload = onEnqueueDownload,
                                onDeleteDownload = onDeleteDownload,
                                onExtractAudio = onExtractAudio
                            )
                        }
                    )
                }
            }
            if (isFetchingNextPage) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = SiloSpacing.lg),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (!hasMore && videos.isNotEmpty()) {
                item {
                    EndOfListIndicator()
                }
            }
        }
    }
}

@Composable
fun PlaylistHeader(
    playlist: ExtractedPlaylistInfo,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onDownloadAll: () -> Unit,
    showShorts: Boolean,
    onToggleShorts: (Boolean) -> Unit,
    hasMore: Boolean = false,
    onCopyLink: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(SiloSpacing.CardPaddingCompact)) {
            val coverUrl = UiUtils.upgradePlaylistThumbnail(playlist.thumbnailUrl, playlist.videos.firstOrNull()?.thumbnailUrl)
            if (!coverUrl.isNullOrBlank()) {
                FullWidthBanner(
                    model = coverUrl,
                    contentDescription = playlist.name,
                    cornerRadius = SiloSpacing.sm
                )
                Spacer(modifier = Modifier.height(SiloSpacing.md))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Playlist",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(SiloSpacing.xxs))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                IconButton(
                    onClick = onCopyLink,
                    modifier = Modifier.size(SiloSizes.RowDefault)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_copy),
                        contentDescription = "Copy link",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
            }
            Spacer(modifier = Modifier.height(SiloSpacing.xxs))
            val videoCountText = if (hasMore) {
                if (playlist.videoCount > playlist.videos.size) {
                    "Videos: ${playlist.videos.size} loaded of ${playlist.videoCount} • Scroll to load more"
                } else {
                    "Videos: ${playlist.videos.size} loaded • Scroll to load more"
                }
            } else {
                "Videos: ${if (playlist.videos.isNotEmpty()) playlist.videos.size else playlist.videoCount}"
            }
            Text(
                text = videoCountText,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!playlist.uploaderName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(SiloSpacing.xs))
                Text(
                    text = playlist.uploaderName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(SiloSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
            ) {
                if (isSaved) {
                    OutlinedButton(
                        onClick = onToggleSave,
                        contentPadding = PaddingValues(horizontal = SiloSpacing.sm, vertical = SiloSpacing.sm),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_mn_check), contentDescription = null, modifier = Modifier.size(SiloIconSize.Small))
                        Spacer(modifier = Modifier.width(SiloSpacing.xs))
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Button(
                        onClick = onToggleSave,
                        contentPadding = PaddingValues(horizontal = SiloSpacing.sm, vertical = SiloSpacing.sm),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_mn_playlist), contentDescription = null, modifier = Modifier.size(SiloIconSize.Small))
                        Spacer(modifier = Modifier.width(SiloSpacing.xs))
                        Text(
                            text = "Add to Playlist",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = onDownloadAll,
                    contentPadding = PaddingValues(horizontal = SiloSpacing.sm, vertical = SiloSpacing.sm),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painter = painterResource(R.drawable.ic_mn_download), contentDescription = null, modifier = Modifier.size(SiloIconSize.Small))
                    Spacer(modifier = Modifier.width(SiloSpacing.xs))
                    Text(
                        text = "Download All",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(SiloSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show Shorts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
fun ChannelHeader(
    channel: ChannelInfo,
    isSubscribed: Boolean,
    onToggleSubscribe: () -> Unit,
    onDownloadAll: () -> Unit,
    showShorts: Boolean,
    onToggleShorts: (Boolean) -> Unit,
    hasMore: Boolean = false,
    onCopyLink: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(SiloSpacing.CardPaddingCompact)) {
            val bannerUrl = channel.bannerUrl?.takeIf { it.isNotBlank() && it != channel.avatarUrl }
            if (!bannerUrl.isNullOrBlank()) {
                FullWidthBanner(
                    model = UiUtils.upgradeBannerUrl(bannerUrl),
                    contentDescription = "Channel Banner",
                    cornerRadius = SiloSpacing.sm
                )
                Spacer(modifier = Modifier.height(SiloSpacing.md))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md),
                verticalAlignment = Alignment.CenterVertically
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
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(SiloSpacing.xxs))
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(SiloSpacing.xxs))
                    val videoCountText = if (hasMore) {
                        "Videos: ${channel.uploads.size} loaded • Scroll to load more"
                    } else {
                        "Videos: ${channel.uploads.size}"
                    }
                    Text(
                        text = videoCountText,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onCopyLink,
                    modifier = Modifier.size(SiloSizes.RowDefault)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_copy),
                        contentDescription = "Copy link",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
            }
            if (!channel.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(SiloSpacing.ItemGap))
                Text(
                    text = channel.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(SiloSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
            ) {
                YoutubeSubscribeButton(
                    isSubscribed = isSubscribed,
                    onClick = onToggleSubscribe,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onDownloadAll,
                    contentPadding = PaddingValues(horizontal = SiloSpacing.sm, vertical = SiloSpacing.sm),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painter = painterResource(R.drawable.ic_mn_download), contentDescription = null, modifier = Modifier.size(SiloIconSize.Small))
                    Spacer(modifier = Modifier.width(SiloSpacing.xs))
                    Text(
                        text = "Download All",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(SiloSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show Shorts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
