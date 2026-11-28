package com.example.medianest.ui.viewmodel

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.medianest.data.local.dao.HistoryDao
import com.example.medianest.data.local.dao.VideoDao
import com.example.medianest.data.local.entity.HistoryEntity
import com.example.medianest.data.local.entity.DownloadEntity
import com.example.medianest.data.local.entity.DownloadStatus
import com.example.medianest.data.model.ExtractedVideoInfo
import com.example.medianest.data.model.StreamSource
import com.example.medianest.data.preferences.PlaybackPreferences
import com.example.medianest.data.repository.DownloadRepository
import com.example.medianest.service.PlaybackService
import kotlin.comparisons.compareBy
import com.example.medianest.ui.viewmodel.HomeViewModel.Companion.lastResultCache
import com.example.medianest.extraction.YouTubeExtractor
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import com.example.medianest.data.mapper.toVideoEntity
import com.example.medianest.ui.screens.PlayerQueueItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val WATCH_REMAINING_THRESHOLD_MS = 120_000L

/**
 * Returns true when playback has reached the auto-mark-watched threshold:
 * within the final 2 minutes for longer videos, and at least 80% for shorter videos.
 */
internal fun isWatchThresholdReached(positionMs: Long, durationMs: Long): Boolean {
    if (durationMs <= 0L || positionMs < 0L) return false
    val thresholdMs = maxOf(durationMs - WATCH_REMAINING_THRESHOLD_MS, (durationMs * 4L) / 5L)
    return positionMs >= thresholdMs
}

/**
 * Returns true when loading [newVideoId] should reset playback speed to default (1.0x):
 * on a fresh track ([previousVideoId] == null) or when switching to a different video.
 * Returns false when reloading the same video (e.g., retry or quality change).
 */
internal fun shouldResetSpeedForTrack(previousVideoId: String?, newVideoId: String): Boolean =
    previousVideoId != newVideoId

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val currentSpeed: Float = 1.0f,
    val isAudioOnly: Boolean = false,
    val title: String = "",
    val channelName: String = "",
    val thumbnailUrl: String? = null,
    val error: String? = null,
    val historyPositionMs: Long = 0L,
    val isBuffering: Boolean = false,
    val bufferedPositionMs: Long = 0L,
    val videoId: String? = null,
    val isLocal: Boolean = false,
    val streamIndex: Int = 0,
    val downloadId: Long? = null,
    val watchCount: Int = 0,
    val videoQuality: String? = null,
    val availableStreams: List<StreamSource> = emptyList(),
    val completedDownloadQualities: List<String> = emptyList(),
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
)

/** What playback can start from right now. Only [NeedsNetwork] may await the network. */
sealed interface PlaybackSource {
    data class Local(val download: DownloadEntity) : PlaybackSource
    data class Stream(val streamSource: StreamSource?) : PlaybackSource
    data object NeedsNetwork : PlaybackSource
}

/**
 * Decides the playback source from data already on disk. A downloaded file that matches the
 * request always wins, so the network is never awaited while something local is playable.
 */
internal fun resolvePlaybackSource(
    localDownloads: List<DownloadEntity>,
    candidateStreamSource: StreamSource?,
    hasInfo: Boolean,
    downloadId: Long?,
): PlaybackSource {
    val local = findPlayableLocal(localDownloads, candidateStreamSource, downloadId)
    if (local != null) return PlaybackSource.Local(local)
    if (candidateStreamSource == null && !hasInfo) return PlaybackSource.NeedsNetwork
    return PlaybackSource.Stream(candidateStreamSource)
}

private fun isPlayable(download: DownloadEntity): Boolean =
    download.filePath.isNotEmpty() && java.io.File(download.filePath).exists()

private fun findPlayableLocal(
    localDownloads: List<DownloadEntity>,
    candidateStreamSource: StreamSource?,
    downloadId: Long?,
): DownloadEntity? = when {
    downloadId != null -> localDownloads.firstOrNull { it.id == downloadId && isPlayable(it) }
    candidateStreamSource != null -> {
        val streamQuality = if (candidateStreamSource.format == "audio") {
            candidateStreamSource.quality
        } else if (!candidateStreamSource.codec.isNullOrEmpty()) {
            "${candidateStreamSource.quality} (${candidateStreamSource.codec})"
        } else {
            candidateStreamSource.quality
        }
        val streamRes = candidateStreamSource.quality.takeWhile { it.isDigit() }
        localDownloads.firstOrNull {
            it.format == candidateStreamSource.format &&
                isPlayable(it) &&
                (it.quality == streamQuality || it.quality.takeWhile { c -> c.isDigit() } == streamRes)
        }
    }
    else -> localDownloads
        .sortedWith(
            compareBy<DownloadEntity> { it.format == "audio" || it.format == "audio_extracted" }
                .thenByDescending { getQualityValue(it) }
                .thenBy { it.id }
        )
        .firstOrNull { isPlayable(it) }
}

