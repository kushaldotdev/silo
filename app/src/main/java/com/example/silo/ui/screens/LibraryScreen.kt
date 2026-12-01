package com.example.silo.ui.screens

import android.text.format.Formatter
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.silo.R
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.FolderEntity
import com.example.silo.data.local.entity.HistoryEntity
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.model.ExtractedVideoInfo
import com.example.silo.data.model.StreamSource
import com.example.silo.data.repository.FolderRepository
import com.example.silo.data.repository.FolderTreeNode
import com.example.silo.data.repository.flattenWithDepth
import com.example.silo.ui.components.*
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.ui.components.SiloSnackbarHost
import com.example.silo.ui.components.NotificationBellAction
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils
import com.example.silo.ui.viewmodel.FolderEditResult
import com.example.silo.ui.viewmodel.FolderStats
import com.example.silo.ui.viewmodel.LibraryTab
import com.example.silo.ui.viewmodel.LibraryViewModel
import com.example.silo.ui.viewmodel.MediaTypeFilter
import com.example.silo.ui.viewmodel.SortCategory
import com.example.silo.ui.viewmodel.SortDirection
import com.example.silo.ui.viewmodel.ViewMode
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch

val LocalMoveToFolder = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

@EntryPoint
@InstallIn(SingletonComponent::class)
interface LibraryFolderEntryPoint {
    fun folderRepository(): FolderRepository
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onVideoClick: (String) -> Unit,
    onSubscriptionClick: (String, String) -> Unit = { _, _ -> },
    onNavigateToStatistics: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onPlayFromList: (List<ExtractedVideoInfo>, startIndex: Int) -> Unit = { _, _ -> },
    reselectCount: Int = 0,
    viewModel: LibraryViewModel = hiltViewModel(LocalContext.current as ComponentActivity)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var lastHandledReselectCount by rememberSaveable { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearSelection()
        }
    }

    val selectedSubscriptionType = uiState.selectedSubscriptionType
    val selectedSubscriptionId = uiState.selectedSubscriptionId
    if (selectedSubscriptionType != null && selectedSubscriptionId != null) {
        InlineSubscriptionScreen(
            sourceType = selectedSubscriptionType,
            sourceId = selectedSubscriptionId,
            onBack = { viewModel.closeSubscription() },
            onVideoClick = onVideoClick,
            onPlayFromList = onPlayFromList
        )
        return
    }
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val favoriteVideos by viewModel.favoriteVideos.collectAsStateWithLifecycle()
    val watchedVideos by viewModel.watchedVideos.collectAsStateWithLifecycle()
    val folderVideos by viewModel.folderVideos.collectAsStateWithLifecycle()
    val rootFolders by viewModel.rootFolders.collectAsStateWithLifecycle()
    val childFolders by viewModel.childFolders.collectAsStateWithLifecycle()
    val videoFolderMap by viewModel.videoFolderMap.collectAsStateWithLifecycle()
    val folderStatsMap by viewModel.folderStatsMap.collectAsStateWithLifecycle()
    val playbackHistory by viewModel.playbackHistory.collectAsStateWithLifecycle()
    val historyLimit by viewModel.historyLimit.collectAsStateWithLifecycle()
    val favoritesLimit by viewModel.favoritesLimit.collectAsStateWithLifecycle()
    val watchedLimit by viewModel.watchedLimit.collectAsStateWithLifecycle()
    val folderVideosLimit by viewModel.folderVideosLimit.collectAsStateWithLifecycle()

    // Live counts for tabs
    val historyStats by viewModel.historyStats.collectAsStateWithLifecycle()
    val favoritesCount by viewModel.favoritesCount.collectAsStateWithLifecycle()
    val watchedCount by viewModel.watchedCount.collectAsStateWithLifecycle()
    val playlistsCount by viewModel.playlistsCount.collectAsStateWithLifecycle()
    val channelsCount by viewModel.channelsCount.collectAsStateWithLifecycle()

    val allDownloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val fetchingStreamsFor by viewModel.fetchingStreamsFor.collectAsStateWithLifecycle()
    val fetchedStreams by viewModel.fetchedStreams.collectAsStateWithLifecycle()
    var expandedDownloadVideoId by remember { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val copyVideoLink: (String) -> Unit = { videoId ->
        val copied = UiUtils.copyLink(context, UiUtils.videoUrl(videoId))
        coroutineScope.launch {
            snackbarHostState.showSnackbar(if (copied) "Link copied to clipboard" else "Failed to copy link")
        }
    }
    val collectionsPreferences = remember(context) { CollectionsPreferences(context.applicationContext) }
    val fullTitlesListKey = when (uiState.currentTab) {
        LibraryTab.HISTORY -> CollectionsPreferences.LIST_HISTORY
        LibraryTab.FAVORITES -> CollectionsPreferences.LIST_FAVORITES
        LibraryTab.WATCHED -> CollectionsPreferences.LIST_WATCHED
        LibraryTab.FOLDERS -> CollectionsPreferences.LIST_FOLDERS
        LibraryTab.PLAYLISTS -> CollectionsPreferences.LIST_PLAYLISTS
        LibraryTab.SUBSCRIPTIONS -> CollectionsPreferences.LIST_CHANNELS
    }
    val globalFullTitles by collectionsPreferences.fullTitles.collectAsStateWithLifecycle(
        initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES
    )
    var fullTitles by remember(fullTitlesListKey, globalFullTitles) { mutableStateOf(globalFullTitles) }
    var continueWatchingToRemove by remember { mutableStateOf<VideoEntity?>(null) }

    // Move-to-Folder tree resolution
    val folderRepository = remember(context) {
        try {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                LibraryFolderEntryPoint::class.java
            ).folderRepository()
        } catch (e: Exception) {
            null
        }
    }
    val folderTree by produceState<List<FolderTreeNode>>(initialValue = emptyList(), folderRepository) {
        folderRepository?.getAllFoldersTreeFlow()?.collect { value = it }
    }
    val flattenedFolders = remember(folderTree, rootFolders) {
        if (folderTree.isNotEmpty()) {
            folderTree.flattenWithDepth()
        } else {
            rootFolders?.map { it to 0 } ?: emptyList()
        }
    }
    val allFoldersMap = remember(folderTree, rootFolders) {
        val map = mutableMapOf<Long, FolderEntity>()
        fun addNode(node: FolderTreeNode) {
            map[node.folder.id] = node.folder
            node.children.forEach { addNode(it) }
        }
        folderTree.forEach { addNode(it) }
        if (map.isEmpty()) {
            rootFolders?.forEach { map[it.id] = it }
        }
        map
    }

    var showMoveToFolderDialog by remember { mutableStateOf(false) }
    var singleVideoToMove by remember { mutableStateOf<String?>(null) }
    var folderToDelete by remember { mutableStateOf<FolderEntity?>(null) }
    var deleteDownloadsWithFolder by remember { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
    var renameFolderName by remember { mutableStateOf("") }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var deleteDownloadsWithBatch by remember { mutableStateOf(false) }
    var showFolderBatchDeleteDialog by remember { mutableStateOf(false) }
    var deleteDownloadsWithFolderBatch by remember { mutableStateOf(false) }
    var showSortBottomSheet by remember { mutableStateOf(false) }

    var showWatchCountDialog by remember { mutableStateOf(false) }
    var watchCountTargetVideoId by remember { mutableStateOf<String?>(null) }
    var watchCountTargetTitle by remember { mutableStateOf("") }
    var watchCountTargetInitialCount by remember { mutableStateOf(0) }
    val tabScrollState = rememberScrollState()
    val tabListState = key(uiState.currentTab) { rememberLazyListState() }
    val tabGridState = key(uiState.currentTab) { rememberLazyGridState() }
    val tabGridListState = key(uiState.currentTab) { rememberLazyListState() }

    LaunchedEffect(reselectCount) {
        if (reselectCount > lastHandledReselectCount) {
            lastHandledReselectCount = reselectCount
            focusManager.clearFocus()
            expandedDownloadVideoId = null
            showMoveToFolderDialog = false
            singleVideoToMove = null
            folderToDelete = null
            folderToRename = null
            showCreateFolderDialog = false
            showBatchDeleteDialog = false
            showFolderBatchDeleteDialog = false
            showSortBottomSheet = false
            showWatchCountDialog = false
            if (uiState.viewMode == ViewMode.GRID) {
                if (uiState.currentTab in listOf(LibraryTab.PLAYLISTS, LibraryTab.SUBSCRIPTIONS)) {
                    if (tabGridState.firstVisibleItemIndex > 0 || tabGridState.firstVisibleItemScrollOffset > 0) {
                        tabGridState.animateScrollToItem(0)
                    }
                } else {
                    if (tabGridListState.firstVisibleItemIndex > 0 || tabGridListState.firstVisibleItemScrollOffset > 0) {
                        tabGridListState.animateScrollToItem(0)
                    }
                }
            } else {
                if (tabListState.firstVisibleItemIndex > 0 || tabListState.firstVisibleItemScrollOffset > 0) {
                    tabListState.animateScrollToItem(0)
                }
            }
        }
    }

    // Intercept back navigation
    BackHandler(enabled = uiState.isSelectionMode || uiState.isFolderSelectionMode || uiState.selectedFolder != null || uiState.searchQuery.isNotEmpty()) {
        when {
            uiState.isSelectionMode -> viewModel.clearSelection()
            uiState.isFolderSelectionMode -> viewModel.clearFolderSelection()
            uiState.selectedFolder != null -> viewModel.navigateBackFromFolder()
            uiState.searchQuery.isNotEmpty() -> viewModel.setSearchQuery("")
        }
    }

    // Determine current video items for selection actions
    val currentVideosList = remember(uiState.currentTab, videos, favoriteVideos, watchedVideos, folderVideos) {
        when (uiState.currentTab) {
            LibraryTab.HISTORY -> videos ?: emptyList()
            LibraryTab.FAVORITES -> favoriteVideos ?: emptyList()
            LibraryTab.WATCHED -> watchedVideos ?: emptyList()
            LibraryTab.FOLDERS -> folderVideos ?: emptyList()
            else -> emptyList()
        }
    }
    val currentFoldersList = remember(uiState.selectedFolder, rootFolders, childFolders) {
        if (uiState.selectedFolder == null) rootFolders ?: emptyList() else childFolders
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalMoveToFolder provides { videoId ->
            singleVideoToMove = videoId
            showMoveToFolderDialog = true
        }
    ) {
        Scaffold(
            snackbarHost = {
                SiloSnackbarHost(hostState = snackbarHostState)
            },
            containerColor = SiloColors.Background,
            topBar = {
                SiloTopAppBar(
                    title = when {
                        uiState.isSelectionMode -> "${uiState.selectedVideoIds.size} Selected"
                        uiState.isFolderSelectionMode -> "${uiState.selectedFolderIds.size} Selected"
                        uiState.currentTab == LibraryTab.FOLDERS && uiState.selectedFolder != null -> uiState.selectedFolder!!.name
                        else -> "Collections"
                    },
                    subtitle = when {
                        uiState.isSelectionMode || uiState.isFolderSelectionMode -> "Batch selection active"
                        uiState.currentTab == LibraryTab.FOLDERS && uiState.selectedFolder != null -> "Folder collection"
                        else -> "Organized media, playlists & history"
                    },
                    titleContent = if (!uiState.isSelectionMode && !uiState.isFolderSelectionMode && uiState.currentTab == LibraryTab.FOLDERS && uiState.selectedFolder != null) {
                        {
                            Column(verticalArrangement = Arrangement.Center) {
                                Text(
                                    text = uiState.selectedFolder!!.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SiloColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(SiloSpacing.xxs))
                                Text(
                                    text = "Folder collection",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SiloColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else null,
                    navigationIcon = when {
                        uiState.isSelectionMode -> {
                            {
                                SiloIconButton(
                                    onClick = { viewModel.clearSelection() },
                                    contentDescription = "Cancel selection"
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_close),
                                        contentDescription = null,
                                        tint = SiloColors.TextPrimary,
                                        modifier = Modifier.size(SiloIconSize.Action)
                                    )
                                }
                            }
                        }
                        uiState.isFolderSelectionMode -> {
                            {
                                SiloIconButton(
                                    onClick = { viewModel.clearFolderSelection() },
                                    contentDescription = "Cancel folder selection"
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_close),
                                        contentDescription = null,
                                        tint = SiloColors.TextPrimary,
                                        modifier = Modifier.size(SiloIconSize.Action)
                                    )
                                }
                            }
                        }
                        uiState.currentTab == LibraryTab.FOLDERS && uiState.selectedFolder != null -> {
                            {
                                SiloIconButton(
                                    onClick = { viewModel.navigateBackFromFolder() },
                                    contentDescription = "Back to folders"
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_back),
                                        contentDescription = null,
                                        tint = SiloColors.TextPrimary,
                                        modifier = Modifier.size(SiloIconSize.Action)
                                    )
                                }
                            }
                        }
                        else -> null
                    },
                    actions = {
                        if (!uiState.isSelectionMode && !uiState.isFolderSelectionMode) {
                            SiloIconButton(
                                onClick = { viewModel.toggleViewMode() },
                                contentDescription = if (uiState.viewMode == ViewMode.GRID) "Switch to list view" else "Switch to grid view"
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (uiState.viewMode == ViewMode.GRID) R.drawable.ic_mn_list else R.drawable.ic_mn_grid
                                    ),
                                    contentDescription = null,
                                    tint = SiloColors.TextPrimary,
                                    modifier = Modifier.size(SiloIconSize.Action)
                                )
                            }
                            SiloIconButton(
                                onClick = onNavigateToStatistics,
                                contentDescription = "Statistics"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_chart),
                                    contentDescription = null,
                                    tint = SiloColors.TextPrimary,
                                    modifier = Modifier.size(SiloIconSize.Action)
                                )
                            }
                            NotificationBellAction(onClick = onNavigateToNotifications)
                        }
                    }
                )
            },
            bottomBar = {
                if (uiState.isSelectionMode) {
                    BatchSelectionBar(
                        selectedCount = uiState.selectedVideoIds.size,
                        allIds = currentVideosList.map { it.id },
                        selectedIds = uiState.selectedVideoIds,
                        onSelectAll = { viewModel.selectAll(currentVideosList.map { it.id }) },
                        onClearSelection = { viewModel.clearSelection() },
                        onMove = { showMoveToFolderDialog = true },
                        onDelete = { showBatchDeleteDialog = true }
                    )
                } else if (uiState.isFolderSelectionMode) {
                    BatchSelectionBar(
                        selectedCount = uiState.selectedFolderIds.size,
                        allIds = currentFoldersList.map { it.id },
                        selectedIds = uiState.selectedFolderIds,
                        onSelectAll = { viewModel.selectAllFolders(currentFoldersList.map { it.id }) },
                        onClearSelection = { viewModel.clearFolderSelection() },
                        onDelete = {
                            deleteDownloadsWithFolderBatch = false
                            showFolderBatchDeleteDialog = true
                        }
                    )
                }
            }
        ) { padding ->
            val showSecondaryFilters = uiState.currentTab in listOf(
                LibraryTab.HISTORY,
                LibraryTab.FAVORITES,
                LibraryTab.WATCHED
            ) || (uiState.currentTab == LibraryTab.FOLDERS && (uiState.selectedFolder != null || !folderVideos.isNullOrEmpty()))

            val headerContent: @Composable () -> Unit = {
                LibraryHeaderBlock(
                    currentTab = uiState.currentTab,
                    tabScrollState = tabScrollState,
                    searchQuery = uiState.searchQuery,
                    onTabSelect = { tab -> viewModel.setTab(tab) },
                    onSearchQueryChange = { viewModel.setSearchQuery(it) },
                    showSecondaryFilters = showSecondaryFilters,
                    mediaTypeFilter = uiState.mediaTypeFilter,
                    onMediaTypeFilterChange = { viewModel.setMediaTypeFilter(it) },
                    sortCategory = uiState.sortCategory,
                    sortDirection = uiState.sortDirection,
                    onSortClick = { showSortBottomSheet = true },
                    historyStats = historyStats,
                    watchedCount = watchedCount,
                    favoritesCount = favoritesCount,
                    rootFoldersCount = rootFolders?.size ?: 0,
                    childFoldersCount = childFolders.size,
                    folderVideosCount = folderVideos?.size ?: 0,
                    selectedFolder = uiState.selectedFolder,
                    playlistsCount = playlistsCount,
                    channelsCount = channelsCount,
                    folderStack = uiState.folderStack,
                    fullTitles = fullTitles,
                    onFullTitlesChange = { checked ->
                        fullTitles = checked
                    },
                    onCrumbClick = { index -> viewModel.navigateToFolderCrumb(index) },
                    onNavigateBackFromFolder = { viewModel.navigateBackFromFolder() },
                    onCreateSubfolderClick = { showCreateFolderDialog = true }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { focusManager.clearFocus() })
                    }
            ) {
                when (uiState.currentTab) {
                    LibraryTab.HISTORY -> {
                        val currentVideos = videos
                        if (currentVideos == null) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
                            ) {
                                item { headerContent() }
                                item {
                                    LoadingState()
                                }
                            }
                        } else if (currentVideos.isEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
                            ) {
                                item { headerContent() }
                                item {
                                    EmptyState(
                                        title = if (uiState.searchQuery.isNotEmpty()) "No Results Found" else "No Watch History",
                                        message = if (uiState.searchQuery.isNotEmpty()) "No history items matched \"${uiState.searchQuery}\"" else "Videos you stream or play will appear here for fast replay.",
                                        iconContent = {
                                            Icon(
                                                painter = painterResource(if (uiState.searchQuery.isNotEmpty()) R.drawable.ic_mn_search else R.drawable.ic_mn_history),
                                                contentDescription = null,
                                                tint = SiloColors.TextSecondary,
                                                modifier = Modifier.size(SiloIconSize.EmptyState)
                                            )
                                        },
                                        actionText = if (uiState.searchQuery.isNotEmpty()) "Clear Search" else null,
                                        onActionClick = if (uiState.searchQuery.isNotEmpty()) { { viewModel.setSearchQuery("") } } else null,
                                        modifier = Modifier.padding(top = SiloSpacing.hero)
                                    )
                                }
                            }
                        } else {
                            VideoListLayout(
                                videos = currentVideos,
                                videoFolderMap = videoFolderMap,
                                viewMode = uiState.viewMode,
                                dateMode = if (uiState.sortCategory == SortCategory.LAST_WATCHED) CardDateMode.LAST_WATCHED else CardDateMode.PUBLISHED,
                                isSelectionMode = uiState.isSelectionMode,
                                selectedIds = uiState.selectedVideoIds,
                                expandedDownloadVideoId = expandedDownloadVideoId,
                                fetchingStreamsFor = fetchingStreamsFor,
                                fetchedStreams = fetchedStreams,
                                allDownloads = allDownloads,
                                playbackHistory = playbackHistory,
                                showContinueWatching = true,
                                onRemoveContinueWatching = { continueWatchingToRemove = it },
                                isEndReached = currentVideos.isNotEmpty() && currentVideos.size < historyLimit,
                                onVideoClick = onVideoClick,
                                onVideoLongClick = { videoId ->
                                    if (!uiState.isSelectionMode) {
                                        viewModel.toggleSelectionMode()
                                    }
                                    viewModel.toggleVideoSelection(videoId)
                                },
                                onToggleSelection = { viewModel.toggleVideoSelection(it) },
                                onFavoriteToggle = { video ->
                                    viewModel.toggleFavorite(video.id, video.favorite)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(if (video.favorite) "Removed from Favorites" else "Added to Favorites")
                                    }
                                },
                                onDownloadIconClick = { videoId ->
                                    expandedDownloadVideoId = videoId
                                    viewModel.fetchStreamsFor(videoId)
                                },
                                onDismissDownloadMenu = { expandedDownloadVideoId = null },
                                onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                onExtractAudio = { entity ->
                                    viewModel.extractAudio(entity)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Audio extraction queued") }
                                },
                                onLoadMore = viewModel::loadMoreHistory,
                                onMarkWatched = { videoId ->
                                    val video = currentVideos.find { it.id == videoId }
                                    if (video != null) {
                                        watchCountTargetVideoId = videoId
                                        watchCountTargetTitle = video.title
                                        watchCountTargetInitialCount = video.watchCount
                                        showWatchCountDialog = true
                                    }
                                },
                                fullTitles = fullTitles,
                                onCopyLink = copyVideoLink,
                                listState = tabListState,
                                gridListState = tabGridListState,
                                headerContent = headerContent
                            )
                        }
                    }

                    LibraryTab.FAVORITES -> {
                        val currentFavorites = favoriteVideos
                        if (currentFavorites == null) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
                            ) {
                                item { headerContent() }
                                item {
                                    LoadingState()
                                }
                            }
                        } else if (currentFavorites.isEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
                            ) {
                                item { headerContent() }
                                item {
                                    EmptyState(
                                        title = if (uiState.searchQuery.isNotEmpty()) "No Results Found" else "No Favorites Yet",
                                        message = if (uiState.searchQuery.isNotEmpty()) "No favorite items matched \"${uiState.searchQuery}\"" else "Tap the heart icon on any media item to save it here.",
                                        iconContent = {
                                            Icon(
                                                painter = painterResource(if (uiState.searchQuery.isNotEmpty()) R.drawable.ic_mn_search else R.drawable.ic_mn_heart),
                                                contentDescription = null,
                                                tint = SiloColors.TextSecondary,
                                                modifier = Modifier.size(SiloIconSize.EmptyState)
                                            )
                                        },
                                        actionText = if (uiState.searchQuery.isNotEmpty()) "Clear Search" else null,
                                        onActionClick = if (uiState.searchQuery.isNotEmpty()) { { viewModel.setSearchQuery("") } } else null,
                                        modifier = Modifier.padding(top = SiloSpacing.hero)
                                    )
                                }
                            }
                        } else {
                            VideoListLayout(
                                videos = currentFavorites,
                                videoFolderMap = videoFolderMap,
                                viewMode = uiState.viewMode,
                                dateMode = if (uiState.sortCategory == SortCategory.LAST_WATCHED) CardDateMode.LAST_WATCHED else CardDateMode.PUBLISHED,
                                isSelectionMode = uiState.isSelectionMode,
                                selectedIds = uiState.selectedVideoIds,
                                expandedDownloadVideoId = expandedDownloadVideoId,
                                fetchingStreamsFor = fetchingStreamsFor,
                                fetchedStreams = fetchedStreams,
                                allDownloads = allDownloads,
                                playbackHistory = playbackHistory,
                                isEndReached = currentFavorites.isNotEmpty() && currentFavorites.size < favoritesLimit,
                                onVideoClick = onVideoClick,
                                onVideoLongClick = { videoId ->
                                    if (!uiState.isSelectionMode) {
                                        viewModel.toggleSelectionMode()
                                    }
                                    viewModel.toggleVideoSelection(videoId)
                                },
                                onToggleSelection = { viewModel.toggleVideoSelection(it) },
                                onFavoriteToggle = { video ->
                                    viewModel.toggleFavorite(video.id, video.favorite)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(if (video.favorite) "Removed from Favorites" else "Added to Favorites")
                                    }
                                },
                                onDownloadIconClick = { videoId ->
                                    expandedDownloadVideoId = videoId
                                    viewModel.fetchStreamsFor(videoId)
                                },
                                onDismissDownloadMenu = { expandedDownloadVideoId = null },
                                onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                onExtractAudio = { entity ->
                                    viewModel.extractAudio(entity)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Audio extraction queued") }
                                },
                                onLoadMore = viewModel::loadMoreFavorites,
                                onMarkWatched = { videoId ->
                                    val video = currentFavorites.find { it.id == videoId }
                                    if (video != null) {
                                        watchCountTargetVideoId = videoId
                                        watchCountTargetTitle = video.title
                                        watchCountTargetInitialCount = video.watchCount
                                        showWatchCountDialog = true
                                    }
                                },
                                fullTitles = fullTitles,
                                onCopyLink = copyVideoLink,
                                listState = tabListState,
                                gridListState = tabGridListState,
                                headerContent = headerContent
                            )
                        }
                    }

                    LibraryTab.WATCHED -> {
                        val currentWatched = watchedVideos
                        if (currentWatched == null) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
                            ) {
                                item { headerContent() }
                                item {
                                    LoadingState()
                                }
                            }
                        } else if (currentWatched.isEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
                            ) {
                                item { headerContent() }
                                item {
                                    EmptyState(
                                        title = if (uiState.searchQuery.isNotEmpty()) "No Results Found" else "No Watched Videos",
                                        message = if (uiState.searchQuery.isNotEmpty()) "No watched items matched \"${uiState.searchQuery}\"" else "Completed and marked videos will be archived here.",
                                        iconContent = {
                                            Icon(
                                                painter = painterResource(if (uiState.searchQuery.isNotEmpty()) R.drawable.ic_mn_search else R.drawable.ic_mn_watched),
                                                contentDescription = null,
                                                tint = SiloColors.TextSecondary,
                                                modifier = Modifier.size(SiloIconSize.EmptyState)
                                            )
                                        },
                                        actionText = if (uiState.searchQuery.isNotEmpty()) "Clear Search" else null,
                                        onActionClick = if (uiState.searchQuery.isNotEmpty()) { { viewModel.setSearchQuery("") } } else null,
                                        modifier = Modifier.padding(top = SiloSpacing.hero)
                                    )
                                }
                            }
                        } else {
                            VideoListLayout(
                                videos = currentWatched,
                                videoFolderMap = videoFolderMap,
                                viewMode = uiState.viewMode,
                                dateMode = if (uiState.sortCategory == SortCategory.LAST_WATCHED) CardDateMode.LAST_WATCHED else CardDateMode.PUBLISHED,
                                isSelectionMode = uiState.isSelectionMode,
                                selectedIds = uiState.selectedVideoIds,
                                expandedDownloadVideoId = expandedDownloadVideoId,
                                fetchingStreamsFor = fetchingStreamsFor,
                                fetchedStreams = fetchedStreams,
                                allDownloads = allDownloads,
                                playbackHistory = playbackHistory,
                                isEndReached = currentWatched.isNotEmpty() && currentWatched.size < watchedLimit,
                                onVideoClick = onVideoClick,
                                onVideoLongClick = { videoId ->
                                    if (!uiState.isSelectionMode) {
                                        viewModel.toggleSelectionMode()
                                    }
                                    viewModel.toggleVideoSelection(videoId)
                                },
                                onToggleSelection = { viewModel.toggleVideoSelection(it) },
                                onFavoriteToggle = { video ->
                                    viewModel.toggleFavorite(video.id, video.favorite)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(if (video.favorite) "Removed from Favorites" else "Added to Favorites")
                                    }
                                },
                                onDownloadIconClick = { videoId ->
                                    expandedDownloadVideoId = videoId
                                    viewModel.fetchStreamsFor(videoId)
                                },
                                onDismissDownloadMenu = { expandedDownloadVideoId = null },
                                onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                                onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                                onExtractAudio = { entity ->
                                    viewModel.extractAudio(entity)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Audio extraction queued") }
                                },
                                onLoadMore = viewModel::loadMoreWatched,
                                onMarkWatched = { videoId ->
                                    val video = currentWatched.find { it.id == videoId }
                                    if (video != null) {
                                        watchCountTargetVideoId = videoId
                                        watchCountTargetTitle = video.title
                                        watchCountTargetInitialCount = video.watchCount
                                        showWatchCountDialog = true
                                    }
                                },
                                fullTitles = fullTitles,
                                onCopyLink = copyVideoLink,
                                listState = tabListState,
                                gridListState = tabGridListState,
                                headerContent = headerContent
                            )
                        }
                    }

                    LibraryTab.FOLDERS -> {
                        FolderContent(
                            folders = rootFolders,
                            childFolders = childFolders,
                            folderVideos = folderVideos,
                            videoFolderMap = videoFolderMap,
                            folderStatsMap = folderStatsMap,
                            selectedFolder = uiState.selectedFolder,
                            searchQuery = uiState.searchQuery,
                            viewMode = uiState.viewMode,
                            isSelectionMode = uiState.isSelectionMode,
                            selectedIds = uiState.selectedVideoIds,
                            isFolderSelectionMode = uiState.isFolderSelectionMode,
                            selectedFolderIds = uiState.selectedFolderIds,
                            expandedDownloadVideoId = expandedDownloadVideoId,
                            fetchingStreamsFor = fetchingStreamsFor,
                            fetchedStreams = fetchedStreams,
                            allDownloads = allDownloads,
                            playbackHistory = playbackHistory,
                            isEndReached = !folderVideos.isNullOrEmpty() && folderVideos!!.size < folderVideosLimit,
                            fullTitles = fullTitles,
                            onFolderClick = { viewModel.selectFolder(it) },
                            onFolderLongClick = { folderId ->
                                if (!uiState.isFolderSelectionMode) {
                                    viewModel.toggleFolderSelectionMode()
                                }
                                viewModel.toggleFolderSelection(folderId)
                            },
                            onToggleFolderSelection = { viewModel.toggleFolderSelection(it) },
                            onCreateFolderClick = { showCreateFolderDialog = true },
                            onRenameFolder = { folder ->
                                folderToRename = folder
                                renameFolderName = folder.name
                            },
                            onDeleteFolder = { folder ->
                                folderToDelete = folder
                                deleteDownloadsWithFolder = false
                            },
                            onNavigateBack = { viewModel.navigateBackFromFolder() },
                            onVideoClick = onVideoClick,
                            onVideoLongClick = { videoId ->
                                if (!uiState.isSelectionMode) {
                                    viewModel.toggleSelectionMode()
                                }
                                viewModel.toggleVideoSelection(videoId)
                            },
                            onToggleSelection = { viewModel.toggleVideoSelection(it) },
                            onFavoriteToggle = { video ->
                                viewModel.toggleFavorite(video.id, video.favorite)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(if (video.favorite) "Removed from Favorites" else "Added to Favorites")
                                }
                            },
                            onRemoveFromFolder = { videoId, folderId ->
                                viewModel.removeVideoFromFolder(videoId, folderId)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Removed from folder") }
                            },
                            onDownloadIconClick = { videoId ->
                                expandedDownloadVideoId = videoId
                                viewModel.fetchStreamsFor(videoId)
                            },
                            onDismissDownloadMenu = { expandedDownloadVideoId = null },
                            onEnqueueDownload = { info, stream -> viewModel.enqueueDownload(info, stream) },
                            onDeleteDownload = { entity -> viewModel.deleteDownload(entity) },
                            onExtractAudio = { entity ->
                                viewModel.extractAudio(entity)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Audio extraction queued") }
                            },
                            onLoadMoreVideos = viewModel::loadMoreFolderVideos,
                            onCopyLink = copyVideoLink,
                            onMarkWatched = { videoId ->
                                val video = folderVideos?.find { it.id == videoId }
                                if (video != null) {
                                    watchCountTargetVideoId = videoId
                                    watchCountTargetTitle = video.title
                                    watchCountTargetInitialCount = video.watchCount
                                    showWatchCountDialog = true
                                }
                            },
                            listState = tabListState,
                            gridListState = tabGridListState,
                            dateMode = if (uiState.sortCategory == SortCategory.LAST_WATCHED) CardDateMode.LAST_WATCHED else CardDateMode.PUBLISHED,
                            headerContent = headerContent
                        )
                    }

                    LibraryTab.PLAYLISTS -> {
                        SubscriptionsScreen(
                            sourceType = "playlist",
                            searchQuery = uiState.searchQuery,
                            viewMode = uiState.viewMode,
                            sortCategory = uiState.sortCategory,
                            sortDirection = uiState.sortDirection,
                            onSortClick = { showSortBottomSheet = true },
                            fullTitles = fullTitles,
                            showFullTitlesToggle = false,
                            listState = tabListState,
                            gridState = tabGridState,
                            onSubscriptionClick = { type, id ->
                                viewModel.openSubscription(type, id)
                                onSubscriptionClick(type, id)
                            },
                            headerContent = headerContent
                        )
                    }

                    LibraryTab.SUBSCRIPTIONS -> {
                        SubscriptionsScreen(
                            sourceType = "channel",
                            searchQuery = uiState.searchQuery,
                            viewMode = uiState.viewMode,
                            sortCategory = uiState.sortCategory,
                            sortDirection = uiState.sortDirection,
                            onSortClick = { showSortBottomSheet = true },
                            fullTitles = fullTitles,
                            showFullTitlesToggle = false,
                            listState = tabListState,
                            gridState = tabGridState,
                            onSubscriptionClick = { type, id ->
                                viewModel.openSubscription(type, id)
                                onSubscriptionClick(type, id)
                            },
                            headerContent = headerContent
                        )
                    }
                }
            }

            // Move To Folder Dialog
            if (showMoveToFolderDialog) {
                AlertDialog(
                    onDismissRequest = {
                        showMoveToFolderDialog = false
                        singleVideoToMove = null
                    },
                    containerColor = SiloColors.Raised,
                    titleContentColor = SiloColors.TextPrimary,
                    textContentColor = SiloColors.TextSecondary,
                    shape = SiloShapes.Panel,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_move),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                            Text(
                                text = "Move to Folder",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 352.dp)
                        ) {
                            if (flattenedFolders.isEmpty()) {
                                Text(
                                    text = "No folders available. Create a folder first.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SiloColors.TextSecondary,
                                    modifier = Modifier.padding(vertical = SiloSpacing.md)
                                )
                            } else {
                                fun getFolderPath(folder: FolderEntity): String {
                                    val parts = mutableListOf<String>()
                                    var curr: FolderEntity? = folder
                                    val visited = mutableSetOf<Long>()
                                    while (curr != null && visited.add(curr.id)) {
                                        parts.add(0, curr.name)
                                        curr = curr.parentId?.let { allFoldersMap[it] }
                                    }
                                    return parts.joinToString(" / ")
                                }

                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(flattenedFolders, key = { it.first.id }) { (folder, depth) ->
                                        val stats = folderStatsMap[folder.id]
                                        val itemCount = stats?.itemCount ?: 0
                                        val fullPath = getFolderPath(folder)
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(SiloShapes.Card)
                                                .clickable {
                                                    if (singleVideoToMove != null) {
                                                        viewModel.moveVideoToFolder(singleVideoToMove!!, folder.id)
                                                        singleVideoToMove = null
                                                        coroutineScope.launch {
                                                            snackbarHostState.showSnackbar("Moved to ${folder.name}")
                                                        }
                                                    } else {
                                                        val count = uiState.selectedVideoIds.size
                                                        viewModel.moveSelectedToFolder(folder.id)
                                                        coroutineScope.launch {
                                                            snackbarHostState.showSnackbar("Moved $count items to ${folder.name}")
                                                        }
                                                    }
                                                    showMoveToFolderDialog = false
                                                },
                                            shape = SiloShapes.Card,
                                            color = SiloColors.Card,
                                            border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(
                                                        start = SiloSpacing.CardPaddingCompact + (depth * 16).dp,
                                                        end = SiloSpacing.CardPaddingCompact,
                                                        top = SiloSpacing.sm,
                                                        bottom = SiloSpacing.sm
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_mn_folder),
                                                    contentDescription = null,
                                                    tint = SiloColors.Accent,
                                                    modifier = Modifier.size(SiloIconSize.Action)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = folder.name,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = FontWeight.Medium,
                                                            color = SiloColors.TextPrimary
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (depth > 0) {
                                                        Text(
                                                            text = fullPath,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = SiloColors.TextSecondary
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "$itemCount ${if (itemCount == 1) "item" else "items"}",
                                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                                    color = SiloColors.TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        SiloButton(
                            text = "Cancel",
                            onClick = {
                                showMoveToFolderDialog = false
                                singleVideoToMove = null
                            },
                            variant = SiloButtonVariant.Ghost,
                            size = SiloButtonSize.Small
                        )
                    }
                )
            }

            // Delete Folder Dialog
            folderToDelete?.let { folder ->
                AlertDialog(
                    onDismissRequest = { folderToDelete = null },
                    containerColor = SiloColors.Raised,
                    titleContentColor = SiloColors.TextPrimary,
                    textContentColor = SiloColors.TextSecondary,
                    shape = SiloShapes.Panel,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_trash),
                                contentDescription = null,
                                tint = SiloColors.Destructive,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                            Text(
                                text = "Delete Folder?",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)) {
                            Text(
                                text = "Are you sure you want to delete folder '${folder.name}'? This cannot be undone.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SiloColors.TextSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(SiloShapes.Control)
                                    .clickable { deleteDownloadsWithFolder = !deleteDownloadsWithFolder }
                                    .padding(vertical = SiloSpacing.xs)
                            ) {
                                Checkbox(
                                    checked = deleteDownloadsWithFolder,
                                    onCheckedChange = { deleteDownloadsWithFolder = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = SiloColors.Destructive,
                                        uncheckedColor = SiloColors.Border,
                                        checkmarkColor = SiloColors.TextPrimary
                                    )
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    text = "Delete downloaded videos in this folder",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.TextPrimary
                                )
                            }
                        }
                    },
                    confirmButton = {
                        SiloButton(
                            text = "Delete",
                            onClick = {
                                viewModel.deleteFolder(folder, deleteDownloadsWithFolder)
                                folderToDelete = null
                                coroutineScope.launch { snackbarHostState.showSnackbar("Folder deleted") }
                            },
                            variant = SiloButtonVariant.DangerSolid,
                            size = SiloButtonSize.Small
                        )
                    },
                    dismissButton = {
                        SiloButton(
                            text = "Cancel",
                            onClick = { folderToDelete = null },
                            variant = SiloButtonVariant.Ghost,
                            size = SiloButtonSize.Small
                        )
                    }
                )
            }

            // Rename Folder Dialog
            folderToRename?.let { folder ->
                AlertDialog(
                    onDismissRequest = { folderToRename = null },
                    containerColor = SiloColors.Raised,
                    titleContentColor = SiloColors.TextPrimary,
                    textContentColor = SiloColors.TextSecondary,
                    shape = SiloShapes.Panel,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_edit),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                            Text(
                                text = "Rename Folder",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                        }
                    },
                    text = {
                        OutlinedTextField(
                            value = renameFolderName,
                            onValueChange = { renameFolderName = it },
                            placeholder = { Text("New folder name", color = SiloColors.TextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SiloColors.Accent,
                                unfocusedBorderColor = SiloColors.Border,
                                focusedTextColor = SiloColors.TextPrimary,
                                unfocusedTextColor = SiloColors.TextPrimary,
                                cursorColor = SiloColors.Accent,
                                focusedContainerColor = SiloColors.Card,
                                unfocusedContainerColor = SiloColors.Card
                            ),
                            shape = SiloShapes.Card,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        SiloButton(
                            text = "Rename",
                            onClick = {
                                if (renameFolderName.isNotBlank()) {
                                    val newName = renameFolderName.trim()
                                    coroutineScope.launch {
                                        when (viewModel.renameFolder(folder.id, newName)) {
                                            FolderEditResult.SAVED -> {
                                                folderToRename = null
                                                snackbarHostState.showSnackbar("Folder renamed")
                                            }
                                            FolderEditResult.DUPLICATE_NAME ->
                                                snackbarHostState.showSnackbar("A folder with that name already exists here")
                                        }
                                    }
                                }
                            },
                            variant = SiloButtonVariant.Primary,
                            size = SiloButtonSize.Small,
                            enabled = renameFolderName.isNotBlank()
                        )
                    },
                    dismissButton = {
                        SiloButton(
                            text = "Cancel",
                            onClick = { folderToRename = null },
                            variant = SiloButtonVariant.Ghost,
                            size = SiloButtonSize.Small
                        )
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

            // Create Folder Dialog
            if (showCreateFolderDialog) {
                AlertDialog(
                    onDismissRequest = {
                        showCreateFolderDialog = false
                        newFolderName = ""
                    },
                    containerColor = SiloColors.Raised,
                    titleContentColor = SiloColors.TextPrimary,
                    textContentColor = SiloColors.TextSecondary,
                    shape = SiloShapes.Panel,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_folder_add),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                            Text(
                                text = if (uiState.selectedFolder != null) "New Subfolder" else "New Folder",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                        }
                    },
                    text = {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            placeholder = { Text("Folder name", color = SiloColors.TextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SiloColors.Accent,
                                unfocusedBorderColor = SiloColors.Border,
                                focusedTextColor = SiloColors.TextPrimary,
                                unfocusedTextColor = SiloColors.TextPrimary,
                                cursorColor = SiloColors.Accent,
                                focusedContainerColor = SiloColors.Card,
                                unfocusedContainerColor = SiloColors.Card
                            ),
                            shape = SiloShapes.Card,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        SiloButton(
                            text = "Create",
                            onClick = {
                                if (newFolderName.isNotBlank()) {
                                    val name = newFolderName.trim()
                                    val parentId = uiState.selectedFolder?.id
                                    coroutineScope.launch {
                                        when (viewModel.createFolder(name, parentId)) {
                                            FolderEditResult.SAVED -> {
                                                showCreateFolderDialog = false
                                                newFolderName = ""
                                                snackbarHostState.showSnackbar("Folder created")
                                            }
                                            FolderEditResult.DUPLICATE_NAME ->
                                                snackbarHostState.showSnackbar("A folder with that name already exists here")
                                        }
                                    }
                                }
                            },
                            variant = SiloButtonVariant.Primary,
                            size = SiloButtonSize.Small,
                            enabled = newFolderName.isNotBlank()
                        )
                    },
                    dismissButton = {
                        SiloButton(
                            text = "Cancel",
                            onClick = {
                                showCreateFolderDialog = false
                                newFolderName = ""
                            },
                            variant = SiloButtonVariant.Ghost,
                            size = SiloButtonSize.Small
                        )
                    }
                )
            }

            // Batch Delete Dialog
            if (showBatchDeleteDialog) {
                val count = uiState.selectedVideoIds.size
                AlertDialog(
                    onDismissRequest = { showBatchDeleteDialog = false },
                    containerColor = SiloColors.Raised,
                    titleContentColor = SiloColors.TextPrimary,
                    textContentColor = SiloColors.TextSecondary,
                    shape = SiloShapes.Panel,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_trash),
                                contentDescription = null,
                                tint = SiloColors.Destructive,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                            Text(
                                text = "Delete $count ${if (count == 1) "Video" else "Videos"}?",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ).tabular()
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)) {
                            Text(
                                text = "Are you sure you want to remove the selected videos from your library?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SiloColors.TextSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(SiloShapes.Control)
                                    .clickable { deleteDownloadsWithBatch = !deleteDownloadsWithBatch }
                                    .padding(vertical = SiloSpacing.xs)
                            ) {
                                Checkbox(
                                    checked = deleteDownloadsWithBatch,
                                    onCheckedChange = { deleteDownloadsWithBatch = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = SiloColors.Destructive,
                                        uncheckedColor = SiloColors.Border,
                                        checkmarkColor = SiloColors.TextPrimary
                                    )
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    text = "Delete downloaded files from storage",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.TextPrimary
                                )
                            }
                        }
                    },
                    confirmButton = {
                        SiloButton(
                            text = "Delete",
                            onClick = {
                                viewModel.deleteSelectedVideos(deleteDownloadsWithBatch)
                                showBatchDeleteDialog = false
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Deleted $count ${if (count == 1) "video" else "videos"}")
                                }
                            },
                            variant = SiloButtonVariant.DangerSolid,
                            size = SiloButtonSize.Small
                        )
                    },
                    dismissButton = {
                        SiloButton(
                            text = "Cancel",
                            onClick = { showBatchDeleteDialog = false },
                            variant = SiloButtonVariant.Ghost,
                            size = SiloButtonSize.Small
                        )
                    }
                )
            }

            // Folder Batch Delete Dialog
            if (showFolderBatchDeleteDialog) {
                val count = uiState.selectedFolderIds.size
                AlertDialog(
                    onDismissRequest = { showFolderBatchDeleteDialog = false },
                    containerColor = SiloColors.Raised,
                    titleContentColor = SiloColors.TextPrimary,
                    textContentColor = SiloColors.TextSecondary,
                    shape = SiloShapes.Panel,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_trash),
                                contentDescription = null,
                                tint = SiloColors.Destructive,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                            Text(
                                text = "Delete $count ${if (count == 1) "Folder" else "Folders"}?",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ).tabular()
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)) {
                            Text(
                                text = "This deletes the selected folders and their subfolders. Videos remain in your library unless you also delete downloaded files.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SiloColors.TextSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(SiloShapes.Control)
                                    .clickable { deleteDownloadsWithFolderBatch = !deleteDownloadsWithFolderBatch }
                                    .padding(vertical = SiloSpacing.xs)
                            ) {
                                Checkbox(
                                    checked = deleteDownloadsWithFolderBatch,
                                    onCheckedChange = { deleteDownloadsWithFolderBatch = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = SiloColors.Destructive,
                                        uncheckedColor = SiloColors.Border,
                                        checkmarkColor = SiloColors.TextPrimary
                                    )
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    text = "Also delete downloaded files",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.TextPrimary
                                )
                            }
                        }
                    },
                    confirmButton = {
                        SiloButton(
                            text = "Delete",
                            onClick = {
                                viewModel.deleteSelectedFolders(deleteDownloadsWithFolderBatch)
                                showFolderBatchDeleteDialog = false
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Deleted $count ${if (count == 1) "folder" else "folders"}")
                                }
                            },
                            variant = SiloButtonVariant.DangerSolid,
                            size = SiloButtonSize.Small
                        )
                    },
                    dismissButton = {
                        SiloButton(
                            text = "Cancel",
                            onClick = { showFolderBatchDeleteDialog = false },
                            variant = SiloButtonVariant.Ghost,
                            size = SiloButtonSize.Small
                        )
                    }
                )
            }

            // Sort Bottom Sheet
            if (showSortBottomSheet) {
                val sortOptions = SiloSortOption.DefaultMediaOptions
                val rawSelectedSortBy = when (uiState.sortCategory) {
                    SortCategory.DATE_PUBLISHED -> "DATE_PUBLISHED"
                    SortCategory.LAST_WATCHED -> "LAST_WATCHED"
                    SortCategory.DATE_ADDED -> "DATE_ADDED"
                    SortCategory.NAME -> "TITLE"
                    SortCategory.DURATION -> "DURATION"
                    SortCategory.SIZE -> "SIZE"
                }
                val resolvedSortBy = if (sortOptions.any { it.id.equals(rawSelectedSortBy, ignoreCase = true) }) {
                    rawSelectedSortBy
                } else {
                    sortOptions.firstOrNull()?.id ?: "DATE_PUBLISHED"
                }
                SiloSortBottomSheet(
                    onDismissRequest = { showSortBottomSheet = false },
                    selectedSortBy = resolvedSortBy,
                    isAscending = uiState.sortDirection == SortDirection.ASC,
                    onSortSelected = { sortBy, isAscending ->
                        val cat = when (sortBy.uppercase()) {
                            "DATE_PUBLISHED" -> SortCategory.DATE_PUBLISHED
                            "LAST_WATCHED" -> SortCategory.LAST_WATCHED
                            "DATE_ADDED", "DATE" -> SortCategory.DATE_ADDED
                            "TITLE", "NAME" -> SortCategory.NAME
                            "DURATION" -> SortCategory.DURATION
                            "SIZE" -> SortCategory.SIZE
                            else -> SortCategory.DATE_PUBLISHED
                        }
                        val dir = if (isAscending) SortDirection.ASC else SortDirection.DESC
                        viewModel.setSort(cat, dir)
                    },
                    options = sortOptions
                )
            }
        }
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

