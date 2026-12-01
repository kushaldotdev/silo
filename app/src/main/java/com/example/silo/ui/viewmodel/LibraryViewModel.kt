package com.example.silo.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silo.data.local.dao.FolderDao
import com.example.silo.data.local.dao.HistoryDao
import com.example.silo.data.local.dao.SubscriptionDao
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.dao.VideoFolderDao
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.FolderEntity
import com.example.silo.data.local.entity.findFolderNameConflict
import com.example.silo.data.local.entity.HistoryEntity
import com.example.silo.data.local.entity.SubscriptionEntity
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.local.entity.VideoFolderJoin
import com.example.silo.data.mapper.toVideoEntity
import com.example.silo.data.model.ExtractedVideoInfo
import com.example.silo.data.model.StreamSource
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.data.repository.DownloadRepository
import com.example.silo.data.repository.VideoRepository
import com.example.silo.service.AudioExtractor
import com.example.silo.ui.utils.UiUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

enum class LibraryTab(val label: String) {
    HISTORY("History"),
    WATCHED("Watched"),
    FOLDERS("Folders"),
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists"),
    SUBSCRIPTIONS("Channels")
}

enum class SortCategory(val label: String) {
    DATE_PUBLISHED("Published Date"),
    LAST_WATCHED("Last Watched"),
    DATE_ADDED("Date Added"),
    NAME("Name"),
    DURATION("Duration"),
    SIZE("Size")
}

enum class SortDirection {
    ASC, DESC
}

enum class MediaTypeFilter(val label: String) {
    ALL("All"),
    VIDEO("Videos"),
    AUDIO("Audio")
}

enum class ViewMode { GRID, LIST }

/** Outcome of creating or renaming a folder, so the UI can report a duplicate sibling name. */
enum class FolderEditResult { SAVED, DUPLICATE_NAME }

data class LibraryUiState(
    val searchQuery: String = "",
    val currentTab: LibraryTab = LibraryTab.HISTORY,
    val mediaTypeFilter: MediaTypeFilter = MediaTypeFilter.ALL,
    val sortCategory: SortCategory = SortCategory.LAST_WATCHED,
    val sortDirection: SortDirection = SortDirection.DESC,
    val selectedFolder: FolderEntity? = null,
    val folderStack: List<FolderEntity> = emptyList(),
    val viewMode: ViewMode = ViewMode.GRID,
    val isSelectionMode: Boolean = false,
    val selectedVideoIds: Set<String> = emptySet(),
    val isFolderSelectionMode: Boolean = false,
    val selectedFolderIds: Set<Long> = emptySet(),
    val selectedSubscriptionType: String? = null,
    val selectedSubscriptionId: String? = null
)