private fun getQualityValue(download: DownloadEntity): Int {
    val digits = download.quality.takeWhile { it.isDigit() }
    return digits.toIntOrNull() ?: 0
}

internal fun isValidLocalThumbnail(thumbnailUrl: String?): Boolean {
    if (thumbnailUrl.isNullOrBlank()) return false
    if (thumbnailUrl.startsWith("http://", ignoreCase = true) ||
        thumbnailUrl.startsWith("https://", ignoreCase = true)
    ) {
        return false
    }
    if (thumbnailUrl.startsWith("content://", ignoreCase = true)) {
        return true
    }
    val path = if (thumbnailUrl.startsWith("file://", ignoreCase = true)) {
        runCatching { java.net.URI(thumbnailUrl).path }.getOrNull()
    } else {
        thumbnailUrl
    }
    return !path.isNullOrBlank() && java.io.File(path).exists()
}

internal fun resolveInitialThumbnail(
    isLocal: Boolean,
    localDownloadThumbnail: String?,
    localVideoThumbnail: String?,
    infoThumbnail: String?,
): String? {
    if (isLocal) {
        if (isValidLocalThumbnail(localDownloadThumbnail)) return localDownloadThumbnail
        if (isValidLocalThumbnail(localVideoThumbnail)) return localVideoThumbnail
        return localDownloadThumbnail?.takeIf { it.isNotBlank() }
            ?: localVideoThumbnail?.takeIf { it.isNotBlank() }
            ?: infoThumbnail?.takeIf { it.isNotBlank() }
    }
    return infoThumbnail?.takeIf { it.isNotBlank() }
        ?: localVideoThumbnail?.takeIf { it.isNotBlank() }
        ?: localDownloadThumbnail?.takeIf { it.isNotBlank() }
}

internal fun resolveEnrichedThumbnail(
    currentThumbnail: String?,
    extractedThumbnail: String?,
): String? {
    if (isValidLocalThumbnail(currentThumbnail)) return currentThumbnail
    if (!currentThumbnail.isNullOrBlank() &&
        (currentThumbnail.startsWith("http://", ignoreCase = true) ||
            currentThumbnail.startsWith("https://", ignoreCase = true))
    ) {
        return currentThumbnail
    }
    return extractedThumbnail?.takeIf { it.isNotBlank() } ?: currentThumbnail
}

internal fun shouldEnrichInBackground(
    isLocal: Boolean,
    hasInfo: Boolean,
    isNetworkAvailable: Boolean,
): Boolean = isLocal && !hasInfo && isNetworkAvailable