private fun VideoEntity.toExtractedVideoInfo() = ExtractedVideoInfo(
    videoId = id,
    title = title,
    channelName = channelName,
    channelId = channelId,
    durationSeconds = durationSeconds,
    thumbnailUrl = thumbnailUrl,
    description = description,
    uploadDate = uploadDate
)

/**
 * Design 2.0 Pill Search Bar for Silo Library.
 */
/**
 * Leading header block containing PillTabRow, SearchBar, Secondary Filter controls, stats line, and breadcrumbs.
 * This is rendered as the leading item in Lazy lists/grids so it scrolls with the content.
 */
@Composable
private fun LibraryHeaderBlock(
    currentTab: LibraryTab,
    tabScrollState: ScrollState = rememberScrollState(),
    searchQuery: String,
    onTabSelect: (LibraryTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    showSecondaryFilters: Boolean,
    mediaTypeFilter: MediaTypeFilter,
    onMediaTypeFilterChange: (MediaTypeFilter) -> Unit,
    sortCategory: SortCategory,
    sortDirection: SortDirection,
    onSortClick: () -> Unit,
    historyStats: Pair<Int, Long>,
    watchedCount: Int,
    favoritesCount: Int,
    rootFoldersCount: Int,
    childFoldersCount: Int,
    folderVideosCount: Int,
    selectedFolder: FolderEntity?,
    playlistsCount: Int,
    channelsCount: Int,
    folderStack: List<FolderEntity>,
    fullTitles: Boolean = false,
    onFullTitlesChange: (Boolean) -> Unit = {},
    onCrumbClick: (Int) -> Unit,
    onNavigateBackFromFolder: () -> Unit,
    onCreateSubfolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        val tabs = listOf(
            LibraryTab.HISTORY,
            LibraryTab.WATCHED,
            LibraryTab.FOLDERS,
            LibraryTab.FAVORITES,
            LibraryTab.PLAYLISTS,
            LibraryTab.SUBSCRIPTIONS
        )

        PillTabRow(
            items = tabs,
            selected = currentTab,
            onSelect = onTabSelect,
            label = { it.label },
            iconRes = { tab ->
                when (tab) {
                    LibraryTab.HISTORY -> R.drawable.ic_mn_history
                    LibraryTab.WATCHED -> R.drawable.ic_mn_watched
                    LibraryTab.FOLDERS -> R.drawable.ic_mn_folder
                    LibraryTab.FAVORITES -> R.drawable.ic_mn_heart
                    LibraryTab.PLAYLISTS -> R.drawable.ic_mn_playlist
                    LibraryTab.SUBSCRIPTIONS -> R.drawable.ic_mn_channel
                }
            },
            scrollState = tabScrollState,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    val fadePx = 18.dp.toPx()
                    if (tabScrollState.canScrollBackward && fadePx > 0f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.Black),
                                startX = 0f,
                                endX = fadePx
                            ),
                            topLeft = Offset.Zero,
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    if (tabScrollState.canScrollForward && fadePx > 0f && size.width > fadePx) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startX = size.width - fadePx,
                                endX = size.width
                            ),
                            topLeft = Offset(size.width - fadePx, 0f),
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn
                        )
                    }
                },
            contentPadding = PaddingValues(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xs)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibrarySearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Search ${currentTab.label.lowercase()}...",
                modifier = Modifier.weight(1f)
            )

            FullTitlesToggle(
                checked = fullTitles,
                onCheckedChange = onFullTitlesChange
            )
        }

        if (currentTab == LibraryTab.FOLDERS && selectedFolder != null) {
            FolderBreadcrumbs(
                stack = folderStack,
                onCrumbClick = onCrumbClick,
                onNavigateBack = onNavigateBackFromFolder,
                onCreateSubfolder = onCreateSubfolderClick
            )
        }

        if (showSecondaryFilters) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentTab !in listOf(LibraryTab.PLAYLISTS, LibraryTab.SUBSCRIPTIONS)) {
                    listOf(
                        MediaTypeFilter.ALL,
                        MediaTypeFilter.VIDEO,
                        MediaTypeFilter.AUDIO
                    ).forEach { filter ->
                        val isFilterSelected = mediaTypeFilter == filter
                        SiloChip(
                            label = filter.label,
                            selected = isFilterSelected,
                            onClick = { onMediaTypeFilterChange(filter) },
                            shape = SiloShapes.Chip,
                            leadingIcon = when (filter) {
                                MediaTypeFilter.VIDEO -> ({
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_video),
                                        contentDescription = null,
                                        tint = if (isFilterSelected) SiloColors.TextPrimary else SiloColors.TextSecondary,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                })
                                MediaTypeFilter.AUDIO -> ({
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_music),
                                        contentDescription = null,
                                        tint = if (isFilterSelected) SiloColors.TextPrimary else SiloColors.TextSecondary,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                })
                                else -> null
                            }
                        )
                    }
                }

                val sortLabel = sortCategory.label
                val sortDirectionSymbol = if (sortDirection == SortDirection.ASC) "↑" else "↓"

                SiloChip(
                    label = "$sortLabel $sortDirectionSymbol",
                    selected = false,
                    onClick = onSortClick,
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
            }
        }

        if (!(currentTab == LibraryTab.FOLDERS && selectedFolder == null)) {
            LibraryStatsLine(
                tab = currentTab,
                historyCount = historyStats.first,
                historyWatchTimeMs = historyStats.second,
                watchedCount = watchedCount,
                favoritesCount = favoritesCount,
                rootFoldersCount = rootFoldersCount,
                childFoldersCount = childFoldersCount,
                folderVideosCount = folderVideosCount,
                selectedFolder = selectedFolder,
                playlistsCount = playlistsCount,
                channelsCount = channelsCount
            )
        }
    }
}