data class FolderStats(
    val itemCount: Int,
    val totalSizeBytes: Long
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val videoDao: VideoDao,
    private val folderDao: FolderDao,
    private val videoFolderDao: VideoFolderDao,
    private val historyDao: HistoryDao,
    private val subscriptionDao: SubscriptionDao,
    private val downloadRepository: DownloadRepository,
    private val videoRepository: VideoRepository,
    private val audioExtractor: AudioExtractor,
    private val downloadPreferences: DownloadPreferences,
    private val collectionsPreferences: CollectionsPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState

    private val _searchQuery = MutableStateFlow("")

    private val _historyLimit = MutableStateFlow(10)
    val historyLimit: StateFlow<Int> = _historyLimit
    private val _favoritesLimit = MutableStateFlow(10)
    val favoritesLimit: StateFlow<Int> = _favoritesLimit
    private val _folderVideosLimit = MutableStateFlow(10)
    val folderVideosLimit: StateFlow<Int> = _folderVideosLimit
    private val _watchedLimit = MutableStateFlow(10)
    val watchedLimit: StateFlow<Int> = _watchedLimit

    fun loadMoreHistory() {
        _historyLimit.value += 10
    }

    fun loadMoreFavorites() {
        _favoritesLimit.value += 10
    }

    fun loadMoreFolderVideos() {
        _folderVideosLimit.value += 10
    }

    fun loadMoreWatched() {
        _watchedLimit.value += 10
    }

    private fun sortAndFilterVideos(
        list: List<VideoEntity>,
        query: String,
        mediaType: MediaTypeFilter,
        sortCat: SortCategory,
        sortDir: SortDirection,
        historyMap: Map<String, HistoryEntity> = emptyMap()
    ): List<VideoEntity> {
        var filtered = list
        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            filtered = filtered.filter {
                it.title.lowercase().contains(q) ||
                it.channelName.lowercase().contains(q)
            }
        }
        if (mediaType == MediaTypeFilter.VIDEO) {
            filtered = filtered.filter { !it.mediaType.equals("AUDIO", ignoreCase = true) }
        } else if (mediaType == MediaTypeFilter.AUDIO) {
            filtered = filtered.filter { it.mediaType.equals("AUDIO", ignoreCase = true) }
        }

        val isAsc = sortDir == SortDirection.ASC
        val comparator: Comparator<VideoEntity> = when (sortCat) {
            SortCategory.DATE_PUBLISHED -> UiUtils.nullsLastComparator(isAsc) { UiUtils.parseUploadDate(it.uploadDate, it.addedAt)?.time }
            SortCategory.LAST_WATCHED -> UiUtils.nullsLastComparator(isAsc) { v ->
                listOfNotNull(v.lastPlayedAt, historyMap[v.id]?.playedAt).maxOrNull()
            }
            SortCategory.DATE_ADDED -> if (isAsc) compareBy { it.addedAt } else compareByDescending { it.addedAt }
            SortCategory.NAME -> if (isAsc) compareBy(String.CASE_INSENSITIVE_ORDER) { it.title } else compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortCategory.DURATION -> if (isAsc) compareBy { it.durationSeconds } else compareByDescending { it.durationSeconds }
            SortCategory.SIZE -> {
                val sizeSelector: (VideoEntity) -> Long = { video ->
                    if (video.localFilePath.isNotEmpty()) {
                        try {
                            val f = File(video.localFilePath)
                            if (f.exists()) f.length() else (video.durationSeconds * 2500000L) / 8L
                        } catch (e: Exception) {
                            (video.durationSeconds * 2500000L) / 8L
                        }
                    } else {
                        (video.durationSeconds * 2500000L) / 8L
                    }
                }
                if (isAsc) compareBy(sizeSelector) else compareByDescending(sizeSelector)
            }
        }

        return filtered.sortedWith(comparator)
    }

    val playbackHistory: StateFlow<List<HistoryEntity>> = historyDao.getAllHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val historyByVideoIdFlow: Flow<Map<String, HistoryEntity>> = playbackHistory
        .map { list -> list.associateBy { it.videoId } }

    @OptIn(ExperimentalCoroutinesApi::class)
    val videos: StateFlow<List<VideoEntity>?> = combine(
        videoDao.getWatchHistoryVideos(),
        _searchQuery,
        _uiState.map { Triple(it.mediaTypeFilter, it.sortCategory, it.sortDirection) }.distinctUntilChanged(),
        _historyLimit,
        historyByVideoIdFlow
    ) { rawVideos, query, (mediaType, sortCat, sortDir), limit, historyMap ->
        val sorted = sortAndFilterVideos(rawVideos, query, mediaType, sortCat, sortDir, historyMap)
        sorted.take(limit)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val favoriteVideos: StateFlow<List<VideoEntity>?> = combine(
        videoDao.getFavoriteVideos(),
        _searchQuery,
        _uiState.map { Triple(it.mediaTypeFilter, it.sortCategory, it.sortDirection) }.distinctUntilChanged(),
        _favoritesLimit,
        historyByVideoIdFlow
    ) { rawVideos, query, (mediaType, sortCat, sortDir), limit, historyMap ->
        val sorted = sortAndFilterVideos(rawVideos, query, mediaType, sortCat, sortDir, historyMap)
        sorted.take(limit)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val watchedVideos: StateFlow<List<VideoEntity>?> = combine(
        videoDao.getWatchedVideos(),
        _searchQuery,
        _uiState.map { Triple(it.mediaTypeFilter, it.sortCategory, it.sortDirection) }.distinctUntilChanged(),
        _watchedLimit,
        historyByVideoIdFlow
    ) { rawVideos, query, (mediaType, sortCat, sortDir), limit, historyMap ->
        val sorted = sortAndFilterVideos(rawVideos, query, mediaType, sortCat, sortDir, historyMap)
        sorted.take(limit)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val folderVideos: StateFlow<List<VideoEntity>?> = combine(
        _uiState.map { it.selectedFolder }.distinctUntilChanged(),
        _searchQuery,
        _uiState.map { Triple(it.mediaTypeFilter, it.sortCategory, it.sortDirection) }.distinctUntilChanged(),
        _folderVideosLimit,
        historyByVideoIdFlow
    ) { selectedFolder, query, (mediaType, sortCat, sortDir), limit, historyMap ->
        Triple(selectedFolder, query, Triple(Triple(mediaType, sortCat, sortDir), limit, historyMap))
    }.flatMapLatest { (selectedFolder, query, params) ->
        val (filters, limit, historyMap) = params
        val (mediaType, sortCat, sortDir) = filters
        if (selectedFolder != null) {
            videoFolderDao.getVideosInFolder(selectedFolder.id).map { raw ->
                val sorted = sortAndFilterVideos(raw, query, mediaType, sortCat, sortDir, historyMap)
                sorted.take(limit)
            }
        } else {
            if (query.isBlank()) {
                flowOf(emptyList())
            } else {
                videoFolderDao.searchVideosInAnyFolder(query).map { raw ->
                    val sorted = sortAndFilterVideos(raw, query, mediaType, sortCat, sortDir, historyMap)
                    sorted.take(limit)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    private data class FolderSortMeta(
        val latestPublishedAt: Long?,
        val latestWatchedAt: Long?,
        val totalDurationSeconds: Long,
        val totalSizeBytes: Long
    )

    private val folderSortMetaFlow: Flow<Map<Long, FolderSortMeta>> = combine(
        videoFolderDao.getAllJoinsFlow(),
        videoDao.getAllVideos(),
        historyByVideoIdFlow
    ) { joins, videos, historyMap ->
        val videoMap = videos.associateBy { it.id }
        joins.groupBy { it.folderId }.mapValues { (_, folderJoins) ->
            var maxPublished: Long? = null
            var maxWatched: Long? = null
            var totalDuration = 0L
            var totalSize = 0L
            folderJoins.forEach { join ->
                val v = videoMap[join.videoId] ?: return@forEach
                val pub = UiUtils.parseUploadDate(v.uploadDate, v.addedAt)?.time
                if (pub != null && (maxPublished == null || pub > maxPublished!!)) maxPublished = pub
                val watched = listOfNotNull(v.lastPlayedAt, historyMap[v.id]?.playedAt).maxOrNull()
                if (watched != null && (maxWatched == null || watched > maxWatched!!)) maxWatched = watched
                totalDuration += v.durationSeconds
                totalSize += if (v.localFilePath.isNotEmpty()) {
                    try {
                        val f = File(v.localFilePath)
                        if (f.exists()) f.length() else (v.durationSeconds * 2500000L) / 8L
                    } catch (_: Exception) {
                        (v.durationSeconds * 2500000L) / 8L
                    }
                } else {
                    (v.durationSeconds * 2500000L) / 8L
                }
            }
            FolderSortMeta(maxPublished, maxWatched, totalDuration, totalSize)
        }
    }

    private fun sortFolders(
        folders: List<FolderEntity>,
        query: String,
        sortCat: SortCategory,
        sortDir: SortDirection,
        metaMap: Map<Long, FolderSortMeta>
    ): List<FolderEntity> {
        var list = folders
        if (query.isNotBlank()) {
            list = list.filter { it.name.contains(query, ignoreCase = true) }
        }
        val isAsc = sortDir == SortDirection.ASC
        val comparator: Comparator<FolderEntity> = when (sortCat) {
            SortCategory.NAME -> if (isAsc) compareBy(String.CASE_INSENSITIVE_ORDER) { it.name } else compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortCategory.DATE_PUBLISHED -> UiUtils.nullsLastComparator(isAsc) { metaMap[it.id]?.latestPublishedAt ?: it.createdAt }
            SortCategory.LAST_WATCHED -> UiUtils.nullsLastComparator(isAsc) { metaMap[it.id]?.latestWatchedAt ?: it.createdAt }
            SortCategory.DATE_ADDED -> if (isAsc) compareBy { it.createdAt } else compareByDescending { it.createdAt }
            SortCategory.DURATION -> if (isAsc) compareBy { metaMap[it.id]?.totalDurationSeconds ?: 0L } else compareByDescending { metaMap[it.id]?.totalDurationSeconds ?: 0L }
            SortCategory.SIZE -> if (isAsc) compareBy { metaMap[it.id]?.totalSizeBytes ?: 0L } else compareByDescending { metaMap[it.id]?.totalSizeBytes ?: 0L }
        }
        return list.sortedWith(comparator)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val rootFolders: StateFlow<List<FolderEntity>?> = combine(
        folderDao.getRootFolders(),
        _searchQuery,
        _uiState.map { it.sortCategory to it.sortDirection }.distinctUntilChanged(),
        folderSortMetaFlow
    ) { folders, query, (sortCat, sortDir), metaMap ->
        sortFolders(folders, query, sortCat, sortDir, metaMap)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val childFolders: StateFlow<List<FolderEntity>> = combine(
        _uiState.map { it.selectedFolder }.distinctUntilChanged(),
        _searchQuery,
        _uiState.map { it.sortCategory to it.sortDirection }.distinctUntilChanged(),
        folderSortMetaFlow
    ) { selectedFolder, query, (sortCat, sortDir), metaMap ->
        Triple(selectedFolder, query, Triple(sortCat, sortDir, metaMap))
    }.flatMapLatest { (selectedFolder, query, params) ->
        val (sortCat, sortDir, metaMap) = params
        if (selectedFolder != null) {
            folderDao.getChildFolders(selectedFolder.id).map { raw ->
                sortFolders(raw, query, sortCat, sortDir, metaMap)
            }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videoFolderMap: StateFlow<Map<String, List<FolderEntity>>> = combine(
        folderDao.getAllFolders(),
        videoFolderDao.getAllJoinsFlow()
    ) { folders, joins ->
        val folderMap = folders.associateBy { it.id }
        joins.groupBy({ it.videoId }, { folderMap[it.folderId] })
            .mapValues { (_, list) -> list.filterNotNull() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val folderStatsMap: StateFlow<Map<Long, FolderStats>> = combine(
        folderDao.getAllFolders(),
        videoFolderDao.getAllJoinsFlow(),
        videoDao.getAllVideos()
    ) { folders, joins, videos ->
        val videoMap = videos.associateBy { it.id }
        val joinsByFolder = joins.groupBy { it.folderId }
        val childrenMap = folders.groupBy { it.parentId }

        val stats = mutableMapOf<Long, FolderStats>()

        fun calculateStats(folderId: Long): FolderStats {
            stats[folderId]?.let { return it }

            var count = 0
            var size = 0L

            val folderJoins = joinsByFolder[folderId] ?: emptyList()
            for (join in folderJoins) {
                val video = videoMap[join.videoId]
                if (video != null) {
                    count++
                    if (video.localFilePath.isNotEmpty()) {
                        try {
                            val file = File(video.localFilePath)
                            if (file.exists()) {
                                size += file.length()
                            }
                        } catch (e: Exception) {}
                    }
                }
            }

            val subfolders = childrenMap[folderId] ?: emptyList()
            for (sub in subfolders) {
                val subStats = calculateStats(sub.id)
                count += subStats.itemCount
                size += subStats.totalSizeBytes
            }

            val result = FolderStats(count, size)
            stats[folderId] = result
            return result
        }

        folders.forEach { folder ->
            calculateStats(folder.id)
        }

        stats
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val allDownloads: StateFlow<List<DownloadEntity>> = downloadRepository.getAllDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Statistics summary metadata flows
    val historyStats: StateFlow<Pair<Int, Long>> = historyDao.getAllHistory()
        .map { list ->
            val count = list.size
            val totalTime = list.sumOf { it.totalWatchTimeMillis }
            count to totalTime
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0 to 0L)

    val watchedCount: StateFlow<Int> = videoDao.getWatchedVideos()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val favoritesCount: StateFlow<Int> = videoDao.getFavoriteVideos()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val playlistsCount: StateFlow<Int> = subscriptionDao.getByType("playlist")
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val channelsCount: StateFlow<Int> = subscriptionDao.getByType("channel")
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _fetchingStreamsFor = MutableStateFlow<String?>(null)
    val fetchingStreamsFor: StateFlow<String?> = _fetchingStreamsFor

    private val _fetchedStreams = MutableStateFlow<ExtractedVideoInfo?>(null)
    val fetchedStreams: StateFlow<ExtractedVideoInfo?> = _fetchedStreams

    private val tabSortState = MutableStateFlow<Map<LibraryTab, Pair<SortCategory, SortDirection>>>(
        LibraryTab.entries.associateWith { defaultSortFor(it) }
    )

    private fun defaultSortFor(tab: LibraryTab): Pair<SortCategory, SortDirection> = when (tab) {
        LibraryTab.HISTORY -> SortCategory.LAST_WATCHED to SortDirection.DESC
        LibraryTab.WATCHED -> SortCategory.DATE_PUBLISHED to SortDirection.DESC
        LibraryTab.FAVORITES -> SortCategory.DATE_PUBLISHED to SortDirection.DESC
        LibraryTab.FOLDERS -> SortCategory.NAME to SortDirection.ASC
        LibraryTab.PLAYLISTS -> SortCategory.DATE_ADDED to SortDirection.DESC
        LibraryTab.SUBSCRIPTIONS -> SortCategory.NAME to SortDirection.ASC
    }

    private fun parseSortMode(mode: String, tab: LibraryTab): Pair<SortCategory, SortDirection> {
        val (defaultCat, defaultDir) = defaultSortFor(tab)
        val upper = mode.trim().uppercase()
        val dir = when {
            upper.endsWith("_ASC") -> SortDirection.ASC
            upper.endsWith("_DESC") -> SortDirection.DESC
            else -> defaultDir
        }
        val rawCat = upper.removeSuffix("_ASC").removeSuffix("_DESC")
        val cat = when (rawCat) {
            "DATE_PUBLISHED" -> SortCategory.DATE_PUBLISHED
            "LAST_WATCHED" -> SortCategory.LAST_WATCHED
            "DATE_ADDED", "DATE" -> SortCategory.DATE_ADDED
            "NAME", "TITLE" -> SortCategory.NAME
            "DURATION" -> SortCategory.DURATION
            "SIZE" -> SortCategory.SIZE
            else -> defaultCat
        }
        return cat to dir
    }

    private fun persistTabSort(tab: LibraryTab, category: SortCategory, direction: SortDirection) {
        val mode = "${category.name}_${direction.name}"
        viewModelScope.launch {
            when (tab) {
                LibraryTab.HISTORY -> collectionsPreferences.setSortModeHistory(mode)
                LibraryTab.WATCHED -> collectionsPreferences.setSortModeWatched(mode)
                LibraryTab.FOLDERS -> collectionsPreferences.setSortModeFolders(mode)
                LibraryTab.FAVORITES -> collectionsPreferences.setSortModeFavorites(mode)
                LibraryTab.PLAYLISTS -> collectionsPreferences.setSortModePlaylists(mode)
                LibraryTab.SUBSCRIPTIONS -> collectionsPreferences.setSortModeChannels(mode)
            }
        }
    }

    private fun observeTabSortPreference(tab: LibraryTab, flow: Flow<String>) {
        viewModelScope.launch {
            flow.collect { modeStr ->
                val parsed = parseSortMode(modeStr, tab)
                tabSortState.value = tabSortState.value + (tab to parsed)
                if (_uiState.value.currentTab == tab) {
                    _uiState.value = _uiState.value.copy(
                        sortCategory = parsed.first,
                        sortDirection = parsed.second
                    )
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            collectionsPreferences.viewMode.collect { modeStr ->
                try {
                    _uiState.value = _uiState.value.copy(viewMode = ViewMode.valueOf(modeStr))
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(viewMode = ViewMode.GRID)
                }
            }
        }
        observeTabSortPreference(LibraryTab.HISTORY, collectionsPreferences.sortModeHistory)
        observeTabSortPreference(LibraryTab.WATCHED, collectionsPreferences.sortModeWatched)
        observeTabSortPreference(LibraryTab.FOLDERS, collectionsPreferences.sortModeFolders)
        observeTabSortPreference(LibraryTab.FAVORITES, collectionsPreferences.sortModeFavorites)
        observeTabSortPreference(LibraryTab.PLAYLISTS, collectionsPreferences.sortModePlaylists)
        observeTabSortPreference(LibraryTab.SUBSCRIPTIONS, collectionsPreferences.sortModeChannels)
    }

    fun fetchStreamsFor(videoId: String) {
        if (_fetchedStreams.value?.videoId == videoId) return
        viewModelScope.launch {
            _fetchingStreamsFor.value = videoId
            try {
                val cached = com.example.silo.ui.viewmodel.HomeViewModel.lastResultCache.get(videoId)
                if (cached != null && cached.streamSources.isNotEmpty()) {
                    _fetchedStreams.value = cached
                } else {
                    val info = videoRepository.searchAndSave("https://www.youtube.com/watch?v=$videoId")
                    com.example.silo.ui.viewmodel.HomeViewModel.lastResultCache.put(videoId, info)
                    _fetchedStreams.value = info
                }
            } catch (e: Exception) {
                // handle error or just hide spinner
            } finally {
                _fetchingStreamsFor.value = null
            }
        }
    }

    fun enqueueDownload(videoInfo: ExtractedVideoInfo, stream: StreamSource) {
        viewModelScope.launch {
            val dbQuality = if (stream.format == "audio") stream.quality else "${stream.quality} (${stream.codec})"
            val existing = downloadRepository.getDownload(videoInfo.videoId, stream.format, dbQuality)
            if (existing != null) {
                android.widget.Toast.makeText(context, "Download already exists in queue", android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }

            val video = videoRepository.getVideoById(videoInfo.videoId)
            if (video == null) {
                videoRepository.insertVideo(videoInfo.toVideoEntity())
            }

            val downloadFolder = downloadPreferences.downloadFolder.first()
            val entity = DownloadEntity(
                videoId = videoInfo.videoId,
                url = stream.url,
                videoUrl = "https://www.youtube.com/watch?v=${videoInfo.videoId}",
                format = stream.format,
                quality = dbQuality,
                status = com.example.silo.data.local.entity.DownloadStatus.QUEUED,
                title = videoInfo.title,
                thumbnailUrl = videoInfo.thumbnailUrl,
                downloadUuid = java.util.UUID.randomUUID().toString(),
                outputRoot = downloadFolder
            )
            downloadRepository.insert(entity)
            try {
                context.startForegroundService(android.content.Intent(context, com.example.silo.service.DownloadService::class.java))
                android.widget.Toast.makeText(context, "Download started: ${videoInfo.title}", android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Failed to start downloader service: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun deleteDownload(download: DownloadEntity) {
        com.example.silo.service.DownloadService.delete(context, download.id, deleteFiles = true)
    }

    fun extractAudio(download: DownloadEntity) {
        if (download.filePath.isEmpty() || download.status != com.example.silo.data.local.entity.DownloadStatus.COMPLETED) return
        viewModelScope.launch(Dispatchers.IO) {
            val existing = downloadRepository.getAudioExtraction(download.videoId)
            if (existing != null) return@launch

            val downloadFolder = downloadPreferences.downloadFolder.first()
            val extractionEntity = DownloadEntity(
                videoId = download.videoId,
                url = "",
                format = "audio_extracted",
                quality = "${download.quality}_audio",
                title = download.title,
                thumbnailUrl = download.thumbnailUrl,
                status = com.example.silo.data.local.entity.DownloadStatus.QUEUED,
                progress = 0f,
                downloadUuid = java.util.UUID.randomUUID().toString(),
                outputRoot = downloadFolder
            )
            val insertId = downloadRepository.insert(extractionEntity)
            if (insertId <= 0L) return@launch
            com.example.silo.service.DownloadService.extractAudio(context, insertId)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun setMediaTypeFilter(filter: MediaTypeFilter) {
        _uiState.value = _uiState.value.copy(mediaTypeFilter = filter)
    }

    fun setSort(category: SortCategory, direction: SortDirection) {
        val currentTab = _uiState.value.currentTab
        tabSortState.value = tabSortState.value + (currentTab to (category to direction))
        _uiState.value = _uiState.value.copy(sortCategory = category, sortDirection = direction)
        persistTabSort(currentTab, category, direction)
    }

    fun toggleSort(category: SortCategory) {
        val currentTab = _uiState.value.currentTab
        val currentCat = _uiState.value.sortCategory
        val currentDir = _uiState.value.sortDirection
        val (newCat, newDir) = if (currentCat == category) {
            category to if (currentDir == SortDirection.DESC) SortDirection.ASC else SortDirection.DESC
        } else {
            val defaultDir = if (category == SortCategory.NAME) SortDirection.ASC else SortDirection.DESC
            category to defaultDir
        }
        tabSortState.value = tabSortState.value + (currentTab to (newCat to newDir))
        _uiState.value = _uiState.value.copy(sortCategory = newCat, sortDirection = newDir)
        persistTabSort(currentTab, newCat, newDir)
    }

    fun setTab(tab: LibraryTab) {
        _historyLimit.value = 10
        _favoritesLimit.value = 10
        _folderVideosLimit.value = 10
        _watchedLimit.value = 10
        val (savedCat, savedDir) = tabSortState.value[tab] ?: defaultSortFor(tab)
        _uiState.value = _uiState.value.copy(
            currentTab = tab,
            sortCategory = savedCat,
            sortDirection = savedDir,
            selectedFolder = null,
            folderStack = emptyList(),
            isSelectionMode = false,
            selectedVideoIds = emptySet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet(),
            selectedSubscriptionType = null,
            selectedSubscriptionId = null
        )
    }

    fun openSubscription(sourceType: String, sourceId: String) {
        _uiState.value = _uiState.value.copy(
            selectedSubscriptionType = sourceType,
            selectedSubscriptionId = sourceId,
            isSelectionMode = false,
            selectedVideoIds = emptySet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun closeSubscription() {
        _uiState.value = _uiState.value.copy(
            selectedSubscriptionType = null,
            selectedSubscriptionId = null,
            isSelectionMode = false,
            selectedVideoIds = emptySet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun resetToRoot() {
        _searchQuery.value = ""
        _historyLimit.value = 10
        _favoritesLimit.value = 10
        _folderVideosLimit.value = 10
        _watchedLimit.value = 10
        _uiState.value = _uiState.value.copy(
            searchQuery = "",
            selectedFolder = null,
            folderStack = emptyList(),
            isSelectionMode = false,
            selectedVideoIds = emptySet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet(),
            selectedSubscriptionType = null,
            selectedSubscriptionId = null
        )
    }

    fun updateWatchCount(videoId: String, newCount: Int) {
        viewModelScope.launch {
            var existing = videoDao.getVideoById(videoId)
            if (existing == null) {
                val fallback = VideoEntity(
                    id = videoId,
                    title = "Video ($videoId)",
                    channelName = "Unknown Channel",
                    channelId = "",
                    durationSeconds = 0L,
                    thumbnailUrl = "",
                    description = "",
                    uploadDate = ""
                )
                videoDao.insert(fallback)
                existing = fallback
            }
            val oldCount = existing.watchCount
            videoDao.setWatchCount(videoId, newCount)
            if (newCount > oldCount) {
                val now = System.currentTimeMillis()
                videoDao.updateLastPlayedAt(videoId, now)
                historyDao.insertWatchSession(
                    com.example.silo.data.local.entity.WatchSessionEntity(
                        videoId = videoId,
                        watchedAt = now
                    )
                )
            }
        }
    }

    fun selectFolder(folder: FolderEntity) {
        _folderVideosLimit.value = 10
        val newStack = _uiState.value.folderStack + folder
        _uiState.value = _uiState.value.copy(
            currentTab = LibraryTab.FOLDERS,
            selectedFolder = folder,
            folderStack = newStack,
            isSelectionMode = false,
            selectedVideoIds = emptySet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun navigateBackFromFolder() {
        _folderVideosLimit.value = 10
        val currentStack = _uiState.value.folderStack
        if (currentStack.isNotEmpty()) {
            val newStack = currentStack.dropLast(1)
            val parent = newStack.lastOrNull()
            _uiState.value = _uiState.value.copy(
                selectedFolder = parent,
                folderStack = newStack,
                isSelectionMode = false,
                selectedVideoIds = emptySet(),
                isFolderSelectionMode = false,
                selectedFolderIds = emptySet()
            )
        } else {
            _uiState.value = _uiState.value.copy(
                selectedFolder = null,
                folderStack = emptyList(),
                isSelectionMode = false,
                selectedVideoIds = emptySet(),
                isFolderSelectionMode = false,
                selectedFolderIds = emptySet()
            )
        }
    }

    fun navigateToFolderCrumb(index: Int) {
        _folderVideosLimit.value = 10
        val currentStack = _uiState.value.folderStack
        if (index < 0 || index >= currentStack.size) {
            _uiState.value = _uiState.value.copy(
                selectedFolder = null,
                folderStack = emptyList(),
                isSelectionMode = false,
                selectedVideoIds = emptySet(),
                isFolderSelectionMode = false,
                selectedFolderIds = emptySet()
            )
        } else {
            val newStack = currentStack.take(index + 1)
            _uiState.value = _uiState.value.copy(
                selectedFolder = newStack.last(),
                folderStack = newStack,
                isSelectionMode = false,
                selectedVideoIds = emptySet(),
                isFolderSelectionMode = false,
                selectedFolderIds = emptySet()
            )
        }
    }

    fun toggleFavorite(videoId: String, current: Boolean) {
        viewModelScope.launch {
            videoDao.setFavorite(videoId, !current)
        }
    }

    suspend fun createFolder(name: String, parentId: Long? = null): FolderEditResult {
        val trimmed = name.trim()
        if (findFolderNameConflict(folderDao.getAllFoldersOnce(), trimmed, parentId) != null) {
            return FolderEditResult.DUPLICATE_NAME
        }
        folderDao.insert(FolderEntity(name = trimmed, parentId = parentId))
        return FolderEditResult.SAVED
    }

    private suspend fun getVideosInFolderRecursive(folderId: Long): List<VideoEntity> {
        val videosList = mutableListOf<VideoEntity>()
        suspend fun recurse(fId: Long) {
            val directVideos = videoFolderDao.getVideosInFolder(fId).first()
            videosList.addAll(directVideos)
            val children = folderDao.getChildFolders(fId).first()
            children.forEach { child ->
                recurse(child.id)
            }
        }
        recurse(folderId)
        return videosList.distinctBy { it.id }
    }

    fun deleteFolder(folder: FolderEntity, deleteDownloads: Boolean) {
        val currentStack = _uiState.value.folderStack.filter { it.id != folder.id }
        val currentSelected = if (_uiState.value.selectedFolder?.id == folder.id) {
            currentStack.lastOrNull()
        } else {
            _uiState.value.selectedFolder
        }
        _uiState.value = _uiState.value.copy(selectedFolder = currentSelected, folderStack = currentStack)

        if (deleteDownloads) {
            com.example.silo.worker.WorkScheduler.enqueueLibraryFolderDeletion(
                context = context,
                folderId = folder.id,
                folderName = folder.name,
                deleteDownloads = true
            )
        } else {
            viewModelScope.launch {
                folderDao.delete(folder)
            }
        }
    }

    suspend fun renameFolder(id: Long, name: String): FolderEditResult {
        val trimmed = name.trim()
        val folder = folderDao.getFolderById(id) ?: return FolderEditResult.SAVED
        if (findFolderNameConflict(
                folderDao.getAllFoldersOnce(),
                trimmed,
                folder.parentId,
                excludingId = id
            ) != null
        ) {
            return FolderEditResult.DUPLICATE_NAME
        }
        folderDao.rename(id, trimmed)
        // Update in stack if present
        val updatedStack = _uiState.value.folderStack.map { if (it.id == id) it.copy(name = trimmed) else it }
        val updatedSelected = if (_uiState.value.selectedFolder?.id == id) _uiState.value.selectedFolder?.copy(name = trimmed) else _uiState.value.selectedFolder
        _uiState.value = _uiState.value.copy(selectedFolder = updatedSelected, folderStack = updatedStack)
        return FolderEditResult.SAVED
    }

    fun addVideoToFolder(videoId: String, folderId: Long) {
        viewModelScope.launch {
            videoFolderDao.addVideoToFolder(
                VideoFolderJoin(videoId = videoId, folderId = folderId)
            )
        }
    }

    fun removeVideoFromFolder(videoId: String, folderId: Long) {
        viewModelScope.launch {
            videoFolderDao.removeVideoFromFolder(videoId, folderId)
        }
    }

    fun toggleViewMode() {
        val newMode = if (_uiState.value.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID
        _uiState.value = _uiState.value.copy(viewMode = newMode)
        viewModelScope.launch {
            collectionsPreferences.setViewMode(newMode.name)
        }
    }

    fun toggleSelectionMode() {
        _uiState.value = _uiState.value.copy(
            isSelectionMode = !_uiState.value.isSelectionMode,
            selectedVideoIds = emptySet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun toggleVideoSelection(videoId: String) {
        val currentSelected = _uiState.value.selectedVideoIds.toMutableSet()
        if (currentSelected.contains(videoId)) {
            currentSelected.remove(videoId)
        } else {
            currentSelected.add(videoId)
        }
        val isNowSelection = currentSelected.isNotEmpty()
        _uiState.value = _uiState.value.copy(
            selectedVideoIds = currentSelected,
            isSelectionMode = if (currentSelected.isEmpty()) false else _uiState.value.isSelectionMode || isNowSelection,
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun selectAll(videoIds: List<String>) {
        _uiState.value = _uiState.value.copy(
            isSelectionMode = true,
            selectedVideoIds = videoIds.toSet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            isSelectionMode = false,
            selectedVideoIds = emptySet(),
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun toggleFolderSelectionMode() {
        _uiState.value = _uiState.value.copy(
            isFolderSelectionMode = !_uiState.value.isFolderSelectionMode,
            selectedFolderIds = emptySet(),
            isSelectionMode = false,
            selectedVideoIds = emptySet()
        )
    }

    fun toggleFolderSelection(folderId: Long) {
        val currentSelected = _uiState.value.selectedFolderIds.toMutableSet()
        if (currentSelected.contains(folderId)) {
            currentSelected.remove(folderId)
        } else {
            currentSelected.add(folderId)
        }
        val isNowSelection = currentSelected.isNotEmpty()
        _uiState.value = _uiState.value.copy(
            selectedFolderIds = currentSelected,
            isFolderSelectionMode = if (currentSelected.isEmpty()) false else _uiState.value.isFolderSelectionMode || isNowSelection,
            isSelectionMode = false,
            selectedVideoIds = emptySet()
        )
    }

    fun selectAllFolders(folderIds: List<Long>) {
        _uiState.value = _uiState.value.copy(
            isFolderSelectionMode = true,
            selectedFolderIds = folderIds.toSet(),
            isSelectionMode = false,
            selectedVideoIds = emptySet()
        )
    }

    fun clearFolderSelection() {
        _uiState.value = _uiState.value.copy(
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )
    }

    fun deleteSelectedFolders(deleteDownloads: Boolean) {
        val folderIds = _uiState.value.selectedFolderIds.toSet()
        if (folderIds.isEmpty()) return

        val currentStack = _uiState.value.folderStack.filterNot { folderIds.contains(it.id) }
        val currentSelected = if (_uiState.value.selectedFolder?.id in folderIds) {
            currentStack.lastOrNull()
        } else {
            _uiState.value.selectedFolder
        }

        _uiState.value = _uiState.value.copy(
            selectedFolder = currentSelected,
            folderStack = currentStack,
            isFolderSelectionMode = false,
            selectedFolderIds = emptySet()
        )

        viewModelScope.launch {
            folderIds.forEach { folderId ->
                val folder = folderDao.getFolderById(folderId) ?: return@forEach
                if (deleteDownloads) {
                    com.example.silo.worker.WorkScheduler.enqueueLibraryFolderDeletion(
                        context = context,
                        folderId = folder.id,
                        folderName = folder.name,
                        deleteDownloads = true
                    )
                } else {
                    folderDao.delete(folder)
                }
            }
        }
    }

    fun moveSelectedToFolder(folderId: Long) {
        val videoIds = _uiState.value.selectedVideoIds.toList()
        if (videoIds.isEmpty()) return
        viewModelScope.launch {
            videoIds.forEach { videoId ->
                videoFolderDao.addVideoToFolder(VideoFolderJoin(videoId, folderId))
            }
            _uiState.value = _uiState.value.copy(selectedVideoIds = emptySet(), isSelectionMode = false)
        }
    }

    fun moveVideoToFolder(videoId: String, folderId: Long) {
        viewModelScope.launch {
            videoFolderDao.addVideoToFolder(VideoFolderJoin(videoId, folderId))
        }
    }

    fun deleteSelectedVideos(deleteDownloads: Boolean) {
        val videoIds = _uiState.value.selectedVideoIds.toList()
        if (videoIds.isEmpty()) return
        _uiState.value = _uiState.value.copy(selectedVideoIds = emptySet(), isSelectionMode = false)

        if (deleteDownloads) {
            com.example.silo.worker.WorkScheduler.enqueueLibraryVideosDeletion(
                context = context,
                videoIds = videoIds,
                deleteDownloads = true
            )
        } else {
            viewModelScope.launch {
                videoIds.forEach { vid ->
                    deleteSingleVideo(vid, deleteDownload = false)
                }
            }
        }
    }

    fun deleteSingleVideo(videoId: String, deleteDownload: Boolean) {
        viewModelScope.launch {
            if (deleteDownload) {
                try {
                    val video = videoDao.getVideoById(videoId)
                    if (video?.localFilePath?.isNotEmpty() == true) {
                        val file = File(video.localFilePath)
                        if (file.exists()) file.delete()
                    }
                    val downloads = downloadRepository.getLocalDownloadsForVideo(videoId)
                    downloads.forEach { download ->
                        downloadRepository.delete(download)
                    }
                } catch (e: Exception) {}
            }
            videoDao.deleteById(videoId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            videoDao.clearAllLastPlayed()
            historyDao.clearAllHistory()
            historyDao.clearAllWatchSessions()
            videoDao.deleteOrphanHistoryVideos()
        }
    }

    fun removeFromContinueWatching(videoId: String, alsoRemoveFromHistory: Boolean = false) {
        viewModelScope.launch {
            if (alsoRemoveFromHistory) {
                historyDao.deleteByVideoId(videoId)
                historyDao.deleteWatchSessionsForVideo(videoId)
                videoDao.clearLastPlayedAt(videoId)
                videoDao.deleteOrphanHistoryVideo(videoId)
            } else {
                historyDao.resetPlaybackPositionForVideo(videoId)
            }
        }
    }
}