internal fun effectiveBufferingState(playerState: Int, isLocal: Boolean): Boolean =
    playerState == Player.STATE_BUFFERING && !isLocal

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val historyDao: HistoryDao,
    private val videoDao: VideoDao,
    private val playbackPreferences: PlaybackPreferences,
    private val downloadRepository: DownloadRepository,
    private val youTubeExtractor: YouTubeExtractor
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player

    private val _queue = MutableStateFlow<List<PlayerQueueItem>>(emptyList())
    val queue: StateFlow<List<PlayerQueueItem>> = _queue.asStateFlow()

    private val _queueContextTitle = MutableStateFlow<String?>(null)
    val queueContextTitle: StateFlow<String?> = _queueContextTitle.asStateFlow()

    private val _queueContextType = MutableStateFlow<String?>(null)
    val queueContextType: StateFlow<String?> = _queueContextType.asStateFlow()

    val playbackHistory: StateFlow<List<HistoryEntity>> = historyDao.getAllHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var positionTrackingJob: Job? = null
    private var currentVideoId: String? = null
    private var currentStreamIndex: Int = 0
    private var currentDownloadId: Long? = null
    private var videoInfo: ExtractedVideoInfo? = null

    private var sessionTotalWatchTime: Long = 0L
    private var countedThisSession: Boolean = false
    private var autoMarkWatched: Boolean = true

    private var pendingInit: (() -> Unit)? = null
    private var maxSavedPositionMs: Long = 0L
    private var loadMediaJob: Job? = null
    private var enrichmentJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
            if (isPlaying) startPositionTracking() else stopPositionTracking()
        }
        override fun onPlaybackStateChanged(state: Int) {
            val isBuffering = effectiveBufferingState(state, _uiState.value.isLocal)
            _uiState.value = _uiState.value.copy(isBuffering = isBuffering)
            if (state == Player.STATE_READY) {
                val duration = _player.value?.duration ?: 0L
                if (duration > 0) {
                    _uiState.value = _uiState.value.copy(durationMs = duration)
                }
            }
            if (state == Player.STATE_ENDED) saveFinalPosition()
        }
        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.value = _uiState.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height
            )
        }
        override fun onPlayerError(error: PlaybackException) {
            _uiState.value = _uiState.value.copy(
                error = error.localizedMessage ?: "Playback error",
                isBuffering = false
            )
        }
    }

    init {
        viewModelScope.launch {
            playbackPreferences.autoMarkWatched.collect { enabled ->
                autoMarkWatched = enabled
            }
        }

        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    _player.value = controller
                    controller.addListener(playerListener)
                    pendingInit?.invoke()
                    pendingInit = null
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(error = e.localizedMessage ?: "Failed to connect to playback service")
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun setQueue(items: List<PlayerQueueItem>, startVideoId: String, contextTitle: String? = null, contextType: String? = null) {
        val usedIndexes = mutableSetOf<Int>()
        val indexed = items.mapIndexed { idx, itm ->
            var index = itm.originalIndex ?: (idx + 1)
            while (!usedIndexes.add(index)) index++
            if (itm.originalIndex == index) itm else itm.copy(originalIndex = index)
        }
        _queue.value = indexed
        _queueContextTitle.value = contextTitle
        _queueContextType.value = contextType
        val start = indexed.firstOrNull { it.id == startVideoId } ?: indexed.firstOrNull()
        if (start != null) initialize(start.id, start.streamIndex, start.downloadId)
    }

    fun reorderQueue(items: List<PlayerQueueItem>) {
        _queue.value = items
    }

    fun clearQueue() {
        _queue.value = emptyList()
        _queueContextTitle.value = null
        _queueContextType.value = null
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    fun initialize(videoId: String, streamIndex: Int, downloadId: Long? = null) {
        if (currentVideoId == videoId && currentStreamIndex == streamIndex && currentDownloadId == downloadId) return
        val previousVideoId = currentVideoId
        val resetSpeed = shouldResetSpeedForTrack(previousVideoId, videoId)
        currentVideoId = videoId
        currentStreamIndex = streamIndex
        currentDownloadId = downloadId
        enrichmentJob?.cancel()
        enrichmentJob = null

        if (resetSpeed) {
            _player.value?.setPlaybackSpeed(PlaybackPreferences.DEFAULT_SPEED)
            viewModelScope.launch {
                playbackPreferences.setPlaybackSpeed(PlaybackPreferences.DEFAULT_SPEED)
            }
        }

        // Immediately update UI so the clicked queue item highlights without forcing a spinner
        // before Room/local download status is checked.
        _uiState.value = _uiState.value.copy(
            videoId = videoId,
            error = null,
            isBuffering = false,
            currentSpeed = if (resetSpeed) PlaybackPreferences.DEFAULT_SPEED else _uiState.value.currentSpeed
        )

        val action: () -> Unit = {
            loadMediaJob?.cancel()
            loadMediaJob = viewModelScope.launch {
                loadMedia(videoId, streamIndex, downloadId, resetSpeed)
            }
        }

        if (_player.value != null) {
            action()
        } else {
            pendingInit = action
        }
    }

    private fun selectBestDefaultStream(streams: List<StreamSource>): Pair<Int, StreamSource>? {
        val idx360 = streams.indexOfFirst { it.format != "audio" && it.quality == "360p" }
        if (idx360 >= 0) return idx360 to streams[idx360]
        val idxVideo = streams.indexOfFirst { it.format != "audio" && it.format != "audio_only" }
        if (idxVideo >= 0) return idxVideo to streams[idxVideo]
        if (streams.isNotEmpty()) return 0 to streams[0]
        return null
    }

    private fun resolveStreamIndex(
        info: ExtractedVideoInfo?,
        streamIndex: Int,
        downloadId: Long?,
    ): Pair<Int, StreamSource?> {
        if (info == null || info.streamSources.isEmpty()) return streamIndex to null
        return if (streamIndex == 0 && downloadId == null) {
            selectBestDefaultStream(info.streamSources) ?: (0 to info.streamSources[0])
        } else if (streamIndex < info.streamSources.size) {
            streamIndex to info.streamSources[streamIndex]
        } else {
            0 to info.streamSources[0]
        }
    }

    private suspend fun ensureInfo(videoId: String): ExtractedVideoInfo? {
        var info = lastResultCache.get(videoId)?.takeUnless { it.isOfflineFallback }
            ?: videoInfo?.takeIf { it.videoId == videoId && !it.isOfflineFallback }
        if (info == null) {
            if (!isNetworkAvailable()) return null
            val url = "https://www.youtube.com/watch?v=$videoId"
            for (attempt in 1..2) {
                if (!isNetworkAvailable()) break
                try {
                    val extracted = youTubeExtractor.extractVideo(url)
                    videoInfo = extracted
                    lastResultCache.put(videoId, extracted)
                    info = extracted
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (attempt < 2 && isNetworkAvailable()) kotlinx.coroutines.delay(400) else e.printStackTrace()
                }
            }
        } else {
            videoInfo = info
        }
        return info
    }

    private suspend fun loadMedia(videoId: String, streamIndex: Int, downloadId: Long?, resetSpeed: Boolean) {
        val controller = _player.value ?: return

        // Room and the file system first: a downloaded file must start without the network.
        val localVideo = videoDao.getVideoById(videoId)
        val localDownloads = downloadRepository.getLocalDownloadsForVideo(videoId)
        if (currentVideoId != videoId) return

        var info: ExtractedVideoInfo? = lastResultCache.get(videoId)?.takeUnless { it.isOfflineFallback }
            ?: videoInfo?.takeIf { it.videoId == videoId && !it.isOfflineFallback }
        if (info != null) videoInfo = info
        var resolved = resolveStreamIndex(info, streamIndex, downloadId)
        var source = resolvePlaybackSource(localDownloads, resolved.second, info != null, downloadId)

        if (source == PlaybackSource.NeedsNetwork) {
            if (!isNetworkAvailable()) {
                _uiState.value = _uiState.value.copy(
                    title = localVideo?.title?.takeIf { it.isNotBlank() } ?: _uiState.value.title,
                    channelName = localVideo?.channelName?.takeIf { it.isNotBlank() } ?: _uiState.value.channelName,
                    thumbnailUrl = localVideo?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: _uiState.value.thumbnailUrl,
                    isLocal = false,
                    isBuffering = false,
                    error = "No internet connection. Download this video to play offline."
                )
                return
            }
            // Nothing on disk to play, so this is the one place allowed to wait for the network.
            _uiState.value = _uiState.value.copy(isLocal = false, isBuffering = true)
            info = ensureInfo(videoId)
            if (currentVideoId != videoId) return
            if (info == null) {
                _uiState.value = _uiState.value.copy(
                    isLocal = false,
                    isBuffering = false,
                    error = if (isNetworkAvailable()) {
                        "Failed to load video stream"
                    } else {
                        "No internet connection. Download this video to play offline."
                    }
                )
                return
            }
            resolved = resolveStreamIndex(info, streamIndex, downloadId)
            source = resolvePlaybackSource(localDownloads, resolved.second, info != null, downloadId)
        }
        if (currentVideoId != videoId) return

        val resolvedIndex = resolved.first
        val localFile = (source as? PlaybackSource.Local)?.download
        val streamSource = (source as? PlaybackSource.Stream)?.streamSource
        val isLocalPlayback = localFile != null
        currentStreamIndex = resolvedIndex

        if (!isLocalPlayback && !isNetworkAvailable()) {
            _uiState.value = _uiState.value.copy(
                title = info?.title?.takeIf { it.isNotBlank() } ?: localVideo?.title?.takeIf { it.isNotBlank() } ?: _uiState.value.title,
                channelName = info?.channelName?.takeIf { it.isNotBlank() } ?: localVideo?.channelName?.takeIf { it.isNotBlank() } ?: _uiState.value.channelName,
                thumbnailUrl = resolveInitialThumbnail(
                    isLocal = false,
                    localDownloadThumbnail = null,
                    localVideoThumbnail = localVideo?.thumbnailUrl,
                    infoThumbnail = info?.thumbnailUrl,
                ) ?: _uiState.value.thumbnailUrl,
                isLocal = false,
                isBuffering = false,
                error = "No internet connection. Download this video to play offline."
            )
            return
        }

        val speed = if (resetSpeed) {
            PlaybackPreferences.DEFAULT_SPEED
        } else {
            _uiState.value.currentSpeed
        }
        controller.setPlaybackSpeed(speed)
        _uiState.value = _uiState.value.copy(currentSpeed = speed)

        val uri = if (localFile != null) {
            android.net.Uri.fromFile(java.io.File(localFile.filePath)).toString()
        } else if (streamSource != null) {
            streamSource.url
        } else {
            _uiState.value = _uiState.value.copy(isLocal = false, error = "No playable source found", isBuffering = false)
            return
        }

        val audioUri = if (localFile == null && streamSource != null && streamSource.format == "video_only" && info != null) {
            val isWebmVideo = streamSource.mimeType.contains("webm", ignoreCase = true) || streamSource.codec.contains("webm", ignoreCase = true)
            val compatibleAudioStreams = info.streamSources
                .filter { it.format == "audio" }
                .filter {
                    val mime = it.mimeType.lowercase()
                    val codec = it.codec.lowercase()
                    if (isWebmVideo) {
                        mime.contains("webm") || mime.contains("ogg") || codec.contains("webm") || codec.contains("opus")
                    } else {
                        mime.contains("mp4") || mime.contains("m4a") || codec.contains("m4a") || codec.contains("aac")
                    }
                }
            val audioStreamsToUse = if (compatibleAudioStreams.isNotEmpty()) compatibleAudioStreams else {
                info.streamSources.filter { it.format == "audio" }
            }
            val audioStream = audioStreamsToUse
                .maxByOrNull { it.quality.replace("kbps", "").toIntOrNull() ?: 0 }
            audioStream?.url
        } else {
            null
        }

        val title = if (isLocalPlayback) {
            localFile?.title?.takeIf { it.isNotBlank() }
                ?: localVideo?.title?.takeIf { it.isNotBlank() }
                ?: info?.title?.takeIf { it.isNotBlank() }
                ?: "Unknown"
        } else {
            info?.title?.takeIf { it.isNotBlank() }
                ?: localFile?.title?.takeIf { it.isNotBlank() }
                ?: localVideo?.title?.takeIf { it.isNotBlank() }
                ?: "Unknown"
        }
        val channel = if (isLocalPlayback) {
            localVideo?.channelName?.takeIf { it.isNotBlank() }
                ?: info?.channelName?.takeIf { it.isNotBlank() }
                ?: ""
        } else {
            info?.channelName?.takeIf { it.isNotBlank() }
                ?: localVideo?.channelName?.takeIf { it.isNotBlank() }
                ?: ""
        }
        val thumbnail = resolveInitialThumbnail(
            isLocal = isLocalPlayback,
            localDownloadThumbnail = localFile?.thumbnailUrl,
            localVideoThumbnail = localVideo?.thumbnailUrl,
            infoThumbnail = info?.thumbnailUrl,
        )

        val lastPlayback = historyDao.getLatestPlayback(videoId)
        val startPosition = 0L
        val savedPosition = lastPlayback?.positionMillis ?: 0L
        maxSavedPositionMs = savedPosition
        
        sessionTotalWatchTime = lastPlayback?.totalWatchTimeMillis ?: 0L
        countedThisSession = false
        videoDao.updateLastPlayedAt(videoId, System.currentTimeMillis())

        val durationSeconds = info?.durationSeconds ?: localVideo?.durationSeconds ?: 0L
        val quality = if (localFile != null) {
            if (localFile.format == "audio" || localFile.format == "audio_extracted") {
                localFile.quality
            } else {
                localFile.quality.substringBefore(" (")
            }
        } else {
            streamSource?.quality
        }
        val completedDownloadQualities = localDownloads
            .filter { it.status == DownloadStatus.COMPLETED && it.filePath.isNotEmpty() && java.io.File(it.filePath).exists() }
            .map { it.quality }
        val fallbackStreams = localDownloads
            .filter { it.status == DownloadStatus.COMPLETED && it.filePath.isNotEmpty() && java.io.File(it.filePath).exists() }
            .map { download ->
                StreamSource(
                    url = android.net.Uri.fromFile(java.io.File(download.filePath)).toString(),
                    format = download.format,
                    quality = download.quality,
                    mimeType = if (download.format.contains("audio")) "audio/*" else "video/*",
                    contentLength = download.fileSizeBytes
                )
            }
        _uiState.value = _uiState.value.copy(
            title = title,
            channelName = channel,
            thumbnailUrl = thumbnail,
            isAudioOnly = localFile?.format == "audio" || localFile?.format == "audio_extracted",
            durationMs = if (localFile != null) 0L else durationSeconds * 1000,
            positionMs = startPosition,
            historyPositionMs = savedPosition,
            videoId = videoId,
            watchCount = localVideo?.watchCount ?: 0,
            isLocal = isLocalPlayback,
            isBuffering = !isLocalPlayback,
            streamIndex = resolvedIndex,
            downloadId = localFile?.id,
            videoQuality = quality,
            availableStreams = info?.streamSources ?: fallbackStreams,
            completedDownloadQualities = completedDownloadQualities,
            error = null
        )

        val mediaMetadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(channel)

        if (!thumbnail.isNullOrEmpty()) {
            val artworkUri = if (
                thumbnail.startsWith("http", ignoreCase = true) ||
                thumbnail.startsWith("content", ignoreCase = true) ||
                thumbnail.startsWith("file", ignoreCase = true)
            ) {
                android.net.Uri.parse(thumbnail)
            } else {
                android.net.Uri.fromFile(java.io.File(thumbnail))
            }
            mediaMetadataBuilder.setArtworkUri(artworkUri)
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setMediaId(videoId)
            .setUri(uri)
            .setMediaMetadata(mediaMetadataBuilder.build())

        if (audioUri != null) {
            mediaItemBuilder.setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setExtras(android.os.Bundle().apply {
                        putString("audio_url", audioUri)
                    })
                    .build()
            )
        }

        val mediaItem = mediaItemBuilder.build()
        controller.setMediaItem(mediaItem)
        controller.seekTo(startPosition)
        controller.prepare()
        controller.play()

        if (shouldEnrichInBackground(isLocal = isLocalPlayback, hasInfo = info != null, isNetworkAvailable = isNetworkAvailable())) {
            enrichInBackground(videoId)
        }
    }

    /**
     * Fills in title/thumbnail/stream list for a download that is already playing. The playing
     * media item, position and buffering state are never touched: the file on disk stays the
     * source even if this request finishes, hangs, or never completes.
     */
    private fun enrichInBackground(videoId: String) {
        if (!isNetworkAvailable()) return
        enrichmentJob?.cancel()
        enrichmentJob = viewModelScope.launch {
            if (!isNetworkAvailable()) return@launch
            val info = ensureInfo(videoId) ?: return@launch
            if (currentVideoId != videoId || _uiState.value.videoId != videoId) return@launch
            val state = _uiState.value
            _uiState.value = state.copy(
                title = info.title.ifEmpty { state.title },
                channelName = info.channelName.ifEmpty { state.channelName },
                thumbnailUrl = resolveEnrichedThumbnail(state.thumbnailUrl, info.thumbnailUrl),
                availableStreams = info.streamSources.ifEmpty { state.availableStreams },
            )
        }
    }

    fun togglePlayPause() {
        val controller = _player.value ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun seekTo(positionMs: Long) {
        val controller = _player.value ?: return
        controller.seekTo(positionMs)
        _uiState.value = _uiState.value.copy(positionMs = positionMs)
        checkAndMarkWatched(positionMs, controller.duration)
    }

    fun seekRelative(offsetMs: Long) {
        val controller = _player.value ?: return
        val newPosition = (controller.currentPosition + offsetMs).coerceIn(0L, maxOf(controller.duration, 0L))
        controller.seekTo(newPosition)
        _uiState.value = _uiState.value.copy(positionMs = newPosition)
        savePosition()
        checkAndMarkWatched(newPosition, controller.duration)
    }

    fun setSpeed(speed: Float) {
        val controller = _player.value ?: return
        controller.setPlaybackSpeed(speed)
        _uiState.value = _uiState.value.copy(currentSpeed = speed)
        viewModelScope.launch { playbackPreferences.setPlaybackSpeed(speed) }
    }

    private suspend fun ensureVideoExists(videoId: String) {
        if (videoDao.getVideoById(videoId) == null) {
            val info = videoInfo?.takeIf { it.videoId == videoId } ?: lastResultCache.get(videoId)
            if (info != null && info.videoId == videoId) {
                videoDao.insert(info.toVideoEntity())
            } else {
                val fallback = com.example.medianest.data.local.entity.VideoEntity(
                    id = videoId,
                    title = _uiState.value.title.ifEmpty { "Video ($videoId)" },
                    channelName = _uiState.value.channelName.ifEmpty { "Unknown Channel" },
                    channelId = "",
                    durationSeconds = _uiState.value.durationMs / 1000,
                    thumbnailUrl = _uiState.value.thumbnailUrl ?: "",
                    description = "",
                    uploadDate = ""
                )
                videoDao.insert(fallback)
            }
        }
    }

    private fun checkAndMarkWatched(pos: Long, duration: Long) {
        val videoId = currentVideoId ?: return
        if (autoMarkWatched && !countedThisSession && isWatchThresholdReached(pos, duration)) {
            countedThisSession = true
            viewModelScope.launch {
                ensureVideoExists(videoId)
                historyDao.insertWatchSession(
                    com.example.medianest.data.local.entity.WatchSessionEntity(
                        videoId = videoId,
                        watchedAt = System.currentTimeMillis()
                    )
                )
                videoDao.incrementWatchCount(videoId)
                val updatedVideo = videoDao.getVideoById(videoId)
                val newCount = updatedVideo?.watchCount ?: 0
                _uiState.value = _uiState.value.copy(watchCount = newCount)
            }
        }
    }

    private fun startPositionTracking() {
        positionTrackingJob?.cancel()
        positionTrackingJob = viewModelScope.launch {
            while (true) {
                delay(1_000)
                val controller = _player.value
                if (controller != null) {
                    if (controller.isPlaying) {
                        sessionTotalWatchTime += 1000L
                    }
                    val pos = controller.currentPosition
                    val duration = controller.duration
                    
                    checkAndMarkWatched(pos, duration)

                    val buf = controller.bufferedPosition
                    _uiState.value = _uiState.value.copy(
                        positionMs = pos,
                        bufferedPositionMs = buf
                    )
                    savePosition()
                }
            }
        }
    }

    private fun stopPositionTracking() {
        positionTrackingJob?.cancel()
        positionTrackingJob = null
        savePosition()
    }

    private fun savePosition() {
        val videoId = currentVideoId ?: return
        val controller = _player.value ?: return
        val pos = controller.currentPosition
        if (pos > maxSavedPositionMs) {
            maxSavedPositionMs = pos
            viewModelScope.launch {
                ensureVideoExists(videoId)
                historyDao.upsert(
                    HistoryEntity(
                        videoId = videoId,
                        positionMillis = pos,
                        playedAt = System.currentTimeMillis(),
                        totalWatchTimeMillis = sessionTotalWatchTime
                    )
                )
                videoDao.updateLastPlayedAt(videoId, System.currentTimeMillis())
            }
        }
    }

    private fun saveFinalPosition() {
        val videoId = currentVideoId ?: return
        val controller = _player.value ?: return
        val duration = controller.duration
        if (duration > maxSavedPositionMs) {
            maxSavedPositionMs = duration
            viewModelScope.launch {
                ensureVideoExists(videoId)
                historyDao.upsert(
                    HistoryEntity(
                        videoId = videoId,
                        positionMillis = duration,
                        playedAt = System.currentTimeMillis(),
                        totalWatchTimeMillis = sessionTotalWatchTime
                    )
                )
                videoDao.updateLastPlayedAt(videoId, System.currentTimeMillis())
            }
        }
    }

    fun retry() {
        val videoId = currentVideoId ?: return
        val streamIndex = currentStreamIndex
        val downloadId = currentDownloadId
        currentStreamIndex = -1
        currentDownloadId = null
        _uiState.value = _uiState.value.copy(error = null)
        initialize(videoId, if (streamIndex < 0) 0 else streamIndex, downloadId)
    }

    fun resetError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun clearHistoryPosition() {
        _uiState.value = _uiState.value.copy(historyPositionMs = 0L)
    }

    fun forceSaveCurrentPosition() {
        val videoId = currentVideoId ?: return
        val controller = _player.value ?: return
        val pos = controller.currentPosition
        maxSavedPositionMs = pos
        _uiState.value = _uiState.value.copy(historyPositionMs = pos)
        viewModelScope.launch {
            ensureVideoExists(videoId)
            historyDao.upsert(
                HistoryEntity(
                    videoId = videoId,
                    positionMillis = pos,
                    playedAt = System.currentTimeMillis(),
                    totalWatchTimeMillis = sessionTotalWatchTime
                )
            )
            videoDao.updateLastPlayedAt(videoId, System.currentTimeMillis())
        }
    }



    fun stopPlayback() {
        loadMediaJob?.cancel()
        loadMediaJob = null
        enrichmentJob?.cancel()
        enrichmentJob = null
        val controller = _player.value
        if (controller != null) {
            controller.stop()
            controller.clearMediaItems()
        }
        currentVideoId = null
        currentStreamIndex = 0
        videoInfo = null
        _uiState.value = PlayerUiState() // Reset UI State entirely
    }

    fun changeStreamQuality(streamIndex: Int) {
        val controller = _player.value ?: return
        val videoId = _uiState.value.videoId ?: currentVideoId ?: return
        val currentPos = controller.currentPosition
        val isPlaying = controller.isPlaying

        _uiState.value = _uiState.value.copy(
            positionMs = currentPos,
            streamIndex = streamIndex,
            error = null
        )
        currentStreamIndex = streamIndex

        loadMediaJob?.cancel()
        loadMediaJob = viewModelScope.launch {
            val info = videoInfo?.takeUnless { it.isOfflineFallback }
                ?: lastResultCache.get(videoId)?.takeUnless { it.isOfflineFallback }
            val uri: String
            val audioUri: String?
            val isLocalNow: Boolean
            val matchingLocalFile: DownloadEntity?
            val quality: String

            if (info == null) {
                val localDownloads = downloadRepository.getLocalDownloadsForVideo(videoId)
                    .filter { it.status == DownloadStatus.COMPLETED && it.filePath.isNotEmpty() && java.io.File(it.filePath).exists() }
                if (streamIndex >= localDownloads.size) return@launch
                val fallbackDownload = localDownloads[streamIndex]
                matchingLocalFile = fallbackDownload
                isLocalNow = true
                uri = android.net.Uri.fromFile(java.io.File(fallbackDownload.filePath)).toString()
                audioUri = null
                quality = fallbackDownload.quality.substringBefore(" (")
            } else {
                if (streamIndex >= info.streamSources.size) return@launch
                val streamSource = info.streamSources[streamIndex]
                val localDownloads = downloadRepository.getLocalDownloadsForVideo(videoId)
                val streamQuality = if (streamSource.format == "audio") {
                    streamSource.quality
                } else if (!streamSource.codec.isNullOrEmpty()) {
                    "${streamSource.quality} (${streamSource.codec})"
                } else {
                    streamSource.quality
                }
                val streamRes = streamSource.quality.takeWhile { it.isDigit() }
                val localMatch = localDownloads.firstOrNull {
                    it.status == DownloadStatus.COMPLETED && it.filePath.isNotEmpty() && java.io.File(it.filePath).exists() &&
                    (it.quality == streamQuality || it.quality.takeWhile { c -> c.isDigit() } == streamRes) &&
                    it.format != "audio"
                }

                matchingLocalFile = localMatch
                isLocalNow = localMatch != null
                if (!isLocalNow && !isNetworkAvailable()) {
                    _uiState.value = _uiState.value.copy(
                        isBuffering = false,
                        error = "No internet connection. That quality is not downloaded."
                    )
                    return@launch
                }
                uri = if (localMatch != null) {
                    android.net.Uri.fromFile(java.io.File(localMatch.filePath)).toString()
                } else {
                    streamSource.url
                }

                audioUri = if (localMatch == null && streamSource.format == "video_only") {
                    val isWebmVideo = streamSource.mimeType.contains("webm", ignoreCase = true) || streamSource.codec.contains("webm", ignoreCase = true)
                    val compatibleAudioStreams = info.streamSources
                        .filter { it.format == "audio" }
                        .filter {
                            val mime = it.mimeType.lowercase()
                            val codec = it.codec.lowercase()
                            if (isWebmVideo) {
                                mime.contains("webm") || mime.contains("ogg") || codec.contains("webm") || codec.contains("opus")
                            } else {
                                mime.contains("mp4") || mime.contains("m4a") || codec.contains("m4a") || codec.contains("aac")
                            }
                        }
                    val audioStreamsToUse = if (compatibleAudioStreams.isNotEmpty()) compatibleAudioStreams else {
                        info.streamSources.filter { it.format == "audio" }
                    }
                    val audioStream = audioStreamsToUse
                        .maxByOrNull { it.quality.replace("kbps", "").toIntOrNull() ?: 0 }
                    audioStream?.url
                } else {
                    null
                }

                quality = if (localMatch != null) {
                    localMatch.quality.substringBefore(" (")
                } else {
                    streamSource.quality
                }
            }

            val title = _uiState.value.title
            val channel = _uiState.value.channelName
            val thumbnail = _uiState.value.thumbnailUrl

            val mediaMetadataBuilder = MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(channel)

            if (!thumbnail.isNullOrEmpty()) {
                val artworkUri = if (
                    thumbnail.startsWith("http", ignoreCase = true) ||
                    thumbnail.startsWith("content", ignoreCase = true) ||
                    thumbnail.startsWith("file", ignoreCase = true)
                ) {
                    android.net.Uri.parse(thumbnail)
                } else {
                    android.net.Uri.fromFile(java.io.File(thumbnail))
                }
                mediaMetadataBuilder.setArtworkUri(artworkUri)
            }

            val mediaItemBuilder = MediaItem.Builder()
                .setMediaId(videoId)
                .setUri(uri)
                .setMediaMetadata(mediaMetadataBuilder.build())

            if (audioUri != null) {
                mediaItemBuilder.setRequestMetadata(
                    MediaItem.RequestMetadata.Builder()
                        .setExtras(android.os.Bundle().apply {
                            putString("audio_url", audioUri)
                        })
                        .build()
                )
            }

            _uiState.value = _uiState.value.copy(
                videoQuality = quality,
                isLocal = isLocalNow,
                isBuffering = !isLocalNow,
                downloadId = matchingLocalFile?.id
            )

            val mediaItem = mediaItemBuilder.build()
            controller.setMediaItem(mediaItem)
            controller.seekTo(currentPos)
            controller.prepare()
            controller.setPlaybackSpeed(_uiState.value.currentSpeed)
            if (isPlaying) {
                controller.play()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        positionTrackingJob?.cancel()
        positionTrackingJob = null
        enrichmentJob?.cancel()
        enrichmentJob = null
        _player.value?.removeListener(playerListener)
        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }
        _player.value = null
    }
}