@Composable
private fun RootFolderHeaderRow(
    count: Int,
    onCreateFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$count ${if (count == 1) "Folder" else "Folders"}",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = SiloColors.TextSecondary
            ).tabular()
        )

        SiloButton(
            text = "New Folder",
            onClick = onCreateFolderClick,
            variant = SiloButtonVariant.Primary,
            size = SiloButtonSize.Small,
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_folder_add),
                    contentDescription = null,
                    modifier = Modifier.size(SiloIconSize.Small)
                )
            }
        )
    }
}

@Composable
private fun LibrarySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search videos, folders, channels...",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(SiloSizes.ButtonDefault),
        shape = CircleShape,
        color = SiloColors.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SiloSpacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mn_search),
                contentDescription = "Search",
                tint = SiloColors.TextSecondary,
                modifier = Modifier.size(SiloIconSize.Default)
            )

            Spacer(Modifier.width(SiloSpacing.InlineGap))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = SiloColors.TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = SiloColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(SiloColors.Accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (query.isNotEmpty()) {
                SiloIconButton(
                    onClick = { onQueryChange("") },
                    size = SiloIconButtonSize.ExtraSmall,
                    contentDescription = "Clear search"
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

/**
 * Bottom Action Bar for multi-item selection actions.
 */
@Composable
private fun <T> BatchSelectionBar(
    selectedCount: Int,
    allIds: List<T>,
    selectedIds: Set<T>,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onDelete: () -> Unit,
    onMove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isAllSelected = allIds.isNotEmpty() && selectedIds.containsAll(allIds)

    Surface(
        modifier = modifier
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
            // Count and Select All toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
            ) {
                Text(
                    text = "$selectedCount selected",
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
                            onClearSelection()
                        } else {
                            onSelectAll()
                        }
                    },
                    shape = SiloShapes.Chip
                )
            }

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Move Button (optional, for videos)
                if (onMove != null) {
                    SiloButton(
                        text = "Move",
                        onClick = onMove,
                        variant = SiloButtonVariant.Secondary,
                        size = SiloButtonSize.Small,
                        enabled = selectedCount > 0,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_move),
                                contentDescription = "Move",
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                        }
                    )
                }

                // Delete Button
                SiloIconButton(
                    onClick = onDelete,
                    size = SiloIconButtonSize.Small,
                    enabled = selectedCount > 0,
                    tint = SiloColors.Destructive,
                    contentDescription = "Delete selected"
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_trash),
                        contentDescription = null,
                        tint = if (selectedCount > 0) SiloColors.Destructive else SiloColors.Destructive.copy(alpha = 0.4f),
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }

                // Close / Cancel Button
                SiloIconButton(
                    onClick = onClearSelection,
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

/**
 * Breadcrumbs path bar when navigating through folders.
 */
@Composable
private fun FolderBreadcrumbs(
    stack: List<FolderEntity>,
    onCrumbClick: (Int) -> Unit,
    onNavigateBack: () -> Unit,
    onCreateSubfolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
        ) {
            Text(
                text = "Folders",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (stack.isEmpty()) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (stack.isEmpty()) SiloColors.Accent else SiloColors.TextSecondary
                ),
                modifier = Modifier.clickable { onCrumbClick(-1) }
            )

            stack.forEachIndexed { index, folder ->
                Icon(
                    painter = painterResource(R.drawable.ic_mn_chevron_right),
                    contentDescription = null,
                    tint = SiloColors.TextSecondary.copy(alpha = 0.6f),
                    modifier = Modifier.size(SiloIconSize.Small)
                )

                val isLast = index == stack.size - 1
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isLast) SiloColors.Accent else SiloColors.TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onCrumbClick(index) }
                )
            }
        }

        SiloIconButton(
            onClick = onCreateSubfolder,
            size = SiloIconButtonSize.Small,
            contentDescription = "New subfolder"
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mn_folder_add),
                contentDescription = null,
                tint = SiloColors.Accent,
                modifier = Modifier.size(SiloIconSize.Default)
            )
        }
    }
}

private data class ContinueWatchingItem(
    val video: VideoEntity,
    val positionMillis: Long,
    val progressFraction: Float
)

@Composable
private fun ContinueWatchingRow(
    items: List<ContinueWatchingItem>,
    onVideoClick: (String) -> Unit,
    onRemoveVideo: (VideoEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = SiloSpacing.sm)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = SiloSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mn_history),
                contentDescription = null,
                tint = SiloColors.Accent,
                modifier = Modifier.size(SiloIconSize.Small)
            )
            Spacer(Modifier.width(SiloSpacing.InlineGap))
            Text(
                text = "Continue watching",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = SiloColors.TextPrimary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = SiloSpacing.sm)
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
        ) {
            items.forEach { item ->
                key("cw_${item.video.id}") {
                    ContinueWatchingCard(
                        video = item.video,
                        positionMillis = item.positionMillis,
                        progressFraction = item.progressFraction,
                        onClick = { onVideoClick(item.video.id) },
                        onRemove = { onRemoveVideo(item.video) },
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueWatchingCard(
    video: VideoEntity,
    positionMillis: Long,
    progressFraction: Float,
    onClick: () -> Unit,
    onRemove: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val posSeconds = positionMillis / 1000
    val posLabel = if (posSeconds > 0) "Left off ${UiUtils.formatDuration(posSeconds)}" else ""
    val isAudio = video.mediaType.equals("AUDIO", ignoreCase = true)

    GlassCard(
        onClick = null,
        modifier = modifier
            .width(220.dp)
            .clip(SiloShapes.Card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onRemove
            ),
        shape = SiloShapes.Card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        placeholder = ColorPainter(SiloColors.ThumbnailPlaceholder),
                        error = ColorPainter(SiloColors.ThumbnailPlaceholder),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Media type badge - top start
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(SiloSpacing.sm)
                            .background(
                                color = if (isAudio) SiloColors.AccentDeep.copy(alpha = 0.85f) else SiloColors.PlayerSurface.copy(alpha = 0.7f),
                                shape = SiloShapes.Keycap
                            )
                            .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                    ) {
                        Icon(
                            painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                            contentDescription = if (isAudio) "Audio" else "Video",
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }

                    // Top-Right Remove from Continue Watching button
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(SiloSpacing.sm)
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

                    // Play icon in center
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(40.dp)
                            .background(
                                color = SiloColors.PlayerSurface.copy(alpha = 0.7f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_play),
                            contentDescription = "Play",
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(SiloIconSize.Action)
                        )
                    }

                    // Duration badge - bottom right
                    if (video.durationSeconds > 0) {
                        Text(
                            text = UiUtils.formatDuration(video.durationSeconds),
                            color = SiloColors.TextPrimary,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(SiloSpacing.sm)
                                .background(
                                    color = SiloColors.PlayerSurface.copy(alpha = 0.75f),
                                    shape = SiloShapes.Keycap
                                )
                                .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                        )
                    }

                    // Playback progress bar at bottom edge
                    if (progressFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(SiloSpacing.xs)
                                .align(Alignment.BottomCenter)
                                .background(SiloColors.ProgressTrack.copy(alpha = 0.4f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                    .height(SiloSpacing.xs)
                                    .background(SiloColors.YouTubeRed)
                            )
                        }
                    }
                }

                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SiloColors.TextPrimary,
                    maxLines = if (LocalFullTitles.current) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(
                        start = SiloSpacing.CardPaddingCompact,
                        end = SiloSpacing.CardPaddingCompact,
                        top = SiloSpacing.CardPaddingCompact
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = SiloSpacing.CardPaddingCompact,
                        end = SiloSpacing.CardPaddingCompact,
                        top = SiloSpacing.xs,
                        bottom = SiloSpacing.CardPaddingCompact
                    )
            ) {
                if (video.channelName.isNotEmpty()) {
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = SiloColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (posLabel.isNotEmpty()) {
                    Text(
                        text = posLabel,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = SiloColors.Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoListLayout(
    videos: List<VideoEntity>,
    videoFolderMap: Map<String, List<FolderEntity>>,
    viewMode: ViewMode,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    onVideoClick: (String) -> Unit,
    onVideoLongClick: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onFavoriteToggle: (VideoEntity) -> Unit,
    expandedDownloadVideoId: String?,
    fetchingStreamsFor: String?,
    fetchedStreams: ExtractedVideoInfo?,
    allDownloads: List<DownloadEntity>,
    playbackHistory: List<HistoryEntity>,
    onDownloadIconClick: (String) -> Unit,
    onDismissDownloadMenu: () -> Unit,
    onEnqueueDownload: (ExtractedVideoInfo, StreamSource) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onExtractAudio: (DownloadEntity) -> Unit,
    onLoadMore: (() -> Unit)? = null,
    onMarkWatched: (String) -> Unit = {},
    onCopyLink: ((String) -> Unit)? = null,
    showContinueWatching: Boolean = false,
    onRemoveContinueWatching: (VideoEntity) -> Unit = {},
    isEndReached: Boolean = false,
    fullTitles: Boolean? = null,
    dateMode: CardDateMode = CardDateMode.PUBLISHED,
    listState: LazyListState = rememberLazyListState(),
    gridListState: LazyListState = rememberLazyListState(),
    headerContent: @Composable () -> Unit = {}
) {
    val onMoveToFolderClick = LocalMoveToFolder.current

    val continueWatchingList = remember(videos, playbackHistory, showContinueWatching) {
        if (!showContinueWatching) {
            emptyList()
        } else {
            videos.mapNotNull { video ->
                val history = playbackHistory.find { it.videoId == video.id }
                val positionMillis = history?.positionMillis ?: 0L
                val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                    ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                } else 0f

                if (progressFraction > 0f && progressFraction < 0.95f) {
                    ContinueWatchingItem(video, positionMillis, progressFraction)
                } else {
                    null
                }
            }
        }
    }

    if (onLoadMore != null) {
        val shouldLoadMoreGrid = remember {
            derivedStateOf {
                val layoutInfo = gridListState.layoutInfo
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisibleItem >= totalItems - 5 && totalItems > 0
            }
        }
        val shouldLoadMoreList = remember {
            derivedStateOf {
                val layoutInfo = listState.layoutInfo
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisibleItem >= totalItems - 5 && totalItems > 0
            }
        }
        LaunchedEffect(shouldLoadMoreGrid.value) {
            if (shouldLoadMoreGrid.value) {
                onLoadMore()
            }
        }
        LaunchedEffect(shouldLoadMoreList.value) {
            if (shouldLoadMoreList.value) {
                onLoadMore()
            }
        }
    }

    if (viewMode == ViewMode.GRID) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SiloSpacing.ScreenHorizontal)
        ) {
            val columns = (maxWidth / 160.dp).toInt().coerceAtLeast(1)
            val videoRows = remember(videos, columns) { videos.chunked(columns) }

            LazyColumn(
                state = gridListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = SiloSpacing.ListBottomClearance),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
            ) {
                item(key = "header") {
                    headerContent()
                }
                if (continueWatchingList.isNotEmpty()) {
                    item(key = "continue_watching") {
                        ContinueWatchingRow(
                            items = continueWatchingList,
                            onVideoClick = onVideoClick,
                            onRemoveVideo = onRemoveContinueWatching
                        )
                    }
                    item(key = "all_videos_header") {
                        Text(
                            text = "All videos",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SiloColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xs)
                        )
                    }
                }
                items(
                    items = videoRows,
                    key = { row -> "row_${row.joinToString(",") { it.id }}" }
                ) { rowVideos ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                    ) {
                        rowVideos.forEach { video ->
                            val history = playbackHistory.find { it.videoId == video.id }
                            val positionMillis = history?.positionMillis ?: 0L
                            val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            UnifiedVideoCard(
                                title = video.title,
                                channelName = video.channelName,
                                thumbnailUrl = video.thumbnailUrl,
                                durationSeconds = video.durationSeconds,
                                uploadDate = video.uploadDate,
                                lastWatchedAt = listOfNotNull(video.lastPlayedAt, history?.playedAt).maxOrNull(),
                                dateMode = dateMode,
                                isFavorite = video.favorite,
                                isDownloaded = video.localFilePath.isNotEmpty() && File(video.localFilePath).exists(),
                                isSelected = selectedIds.contains(video.id),
                                playbackProgressFraction = progressFraction,
                                watchCount = video.watchCount,
                                folders = videoFolderMap[video.id] ?: emptyList(),
                                mediaType = video.mediaType,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                config = VideoCardConfig(
                                    showFavoriteButton = !isSelectionMode,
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
                                onClick = { if (isSelectionMode) onToggleSelection(video.id) else onVideoClick(video.id) },
                                onLongClick = { onVideoLongClick(video.id) },
                                onFavoriteToggle = { onFavoriteToggle(video) },
                                onMoveToFolder = { onMoveToFolderClick(video.id) },
                                onDownloadClick = { onDownloadIconClick(video.id) },
                                onMarkWatched = { onMarkWatched(video.id) },
                                onCopyLink = onCopyLink?.let { cb -> { cb(video.id) } },
                                onSelectionToggle = { onToggleSelection(video.id) },
                                downloadMenuContent = {
                                    QuickDownloadMenu(
                                        isExpanded = expandedDownloadVideoId == video.id,
                                        onDismiss = onDismissDownloadMenu,
                                        isFetching = fetchingStreamsFor == video.id,
                                        fetchedStreams = fetchedStreams,
                                        allDownloads = allDownloads,
                                        videoId = video.id,
                                        onEnqueueDownload = onEnqueueDownload,
                                        onDeleteDownload = onDeleteDownload,
                                        onExtractAudio = onExtractAudio
                                    )
                                }
                            )
                        }
                        repeat(columns - rowVideos.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (isEndReached) {
                    item(key = "end_of_list") {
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
            contentPadding = PaddingValues(bottom = SiloSpacing.ListBottomClearance),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
        ) {
            item {
                headerContent()
            }
            if (continueWatchingList.isNotEmpty()) {
                item {
                    ContinueWatchingRow(
                        items = continueWatchingList,
                        onVideoClick = onVideoClick,
                        onRemoveVideo = onRemoveContinueWatching
                    )
                }
                item {
                    Text(
                        text = "All videos",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SiloColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xs)
                    )
                }
            }
            items(videos, key = { it.id }) { video ->
                val history = playbackHistory.find { it.videoId == video.id }
                val positionMillis = history?.positionMillis ?: 0L
                val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                    ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                } else 0f

                UnifiedVideoRow(
                    title = video.title,
                    channelName = video.channelName,
                    thumbnailUrl = video.thumbnailUrl,
                    durationSeconds = video.durationSeconds,
                    uploadDate = video.uploadDate,
                    lastWatchedAt = listOfNotNull(video.lastPlayedAt, history?.playedAt).maxOrNull(),
                    dateMode = dateMode,
                    isFavorite = video.favorite,
                    isDownloaded = video.localFilePath.isNotEmpty() && File(video.localFilePath).exists(),
                    isSelected = selectedIds.contains(video.id),
                    playbackProgressFraction = progressFraction,
                    watchCount = video.watchCount,
                    folders = videoFolderMap[video.id] ?: emptyList(),
                    mediaType = video.mediaType,
                    config = VideoCardConfig(
                        showFavoriteButton = !isSelectionMode,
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
                    onClick = { if (isSelectionMode) onToggleSelection(video.id) else onVideoClick(video.id) },
                    onLongClick = { onVideoLongClick(video.id) },
                    onFavoriteToggle = { onFavoriteToggle(video) },
                    onMoveToFolder = { onMoveToFolderClick(video.id) },
                    onDownloadClick = { onDownloadIconClick(video.id) },
                    onMarkWatched = { onMarkWatched(video.id) },
                    onCopyLink = onCopyLink?.let { cb -> { cb(video.id) } },
                    onSelectionToggle = { onToggleSelection(video.id) },
                    downloadMenuContent = {
                        QuickDownloadMenu(
                            isExpanded = expandedDownloadVideoId == video.id,
                            onDismiss = onDismissDownloadMenu,
                            isFetching = fetchingStreamsFor == video.id,
                            fetchedStreams = fetchedStreams,
                            allDownloads = allDownloads,
                            videoId = video.id,
                            onEnqueueDownload = onEnqueueDownload,
                            onDeleteDownload = onDeleteDownload,
                            onExtractAudio = onExtractAudio
                        )
                    }
                )
            }
            if (isEndReached) {
                item {
                    EndOfListIndicator()
                }
            }
        }
    }
}

@Composable
private fun FolderContent(
    folders: List<FolderEntity>?,
    childFolders: List<FolderEntity>,
    folderVideos: List<VideoEntity>?,
    videoFolderMap: Map<String, List<FolderEntity>>,
    folderStatsMap: Map<Long, FolderStats>,
    selectedFolder: FolderEntity?,
    searchQuery: String,
    viewMode: ViewMode,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    isFolderSelectionMode: Boolean,
    selectedFolderIds: Set<Long>,
    onFolderClick: (FolderEntity) -> Unit,
    onFolderLongClick: (Long) -> Unit,
    onToggleFolderSelection: (Long) -> Unit,
    onCreateFolderClick: () -> Unit,
    onRenameFolder: (FolderEntity) -> Unit,
    onDeleteFolder: (FolderEntity) -> Unit,
    onNavigateBack: () -> Unit,
    onVideoClick: (String) -> Unit,
    onVideoLongClick: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onFavoriteToggle: (VideoEntity) -> Unit,
    onRemoveFromFolder: (String, Long) -> Unit,
    expandedDownloadVideoId: String?,
    fetchingStreamsFor: String?,
    fetchedStreams: ExtractedVideoInfo?,
    allDownloads: List<DownloadEntity>,
    playbackHistory: List<HistoryEntity>,
    onDownloadIconClick: (String) -> Unit,
    onDismissDownloadMenu: () -> Unit,
    onEnqueueDownload: (ExtractedVideoInfo, StreamSource) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onExtractAudio: (DownloadEntity) -> Unit,
    onLoadMoreVideos: (() -> Unit)? = null,
    onMarkWatched: (String) -> Unit = {},
    onCopyLink: ((String) -> Unit)? = null,
    isEndReached: Boolean = false,
    fullTitles: Boolean? = null,
    dateMode: CardDateMode = CardDateMode.PUBLISHED,
    listState: LazyListState = rememberLazyListState(),
    gridListState: LazyListState = rememberLazyListState(),
    headerContent: @Composable () -> Unit = {}
) {
    if (onLoadMoreVideos != null) {
        val shouldLoadMoreGrid = remember {
            derivedStateOf {
                val layoutInfo = gridListState.layoutInfo
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisibleItem >= totalItems - 5 && totalItems > 0
            }
        }
        val shouldLoadMoreList = remember {
            derivedStateOf {
                val layoutInfo = listState.layoutInfo
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisibleItem >= totalItems - 5 && totalItems > 0
            }
        }
        LaunchedEffect(shouldLoadMoreGrid.value) {
            if (shouldLoadMoreGrid.value) {
                onLoadMoreVideos()
            }
        }
        LaunchedEffect(shouldLoadMoreList.value) {
            if (shouldLoadMoreList.value) {
                onLoadMoreVideos()
            }
        }
    }

    if (selectedFolder == null && folders == null) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SiloSpacing.ScreenHorizontal)
        ) {
            item { headerContent() }
            item {
                LoadingState()
            }
        }
    } else if (selectedFolder != null && folderVideos == null) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SiloSpacing.ScreenHorizontal)
        ) {
            item { headerContent() }
            item {
                LoadingState()
            }
        }
    } else if (selectedFolder == null && searchQuery.isEmpty()) {
        val nonNullFolders = folders ?: emptyList()
        if (nonNullFolders.isEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
            ) {
                item { headerContent() }
                item {
                    RootFolderHeaderRow(
                        count = nonNullFolders.size,
                        onCreateFolderClick = onCreateFolderClick
                    )
                }
                item {
                    EmptyState(
                        title = "No Folders Yet",
                        message = "Create folders to organize videos into custom offline or online collections.",
                        iconContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_folder),
                                contentDescription = null,
                                tint = SiloColors.TextSecondary,
                                modifier = Modifier.size(SiloIconSize.EmptyState)
                            )
                        },
                        actionText = "Create Folder",
                        onActionClick = onCreateFolderClick,
                        modifier = Modifier.padding(top = SiloSpacing.hero)
                    )
                }
            }
        } else {
            if (viewMode == ViewMode.GRID) {
                val folderRows = remember(nonNullFolders) { nonNullFolders.chunked(2) }
                LazyColumn(
                    state = gridListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = SiloSpacing.ScreenHorizontal),
                    contentPadding = PaddingValues(bottom = SiloSpacing.ListBottomClearance),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    item(key = "header") {
                        headerContent()
                    }
                    item(key = "root_folder_header") {
                        RootFolderHeaderRow(
                            count = nonNullFolders.size,
                            onCreateFolderClick = onCreateFolderClick
                        )
                    }
                    items(
                        items = folderRows,
                        key = { row -> "folder_row_${row.joinToString(",") { it.id.toString() }}" }
                    ) { rowFolders ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                        ) {
                            rowFolders.forEach { folder ->
                                FolderCard(
                                    folder = folder,
                                    stats = folderStatsMap[folder.id],
                                    fullTitles = fullTitles,
                                    isSelectionMode = isFolderSelectionMode,
                                    isSelected = selectedFolderIds.contains(folder.id),
                                    onClick = { if (isFolderSelectionMode) onToggleFolderSelection(folder.id) else onFolderClick(folder) },
                                    onLongClick = { onFolderLongClick(folder.id) },
                                    onToggleSelection = { onToggleFolderSelection(folder.id) },
                                    onRename = { onRenameFolder(folder) },
                                    onDelete = { onDeleteFolder(folder) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            if (rowFolders.size < 2) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    item(key = "end_of_list") {
                        EndOfListIndicator()
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = SiloSpacing.ScreenHorizontal),
                    contentPadding = PaddingValues(bottom = SiloSpacing.ListBottomClearance),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    item {
                        headerContent()
                    }
                    item {
                        RootFolderHeaderRow(
                            count = nonNullFolders.size,
                            onCreateFolderClick = onCreateFolderClick
                        )
                    }
                    items(nonNullFolders, key = { it.id }) { folder ->
                        FolderRow(
                            folder = folder,
                            stats = folderStatsMap[folder.id],
                            fullTitles = fullTitles,
                            isSelectionMode = isFolderSelectionMode,
                            isSelected = selectedFolderIds.contains(folder.id),
                            onClick = { if (isFolderSelectionMode) onToggleFolderSelection(folder.id) else onFolderClick(folder) },
                            onLongClick = { onFolderLongClick(folder.id) },
                            onToggleSelection = { onToggleFolderSelection(folder.id) },
                            onRename = { onRenameFolder(folder) },
                            onDelete = { onDeleteFolder(folder) }
                        )
                    }
                    item {
                        EndOfListIndicator()
                    }
                }
            }
        }
    } else {
        val nonNullFolders = folders ?: emptyList()
        val currentFolders = if (selectedFolder == null) nonNullFolders else childFolders
        val currentVideos = folderVideos ?: emptyList()

        if (currentFolders.isEmpty() && currentVideos.isEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SiloSpacing.ScreenHorizontal)
            ) {
                item { headerContent() }
                if (selectedFolder == null) {
                    item {
                        RootFolderHeaderRow(
                            count = nonNullFolders.size,
                            onCreateFolderClick = onCreateFolderClick
                        )
                    }
                }
                item {
                    EmptyState(
                        title = if (searchQuery.isNotEmpty()) "No Results Found" else "Folder is Empty",
                        message = if (searchQuery.isNotEmpty()) "No items matching \"$searchQuery\" in this folder." else "Add videos to this folder from the video action menus.",
                        iconContent = {
                            Icon(
                                painter = painterResource(if (searchQuery.isNotEmpty()) R.drawable.ic_mn_search else R.drawable.ic_mn_folder),
                                contentDescription = null,
                                tint = SiloColors.TextSecondary,
                                modifier = Modifier.size(SiloIconSize.EmptyState)
                            )
                        },
                        modifier = Modifier.padding(top = SiloSpacing.hero)
                    )
                }
            }
        } else {
            if (viewMode == ViewMode.GRID) {
                val folderRows = remember(currentFolders) { currentFolders.chunked(2) }
                val videoRows = remember(currentVideos) { currentVideos.chunked(2) }
                LazyColumn(
                    state = gridListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = SiloSpacing.ScreenHorizontal),
                    contentPadding = PaddingValues(bottom = SiloSpacing.ListBottomClearance),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    item(key = "header") {
                        headerContent()
                    }
                    if (selectedFolder == null) {
                        item(key = "root_folder_header") {
                            RootFolderHeaderRow(
                                count = nonNullFolders.size,
                                onCreateFolderClick = onCreateFolderClick
                            )
                        }
                    }
                    if (currentFolders.isNotEmpty()) {
                        item(key = "folders_section_header") {
                            Text(
                                text = if (searchQuery.isNotEmpty()) "Folders" else "Subfolders",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ),
                                modifier = Modifier.padding(vertical = SiloSpacing.xs)
                            )
                        }
                        items(
                            items = folderRows,
                            key = { row -> "folder_row_${row.joinToString(",") { it.id.toString() }}" }
                        ) { rowFolders ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                            ) {
                                rowFolders.forEach { folder ->
                                    FolderCard(
                                        folder = folder,
                                        stats = folderStatsMap[folder.id],
                                        fullTitles = fullTitles,
                                        isSelectionMode = isFolderSelectionMode,
                                        isSelected = selectedFolderIds.contains(folder.id),
                                        onClick = { if (isFolderSelectionMode) onToggleFolderSelection(folder.id) else onFolderClick(folder) },
                                        onLongClick = { onFolderLongClick(folder.id) },
                                        onToggleSelection = { onToggleFolderSelection(folder.id) },
                                        onRename = { onRenameFolder(folder) },
                                        onDelete = { onDeleteFolder(folder) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                                if (rowFolders.size < 2) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (currentVideos.isNotEmpty()) {
                        item(key = "videos_section_header") {
                            Text(
                                text = "Videos (${currentVideos.size})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ).tabular(),
                                modifier = Modifier.padding(vertical = SiloSpacing.xs)
                            )
                        }
                        items(
                            items = videoRows,
                            key = { row -> "video_row_${row.joinToString(",") { it.id }}" }
                        ) { rowVideos ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                            ) {
                                rowVideos.forEach { video ->
                                    val history = playbackHistory.find { it.videoId == video.id }
                                    val positionMillis = history?.positionMillis ?: 0L
                                    val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                        ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    val onMoveToFolderClick = LocalMoveToFolder.current

                                    UnifiedVideoCard(
                                        title = video.title,
                                        channelName = video.channelName,
                                        thumbnailUrl = video.thumbnailUrl,
                                        durationSeconds = video.durationSeconds,
                                        uploadDate = video.uploadDate,
                                        lastWatchedAt = listOfNotNull(video.lastPlayedAt, history?.playedAt).maxOrNull(),
                                        dateMode = dateMode,
                                        isFavorite = video.favorite,
                                        isDownloaded = video.localFilePath.isNotEmpty() && File(video.localFilePath).exists(),
                                        isSelected = selectedIds.contains(video.id),
                                        playbackProgressFraction = progressFraction,
                                        watchCount = video.watchCount,
                                        folders = (videoFolderMap[video.id] ?: emptyList()).let { list ->
                                            if (selectedFolder != null) list.filterNot { it.id == selectedFolder.id } else list
                                        },
                                        mediaType = video.mediaType,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        config = VideoCardConfig(
                                            showFavoriteButton = !isSelectionMode,
                                            showMoveToFolderButton = !isSelectionMode,
                                            showRemoveFromFolderButton = !isSelectionMode && selectedFolder != null,
                                            showDownloadButton = !isSelectionMode,
                                            showSelectionCheckbox = isSelectionMode,
                                            showFolderBadges = true,
                                            showPlaybackProgress = true,
                                            showDownloadedBadge = true,
                                            showMarkWatchedButton = !isSelectionMode,
                                            showMediaTypeBadge = true,
                                            fullTitles = fullTitles
                                        ),
                                        onClick = { if (isSelectionMode) onToggleSelection(video.id) else onVideoClick(video.id) },
                                        onLongClick = { onVideoLongClick(video.id) },
                                        onFavoriteToggle = { onFavoriteToggle(video) },
                                        onMoveToFolder = { onMoveToFolderClick(video.id) },
                                        onRemoveFromFolder = { selectedFolder?.let { onRemoveFromFolder(video.id, it.id) } },
                                        onDownloadClick = { onDownloadIconClick(video.id) },
                                        onMarkWatched = { onMarkWatched(video.id) },
                                        onCopyLink = onCopyLink?.let { cb -> { cb(video.id) } },
                                        onSelectionToggle = { onToggleSelection(video.id) },
                                        downloadMenuContent = {
                                            QuickDownloadMenu(
                                                isExpanded = expandedDownloadVideoId == video.id,
                                                onDismiss = onDismissDownloadMenu,
                                                isFetching = fetchingStreamsFor == video.id,
                                                fetchedStreams = fetchedStreams,
                                                allDownloads = allDownloads,
                                                videoId = video.id,
                                                onEnqueueDownload = onEnqueueDownload,
                                                onDeleteDownload = onDeleteDownload,
                                                onExtractAudio = onExtractAudio
                                            )
                                        }
                                    )
                                }
                                if (rowVideos.size < 2) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    if (isEndReached) {
                        item(key = "end_of_list") {
                            EndOfListIndicator()
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = SiloSpacing.ScreenHorizontal),
                    contentPadding = PaddingValues(bottom = SiloSpacing.ListBottomClearance),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    item {
                        headerContent()
                    }
                    if (selectedFolder == null) {
                        item {
                            RootFolderHeaderRow(
                                count = nonNullFolders.size,
                                onCreateFolderClick = onCreateFolderClick
                            )
                        }
                    }
                    if (currentFolders.isNotEmpty()) {
                        item {
                            Text(
                                text = if (searchQuery.isNotEmpty()) "Folders" else "Subfolders",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ),
                                modifier = Modifier.padding(vertical = SiloSpacing.xs)
                            )
                        }
                        items(currentFolders, key = { "folder_${it.id}" }) { folder ->
                            FolderRow(
                                folder = folder,
                                stats = folderStatsMap[folder.id],
                                fullTitles = fullTitles,
                                isSelectionMode = isFolderSelectionMode,
                                isSelected = selectedFolderIds.contains(folder.id),
                                onClick = { if (isFolderSelectionMode) onToggleFolderSelection(folder.id) else onFolderClick(folder) },
                                onLongClick = { onFolderLongClick(folder.id) },
                                onToggleSelection = { onToggleFolderSelection(folder.id) },
                                onRename = { onRenameFolder(folder) },
                                onDelete = { onDeleteFolder(folder) }
                            )
                        }
                    }

                    if (currentVideos.isNotEmpty()) {
                        item {
                            Text(
                                text = "Videos (${currentVideos.size})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                ).tabular(),
                                modifier = Modifier.padding(vertical = SiloSpacing.xs)
                            )
                        }
                        items(currentVideos, key = { "video_${it.id}" }) { video ->
                            val history = playbackHistory.find { it.videoId == video.id }
                            val positionMillis = history?.positionMillis ?: 0L
                            val progressFraction = if (video.durationSeconds > 0 && positionMillis > 0) {
                                ((positionMillis.toFloat() / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val onMoveToFolderClick = LocalMoveToFolder.current

                            UnifiedVideoRow(
                                title = video.title,
                                channelName = video.channelName,
                                thumbnailUrl = video.thumbnailUrl,
                                durationSeconds = video.durationSeconds,
                                uploadDate = video.uploadDate,
                                lastWatchedAt = listOfNotNull(video.lastPlayedAt, history?.playedAt).maxOrNull(),
                                dateMode = dateMode,
                                isFavorite = video.favorite,
                                isDownloaded = video.localFilePath.isNotEmpty() && File(video.localFilePath).exists(),
                                isSelected = selectedIds.contains(video.id),
                                playbackProgressFraction = progressFraction,
                                watchCount = video.watchCount,
                                folders = (videoFolderMap[video.id] ?: emptyList()).let { list ->
                                    if (selectedFolder != null) list.filterNot { it.id == selectedFolder.id } else list
                                },
                                mediaType = video.mediaType,
                                config = VideoCardConfig(
                                    showFavoriteButton = !isSelectionMode,
                                    showMoveToFolderButton = !isSelectionMode,
                                    showRemoveFromFolderButton = !isSelectionMode && selectedFolder != null,
                                    showDownloadButton = !isSelectionMode,
                                    showSelectionCheckbox = isSelectionMode,
                                    showFolderBadges = true,
                                    showPlaybackProgress = true,
                                    showDownloadedBadge = true,
                                    showMarkWatchedButton = !isSelectionMode,
                                    showMediaTypeBadge = true,
                                    fullTitles = fullTitles
                                ),
                                onClick = { if (isSelectionMode) onToggleSelection(video.id) else onVideoClick(video.id) },
                                onLongClick = { onVideoLongClick(video.id) },
                                onFavoriteToggle = { onFavoriteToggle(video) },
                                onMoveToFolder = { onMoveToFolderClick(video.id) },
                                onRemoveFromFolder = { selectedFolder?.let { onRemoveFromFolder(video.id, it.id) } },
                                onDownloadClick = { onDownloadIconClick(video.id) },
                                onMarkWatched = { onMarkWatched(video.id) },
                                onCopyLink = onCopyLink?.let { cb -> { cb(video.id) } },
                                onSelectionToggle = { onToggleSelection(video.id) },
                                downloadMenuContent = {
                                    QuickDownloadMenu(
                                        isExpanded = expandedDownloadVideoId == video.id,
                                        onDismiss = onDismissDownloadMenu,
                                        isFetching = fetchingStreamsFor == video.id,
                                        fetchedStreams = fetchedStreams,
                                        allDownloads = allDownloads,
                                        videoId = video.id,
                                        onEnqueueDownload = onEnqueueDownload,
                                        onDeleteDownload = onDeleteDownload,
                                        onExtractAudio = onExtractAudio
                                    )
                                }
                            )
                        }
                    }
                    if (isEndReached) {
                        item {
                            EndOfListIndicator()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Grid-mode Folder Card with Design 2.0 elevated glass surface.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(
    folder: FolderEntity,
    stats: FolderStats?,
    fullTitles: Boolean? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onToggleSelection: () -> Unit = {},
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var isTitleExpanded by remember(fullTitles) { mutableStateOf(fullTitles ?: false) }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(SiloShapes.Card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = SiloShapes.Card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(SiloSpacing.CardPaddingCompact),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
            ) {
                // Top Row: Folder Icon Badge and Overflow Action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SiloColors.AccentDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_folder),
                            contentDescription = null,
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(SiloIconSize.Action)
                        )
                        if (isSelectionMode) {
                            ThumbnailSelectionOverlay(
                                isSelected = isSelected,
                                onToggle = onToggleSelection
                            )
                        }
                    }

                    if (!isSelectionMode) {
                        Box {
                            SiloIconButton(
                                onClick = { menuExpanded = true },
                                size = SiloIconButtonSize.ExtraSmall,
                                contentDescription = "Folder options"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_more),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                modifier = Modifier.background(SiloColors.Raised)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename", color = SiloColors.TextPrimary) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_edit),
                                            contentDescription = "Rename",
                                            tint = SiloColors.TextSecondary,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onRename()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = SiloColors.Destructive) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_trash),
                                            contentDescription = "Delete",
                                            tint = SiloColors.Destructive,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }

                // Folder Title
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SiloColors.TextPrimary,
                    minLines = 2,
                    maxLines = if (LocalFullTitles.current) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Item Count and Size Badge
            val itemCount = stats?.itemCount ?: 0
            val sizeBytes = stats?.totalSizeBytes ?: 0L
            val sizeText = if (sizeBytes > 0L) " • ${Formatter.formatShortFileSize(context, sizeBytes)}" else ""
            val countLabel = "$itemCount ${if (itemCount == 1) "item" else "items"}$sizeText"

            Box(
                modifier = Modifier
                    .padding(top = SiloSpacing.ItemGap)
                    .clip(SiloShapes.Chip)
                    .background(SiloColors.Raised)
                    .padding(horizontal = SiloSpacing.sm, vertical = SiloSpacing.xs)
            ) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium
                    ).tabular(),
                    color = SiloColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * List-mode Folder Row with Design 2.0 elevated surface.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    folder: FolderEntity,
    stats: FolderStats?,
    fullTitles: Boolean? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onToggleSelection: () -> Unit = {},
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isTitleExpanded by remember(fullTitles) { mutableStateOf(fullTitles ?: false) }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(SiloShapes.Card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = SiloShapes.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloSpacing.CardPaddingCompact, vertical = SiloSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SiloColors.AccentDeep),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_folder),
                    contentDescription = null,
                    tint = SiloColors.TextPrimary,
                    modifier = Modifier.size(SiloIconSize.Action)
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
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SiloColors.TextPrimary,
                    maxLines = if (isTitleExpanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = !isSelectionMode) { isTitleExpanded = !isTitleExpanded }
                )
                Spacer(Modifier.height(SiloSpacing.xxs))
                val itemCount = stats?.itemCount ?: 0
                val sizeBytes = stats?.totalSizeBytes ?: 0L
                val sizeText = if (sizeBytes > 0L) " • ${Formatter.formatShortFileSize(context, sizeBytes)}" else ""
                Text(
                    text = "$itemCount ${if (itemCount == 1) "item" else "items"}$sizeText",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = SiloColors.TextSecondary
                )
            }

            if (!isSelectionMode) {
                SiloIconButton(
                    onClick = onRename,
                    size = SiloIconButtonSize.Small,
                    contentDescription = "Rename folder"
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_edit),
                        contentDescription = null,
                        tint = SiloColors.TextSecondary,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }

                SiloIconButton(
                    onClick = onDelete,
                    size = SiloIconButtonSize.Small,
                    contentDescription = "Delete folder"
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_trash),
                        contentDescription = null,
                        tint = SiloColors.Destructive,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryStatsLine(
    tab: LibraryTab,
    historyCount: Int,
    historyWatchTimeMs: Long,
    watchedCount: Int,
    favoritesCount: Int,
    rootFoldersCount: Int,
    childFoldersCount: Int,
    folderVideosCount: Int,
    selectedFolder: FolderEntity?,
    playlistsCount: Int,
    channelsCount: Int,
    modifier: Modifier = Modifier
) {
    val iconRes = when (tab) {
        LibraryTab.HISTORY -> R.drawable.ic_mn_history
        LibraryTab.WATCHED -> R.drawable.ic_mn_watched
        LibraryTab.FOLDERS -> R.drawable.ic_mn_folder
        LibraryTab.FAVORITES -> R.drawable.ic_mn_heart
        LibraryTab.PLAYLISTS -> R.drawable.ic_mn_playlist
        LibraryTab.SUBSCRIPTIONS -> R.drawable.ic_mn_channel
    }

    val label = when (tab) {
        LibraryTab.HISTORY -> {
            val timeStr = UiUtils.formatDuration(historyWatchTimeMs / 1000L)
            "$historyCount ${if (historyCount == 1) "video" else "videos"} · $timeStr watched"
        }
        LibraryTab.WATCHED -> {
            "$watchedCount watched ${if (watchedCount == 1) "video" else "videos"}"
        }
        LibraryTab.FOLDERS -> {
            if (selectedFolder == null) {
                "$rootFoldersCount ${if (rootFoldersCount == 1) "folder" else "folders"}"
            } else {
                val folderStr = if (childFoldersCount > 0) "$childFoldersCount ${if (childFoldersCount == 1) "subfolder" else "subfolders"} · " else ""
                "$folderStr$folderVideosCount ${if (folderVideosCount == 1) "video" else "videos"}"
            }
        }
        LibraryTab.FAVORITES -> {
            "$favoritesCount favorite ${if (favoritesCount == 1) "video" else "videos"}"
        }
        LibraryTab.PLAYLISTS -> {
            "$playlistsCount saved ${if (playlistsCount == 1) "playlist" else "playlists"}"
        }
        LibraryTab.SUBSCRIPTIONS -> {
            "$channelsCount subscribed ${if (channelsCount == 1) "channel" else "channels"}"
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = SiloColors.Accent,
            modifier = Modifier.size(SiloIconSize.Small)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                color = SiloColors.TextSecondary
            ).tabular()
        )
    }
}
