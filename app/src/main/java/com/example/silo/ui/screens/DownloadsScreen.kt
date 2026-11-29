package com.example.silo.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.silo.R
import com.example.silo.data.local.entity.BulkDownloadJobEntity
import com.example.silo.data.local.entity.BulkDownloadJobStatus
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.ui.components.DownloadProgressBar
import com.example.silo.ui.components.DownloadProgressStage
import com.example.silo.ui.components.EmptyState
import com.example.silo.ui.components.EndOfListIndicator
import com.example.silo.ui.components.GlassCard
import com.example.silo.ui.components.FullTitlesToggle
import com.example.silo.ui.components.LocalFullTitles
import com.example.silo.ui.components.LoadingState
import com.example.silo.ui.components.SiloButton
import com.example.silo.ui.components.SiloButtonSize
import com.example.silo.ui.components.SiloButtonVariant
import com.example.silo.ui.components.SiloChip
import com.example.silo.ui.components.SiloFilterRow
import com.example.silo.ui.components.SiloIconButton
import com.example.silo.ui.components.SiloIconButtonSize
import com.example.silo.ui.components.SiloSnackbarHost
import com.example.silo.ui.components.SiloSortBottomSheet
import com.example.silo.ui.components.SiloSortOption
import com.example.silo.ui.components.SiloTopAppBar
import com.example.silo.ui.components.NotificationBellAction
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloSemanticColors
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils
import com.example.silo.ui.viewmodel.DownloadsViewModel
import com.example.silo.ui.viewmodel.PendingRestartConfirmation
import kotlinx.coroutines.launch
import java.io.File
import java.util.ArrayList

// -----------------------------------------------------------------------------
// Helper Utilities & Sort Functions
// -----------------------------------------------------------------------------

fun compactDuration(ms: Long): String {
    val totalSecs = (ms / 1000L).coerceAtLeast(0L)
    if (totalSecs <= 0L) return "0s"
    return when {
        totalSecs < 60 -> "${totalSecs}s"
        totalSecs < 3600 -> "%dm%02ds".format(totalSecs / 60, totalSecs % 60)
        else -> "%dh%02dm".format(totalSecs / 3600, (totalSecs % 3600) / 60)
    }
}

fun buildMetaLine(msg: String, format: String): String {
    if (msg.isBlank()) return ""
    val parts = msg.split("|")
    val items = mutableListOf<String>()
    when {
        msg.startsWith("downloading_video") || msg.startsWith("downloading_audio") -> {
            appendSpeed(items, parts, 4)
            appendTiming(items, parts, 5)
        }
        msg.startsWith("merging") -> {
            appendSpeed(items, parts, 4)
            appendTiming(items, parts, 2)
        }
        msg.startsWith("downloading|") -> {
            appendSpeed(items, parts, 1)
            appendTiming(items, parts, 2)
        }
        format == "audio_extracted" && msg.startsWith("extracting|") -> {
            appendTiming(items, parts, 1)
        }
    }
    return items.joinToString(" · ")
}

private fun appendSpeed(items: MutableList<String>, parts: List<String>, index: Int) {
    val speed = parts.getOrNull(index)?.trim().orEmpty()
    if (speed.isEmpty()) return
    val rawBytes = speed.toLongOrNull()
    val formatted = if (rawBytes != null && rawBytes > 0L) {
        val mbps = rawBytes / (1024f * 1024f)
        if (mbps >= 1f) "%.1f MB/s".format(mbps) else "%.0f KB/s".format(rawBytes / 1024f)
    } else {
        speed
    }
    items.add(formatted)
}

private fun appendTiming(items: MutableList<String>, parts: List<String>, offset: Int) {
    val elapsedMs = parts.getOrNull(offset)?.toLongOrNull() ?: return
    val remainingMs = parts.getOrNull(offset + 1)?.toLongOrNull() ?: return
    if (elapsedMs >= 0L) items.add(compactDuration(elapsedMs))
    if (remainingMs > 0L) items.add("${compactDuration(remainingMs)} left")
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024f
    val mb = kb / 1024f
    val gb = mb / 1024f
    return when {
        gb >= 1f -> "%.2f GB".format(gb)
        mb >= 1f -> "%.1f MB".format(mb)
        kb >= 1f -> "%.0f KB".format(kb)
        else -> "$bytes B"
    }
}

private fun formatSpeed(rawSpeed: String?): String? {
    if (rawSpeed.isNullOrBlank()) return null
    val rawBytes = rawSpeed.trim().toLongOrNull()
    return if (rawBytes != null && rawBytes > 0L) {
        val mbps = rawBytes / (1024f * 1024f)
        if (mbps >= 1f) "%.1f MB/s".format(mbps) else "%.0f KB/s".format(rawBytes / 1024f)
    } else {
        rawSpeed.trim().takeIf { it.isNotBlank() }
    }
}

/**
 * Resolves download resolution falling back to configured [defaultResolution] or [DownloadPreferences.DEFAULT_RESOLUTION].
 */
fun resolveDownloadResolution(
    explicitResolution: String? = null,
    defaultResolution: String? = null
): String {
    return explicitResolution?.takeIf { it.isNotBlank() }
        ?: defaultResolution?.takeIf { it.isNotBlank() }
        ?: DownloadPreferences.DEFAULT_RESOLUTION
}

/**
 * Sort categories available in the Downloads screen per Design 2.0 specification.
 */
enum class DownloadSortCategory(val label: String, val defaultMode: String) {
    DATE_PUBLISHED("Published Date", "DATE_PUBLISHED_DESC"),
    LAST_WATCHED("Last Watched", "LAST_WATCHED_DESC"),
    DATE("Date", "DATE_DESC"),
    PROGRESS("Progress", "PROGRESS_DESC"),
    SIZE("Size", "SIZE_DESC"),
    STATUS("Status", "STATUS_ASC")
}

fun getSortCategory(mode: String): DownloadSortCategory = when {
    mode.startsWith("DATE_PUBLISHED") -> DownloadSortCategory.DATE_PUBLISHED
    mode.startsWith("LAST_WATCHED") -> DownloadSortCategory.LAST_WATCHED
    mode.startsWith("DATE") -> DownloadSortCategory.DATE
    mode.startsWith("PROGRESS") -> DownloadSortCategory.PROGRESS
    mode.startsWith("SIZE") -> DownloadSortCategory.SIZE
    mode.startsWith("STATUS") -> DownloadSortCategory.STATUS
    else -> DownloadSortCategory.DATE
}

fun isSortAscending(mode: String): Boolean = mode.endsWith("_ASC")

fun toggleSortMode(category: DownloadSortCategory, currentMode: String): String {
    val currentCat = getSortCategory(currentMode)
    return if (currentCat == category) {
        val currentIsAsc = isSortAscending(currentMode)
        val newDir = if (currentIsAsc) "DESC" else "ASC"
        "${category.name}_$newDir"
    } else {
        category.defaultMode
    }
}

/**
 * Sorts the download list according to [sortMode] preference.
 */
fun sortDownloads(
    downloads: List<DownloadEntity>,
    sortMode: String = DownloadPreferences.DEFAULT_SORT_MODE,
    videoMap: Map<String, VideoEntity> = emptyMap()
): List<DownloadEntity> {
    val category = getSortCategory(sortMode)
    val isAsc = isSortAscending(sortMode)
    return when (category) {
        DownloadSortCategory.DATE_PUBLISHED -> {
            downloads.sortedWith(
                UiUtils.nullsLastComparator<DownloadEntity, Long>(isAsc) { d ->
                    val v = videoMap[d.videoId]
                    UiUtils.parseUploadDate(v?.uploadDate, v?.addedAt)?.time
                }.thenByDescending { it.downloadedAt }.thenByDescending { it.id }
            )
        }
        DownloadSortCategory.LAST_WATCHED -> {
            downloads.sortedWith(
                UiUtils.nullsLastComparator<DownloadEntity, Long>(isAsc) { d ->
                    listOfNotNull(d.lastPlayedAt, videoMap[d.videoId]?.lastPlayedAt).maxOrNull()
                }.thenByDescending { it.downloadedAt }.thenByDescending { it.id }
            )
        }
        DownloadSortCategory.DATE -> {
            if (isAsc) {
                downloads.sortedWith(
                    compareBy<DownloadEntity> { it.downloadedAt }
                        .thenBy { it.id }
                )
            } else {
                downloads.sortedWith(
                    compareByDescending<DownloadEntity> { it.downloadedAt }
                        .thenByDescending { it.id }
                )
            }
        }
        DownloadSortCategory.PROGRESS -> {
            if (isAsc) {
                downloads.sortedWith(
                    compareBy<DownloadEntity> { it.progress }
                        .thenBy { it.downloadedAt }
                        .thenBy { it.id }
                )
            } else {
                downloads.sortedWith(
                    compareByDescending<DownloadEntity> { it.progress }
                        .thenByDescending { it.downloadedAt }
                        .thenByDescending { it.id }
                )
            }
        }
        DownloadSortCategory.SIZE -> {
            if (isAsc) {
                downloads.sortedWith(
                    compareBy<DownloadEntity> { it.fileSizeBytes }
                        .thenBy { it.downloadedAt }
                        .thenBy { it.id }
                )
            } else {
                downloads.sortedWith(
                    compareByDescending<DownloadEntity> { it.fileSizeBytes }
                        .thenByDescending { it.downloadedAt }
                        .thenByDescending { it.id }
                )
            }
        }
        DownloadSortCategory.STATUS -> {
            fun statusRank(status: DownloadStatus): Int = when (status) {
                DownloadStatus.DOWNLOADING -> 0
                DownloadStatus.QUEUED -> 1
                DownloadStatus.PAUSED -> 2
                DownloadStatus.FAILED -> 3
                DownloadStatus.CANCELED -> 4
                DownloadStatus.COMPLETED -> 5
            }
            if (isAsc) {
                downloads.sortedWith(
                    compareBy<DownloadEntity> { statusRank(it.status) }
                        .thenByDescending { it.downloadedAt }
                        .thenByDescending { it.id }
                )
            } else {
                downloads.sortedWith(
                    compareByDescending<DownloadEntity> { statusRank(it.status) }
                        .thenByDescending { it.downloadedAt }
                        .thenByDescending { it.id }
                )
            }
        }
    }
}

/**
 * Applies in-memory custom queue order to downloads list, falling back to [sortMode] for new items.
 */
fun applyQueueOrder(
    downloads: List<DownloadEntity>,
    queueOrder: List<Long>,
    sortMode: String,
    videoMap: Map<String, VideoEntity> = emptyMap()
): List<DownloadEntity> {
    if (queueOrder.isEmpty()) {
        return sortDownloads(downloads, sortMode, videoMap)
    }
    val downloadMap = downloads.associateBy { it.id }
    val ordered = queueOrder.mapNotNull { downloadMap[it] }
    val remaining = downloads.filterNot { it.id in queueOrder.toSet() }
    val sortedRemaining = sortDownloads(remaining, sortMode, videoMap)
    return ordered + sortedRemaining
}

enum class CompletedMediaFilter(val label: String) {
    ALL("All"),
    VIDEO("Video"),
    AUDIO("Audio")
}

data class ParsedProgressInfo(
    val stage: DownloadProgressStage,
    val videoProgress: Float?,
    val audioProgress: Float?,
    val speedText: String?,
    val etaText: String?,
    val statusText: String,
    val percentage: Int,
    val elapsedText: String? = null
)

fun parseDownloadProgress(download: DownloadEntity): ParsedProgressInfo {
    val msg = download.errorMessage ?: ""
    val pct = (download.progress.coerceIn(0f, 1f) * 100).toInt()

    when (download.status) {
        DownloadStatus.QUEUED -> {
            return ParsedProgressInfo(
                stage = DownloadProgressStage.QUEUED,
                videoProgress = null,
                audioProgress = null,
                speedText = null,
                etaText = null,
                statusText = "Waiting in queue...",
                percentage = 0,
                elapsedText = null
            )
        }
        DownloadStatus.PAUSED -> {
            val statusText = if (download.fileSizeBytes > 0L) {
                "Paused · %.1f MB / %.1f MB".format(
                    (download.progress * download.fileSizeBytes) / (1024f * 1024f),
                    download.fileSizeBytes / (1024f * 1024f)
                )
            } else {
                "Paused"
            }
            return ParsedProgressInfo(
                stage = DownloadProgressStage.PAUSED,
                videoProgress = null,
                audioProgress = null,
                speedText = null,
                etaText = null,
                statusText = statusText,
                percentage = pct,
                elapsedText = null
            )
        }
        DownloadStatus.FAILED -> {
            return ParsedProgressInfo(
                stage = DownloadProgressStage.FAILED,
                videoProgress = null,
                audioProgress = null,
                speedText = null,
                etaText = null,
                statusText = if (msg.isNotBlank()) msg else "Download failed",
                percentage = pct,
                elapsedText = null
            )
        }
        DownloadStatus.CANCELED -> {
            return ParsedProgressInfo(
                stage = DownloadProgressStage.CANCELED,
                videoProgress = null,
                audioProgress = null,
                speedText = null,
                etaText = null,
                statusText = if (msg.isNotBlank()) msg else "Canceled",
                percentage = pct,
                elapsedText = null
            )
        }
        DownloadStatus.COMPLETED -> {
            if (msg == "file_missing") {
                return ParsedProgressInfo(
                    stage = DownloadProgressStage.FAILED,
                    videoProgress = null,
                    audioProgress = null,
                    speedText = null,
                    etaText = null,
                    statusText = "Source file missing",
                    percentage = 100,
                    elapsedText = null
                )
            }
            return ParsedProgressInfo(
                stage = DownloadProgressStage.COMPLETED,
                videoProgress = null,
                audioProgress = null,
                speedText = null,
                etaText = null,
                statusText = "Completed · %.1f MB".format(download.fileSizeBytes / (1024f * 1024f)),
                percentage = 100,
                elapsedText = null
            )
        }
        DownloadStatus.DOWNLOADING -> {
            val parts = msg.split("|")

            if (msg.startsWith("downloading_video")) {
                val vDownloaded = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                val vTotal = parts.getOrNull(2)?.toLongOrNull() ?: 0L
                val aTotal = parts.getOrNull(3)?.toLongOrNull() ?: 0L
                val speedRaw = parts.getOrNull(4)
                val elapsedMs = parts.getOrNull(5)?.toLongOrNull()
                val remainingMs = parts.getOrNull(6)?.toLongOrNull()

                val totalSize = vTotal + aTotal
                val downloadedMb = vDownloaded / (1024f * 1024f)
                val totalMb = if (totalSize > 0) totalSize / (1024f * 1024f) else (download.fileSizeBytes / (1024f * 1024f))

                val speedText = formatSpeed(speedRaw)
                val elapsedText = elapsedMs?.takeIf { it >= 0 }?.let { compactDuration(it) }
                val etaText = remainingMs?.takeIf { it > 0 }?.let { "${compactDuration(it)} left" }
                val statusText = "Downloading Video · %.1f MB / %.1f MB".format(downloadedMb, totalMb)

                return ParsedProgressInfo(
                    stage = DownloadProgressStage.VIDEO,
                    videoProgress = if (vTotal > 0) (vDownloaded.toFloat() / vTotal.toFloat()).coerceIn(0f, 1f) else download.progress,
                    audioProgress = 0f,
                    speedText = speedText,
                    etaText = etaText,
                    statusText = statusText,
                    percentage = pct,
                    elapsedText = elapsedText
                )
            } else if (msg.startsWith("downloading_audio")) {
                val aDownloaded = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                val aTotal = parts.getOrNull(2)?.toLongOrNull() ?: 0L
                val vTotal = parts.getOrNull(3)?.toLongOrNull() ?: 0L
                val speedRaw = parts.getOrNull(4)
                val elapsedMs = parts.getOrNull(5)?.toLongOrNull()
                val remainingMs = parts.getOrNull(6)?.toLongOrNull()

                val totalSize = vTotal + aTotal
                val totalDownloaded = vTotal + aDownloaded
                val downloadedMb = totalDownloaded / (1024f * 1024f)
                val totalMb = if (totalSize > 0) totalSize / (1024f * 1024f) else (download.fileSizeBytes / (1024f * 1024f))

                val speedText = formatSpeed(speedRaw)
                val elapsedText = elapsedMs?.takeIf { it >= 0 }?.let { compactDuration(it) }
                val etaText = remainingMs?.takeIf { it > 0 }?.let { "${compactDuration(it)} left" }
                val statusText = "Downloading Audio · %.1f MB / %.1f MB".format(downloadedMb, totalMb)

                val isDual = download.format == "video_only" || vTotal > 0
                return ParsedProgressInfo(
                    stage = DownloadProgressStage.AUDIO,
                    videoProgress = if (isDual) 1.0f else null,
                    audioProgress = if (isDual && aTotal > 0) (aDownloaded.toFloat() / aTotal.toFloat()).coerceIn(0f, 1f) else null,
                    speedText = speedText,
                    etaText = etaText,
                    statusText = statusText,
                    percentage = pct,
                    elapsedText = elapsedText
                )
            } else if (msg.startsWith("merging")) {
                val pctPart = parts.getOrNull(1)?.toIntOrNull()
                val elapsedMs = parts.getOrNull(2)?.toLongOrNull()
                val remainingMs = parts.getOrNull(3)?.toLongOrNull()
                val speedRaw = parts.getOrNull(4)
                val speedText = formatSpeed(speedRaw)
                val elapsedText = elapsedMs?.takeIf { it >= 0 }?.let { compactDuration(it) }
                val etaText = remainingMs?.takeIf { it > 0 }?.let { "${compactDuration(it)} left" }
                val statusText = if (pctPart != null) "Merging Video & Audio" else "Merging Video & Audio..."

                return ParsedProgressInfo(
                    stage = DownloadProgressStage.MERGING,
                    videoProgress = null,
                    audioProgress = null,
                    speedText = speedText,
                    etaText = etaText,
                    statusText = statusText,
                    percentage = pctPart ?: pct,
                    elapsedText = elapsedText
                )
            } else if (download.format == "audio_extracted" || msg.startsWith("extracting")) {
                val elapsedMs = parts.getOrNull(1)?.toLongOrNull()
                val remainingMs = parts.getOrNull(2)?.toLongOrNull()
                val elapsedText = elapsedMs?.takeIf { it >= 0 }?.let { compactDuration(it) }
                val etaText = remainingMs?.takeIf { it > 0 }?.let { "${compactDuration(it)} left" }
                return ParsedProgressInfo(
                    stage = DownloadProgressStage.EXTRACTING,
                    videoProgress = null,
                    audioProgress = null,
                    speedText = null,
                    etaText = etaText,
                    statusText = "Extracting Audio ($pct%)",
                    percentage = pct,
                    elapsedText = elapsedText
                )
            } else if (msg.startsWith("downloading|")) {
                val speedRaw = parts.getOrNull(1)
                val elapsedMs = parts.getOrNull(2)?.toLongOrNull()
                val remainingMs = parts.getOrNull(3)?.toLongOrNull()
                val speedText = formatSpeed(speedRaw)
                val elapsedText = elapsedMs?.takeIf { it >= 0 }?.let { compactDuration(it) }
                val etaText = remainingMs?.takeIf { it > 0 }?.let { "${compactDuration(it)} left" }
                val downloadedMb = (download.progress * download.fileSizeBytes) / (1024f * 1024f)
                val totalMb = download.fileSizeBytes / (1024f * 1024f)
                val statusText = if (download.fileSizeBytes > 0) "%.1f MB / %.1f MB".format(downloadedMb, totalMb) else "Downloading..."

                val stage = if (download.format == "audio" || download.format == "audio_extracted") DownloadProgressStage.AUDIO else DownloadProgressStage.VIDEO
                return ParsedProgressInfo(
                    stage = stage,
                    videoProgress = null,
                    audioProgress = null,
                    speedText = speedText,
                    etaText = etaText,
                    statusText = statusText,
                    percentage = pct,
                    elapsedText = elapsedText
                )
            } else {
                val downloadedMb = (download.progress * download.fileSizeBytes) / (1024f * 1024f)
                val totalMb = download.fileSizeBytes / (1024f * 1024f)
                val statusText = if (download.fileSizeBytes > 0) "%.1f MB / %.1f MB".format(downloadedMb, totalMb) else "Downloading ($pct%)"
                val stage = if (download.format == "audio" || download.format == "audio_extracted") DownloadProgressStage.AUDIO else DownloadProgressStage.VIDEO
                return ParsedProgressInfo(
                    stage = stage,
                    videoProgress = null,
                    audioProgress = null,
                    speedText = null,
                    etaText = null,
                    statusText = statusText,
                    percentage = pct,
                    elapsedText = null
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Downloads Screen Implementation (Design 2.0)
// -----------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onPlayDownload: (DownloadEntity) -> Unit,
    onVideoClick: (String) -> Unit,
    onNavigateToNotifications: () -> Unit = {},
    reselectCount: Int = 0,
    viewModel: DownloadsViewModel = hiltViewModel(LocalContext.current as ComponentActivity),
    downloadPreferences: DownloadPreferences? = null
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val prefs = downloadPreferences ?: remember(context) { DownloadPreferences(context) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val copyDownloadLink: (DownloadEntity) -> Unit = { dl ->
        val linkUrl = dl.videoUrl?.takeIf { it.isNotBlank() } ?: UiUtils.videoUrl(dl.videoId)
        val copied = UiUtils.copyLink(context, linkUrl)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(if (copied) "Link copied to clipboard" else "Failed to copy link")
        }
    }
    val sortMode by prefs.sortMode.collectAsStateWithLifecycle(initialValue = DownloadPreferences.DEFAULT_SORT_MODE)
    val defaultResolution by prefs.defaultResolution.collectAsStateWithLifecycle(initialValue = DownloadPreferences.DEFAULT_RESOLUTION)
    val collectionsPreferences = remember(context) { CollectionsPreferences(context) }
    val globalFullTitles by collectionsPreferences.fullTitles.collectAsStateWithLifecycle(
        initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES
    )
    var fullTitles by remember(globalFullTitles) { mutableStateOf(globalFullTitles) }

    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val bulkPrepJobs by viewModel.bulkPrepJobs.collectAsStateWithLifecycle()
    val queueOrder by viewModel.queueOrder.collectAsStateWithLifecycle()
    val videosMap by viewModel.videosMap.collectAsStateWithLifecycle()
    val sortedDownloads = remember(downloads, sortMode, queueOrder, videosMap) {
        applyQueueOrder(downloads ?: emptyList(), queueOrder, sortMode, videosMap)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playingVideoId by viewModel.playingVideoId.collectAsStateWithLifecycle()
    val playingUri by viewModel.playingUri.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    // Dialog and interactive states
    var showDeleteDialogFor by remember { mutableStateOf<DownloadEntity?>(null) }
    var showRestartDialogFor by remember { mutableStateOf<DownloadEntity?>(null) }
    val pendingRestart by PendingRestartConfirmation.pendingRestart.collectAsStateWithLifecycle()
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var showMaxConcurrentDialog by remember { mutableStateOf(false) }
    var showSortBottomSheet by remember { mutableStateOf(false) }

    // Segmented filtering and batch selection
    var completedFilter by rememberSaveable { mutableStateOf(CompletedMediaFilter.ALL) }
    var isBatchMode by rememberSaveable { mutableStateOf(false) }
    var selectedBatchIds by rememberSaveable(
        stateSaver = listSaver(
            save = { it.toList() },
            restore = { it.toSet() }
        )
    ) { mutableStateOf<Set<Long>>(emptySet()) }
    val listState = rememberLazyListState()
    var lastHandledReselectCount by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(reselectCount) {
        if (reselectCount > lastHandledReselectCount) {
            lastHandledReselectCount = reselectCount
            isBatchMode = false
            selectedBatchIds = emptySet()
            showSortBottomSheet = false
            showMaxConcurrentDialog = false
            showDeleteDialogFor = null
            showBatchDeleteDialog = false
            showRestartDialogFor = null
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.animateScrollToItem(0)
            }
        }
    }

    // Separate Active vs Completed downloads
    val activeDownloads = remember(sortedDownloads) {
        sortedDownloads.filter { it.status != DownloadStatus.COMPLETED || it.errorMessage == "file_missing" }
    }
    val completedDownloads = remember(sortedDownloads) {
        sortedDownloads.filter { it.status == DownloadStatus.COMPLETED && it.errorMessage != "file_missing" }
    }

    val completedVideoCount = remember(completedDownloads) {
        completedDownloads.count { !it.format.contains("audio") }
    }
    val completedAudioCount = remember(completedDownloads) {
        completedDownloads.count { it.format.contains("audio") }
    }

    val filteredCompleted = remember(completedDownloads, completedFilter) {
        when (completedFilter) {
            CompletedMediaFilter.ALL -> completedDownloads
            CompletedMediaFilter.VIDEO -> completedDownloads.filter { !it.format.contains("audio") }
            CompletedMediaFilter.AUDIO -> completedDownloads.filter { it.format.contains("audio") }
        }
    }

    LaunchedEffect(downloads, pendingRestart) {
        val request = pendingRestart ?: return@LaunchedEffect
        val currentDownloads = downloads ?: return@LaunchedEffect
        val download = currentDownloads.find { it.id == request.downloadId }
        if (download != null) {
            showRestartDialogFor = download
        }
        PendingRestartConfirmation.consumePendingRestart(request)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SiloColors.Background)
        ) {
        SiloTopAppBar(
            title = "Downloads",
            subtitle = "Offline downloads & queue",
            actions = {
                NotificationBellAction(onClick = onNavigateToNotifications)
            }
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshDownloads() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val currentDlList = downloads
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SiloSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.GroupGap),
                contentPadding = PaddingValues(
                    top = SiloSpacing.ScreenVertical,
                    bottom = SiloSpacing.ListBottomClearance
                )
            ) {
                // -----------------------------------------------------------------
                // Top Header & Controls Toolbar
                // -----------------------------------------------------------------
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Sort Bottom Sheet Trigger
                                val currentCategory = getSortCategory(sortMode)
                                val isAsc = isSortAscending(sortMode)
                                SiloButton(
                                    text = currentCategory.label,
                                    onClick = { showSortBottomSheet = true },
                                    variant = SiloButtonVariant.Secondary,
                                    size = SiloButtonSize.Small,
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(
                                                if (isAsc) R.drawable.ic_mn_arrow_up else R.drawable.ic_mn_arrow_down
                                            ),
                                            contentDescription = "Sort",
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Small)
                                        )
                                    }
                                )

                                // Max Concurrent Trigger
                                SiloButton(
                                    text = "Max: ${uiState.maxConcurrent}",
                                    onClick = { showMaxConcurrentDialog = true },
                                    variant = SiloButtonVariant.Secondary,
                                    size = SiloButtonSize.Small,
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_sliders),
                                            contentDescription = "Max concurrent",
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Small)
                                        )
                                    }
                                )
                            }

                            FullTitlesToggle(
                                checked = fullTitles,
                                onCheckedChange = { fullTitles = it }
                            )
                        }

                        // Secondary Action Controls Row (Pause All / Resume All)
                        if (!downloads.isNullOrEmpty()) {
                            val hasPauseable = activeDownloads.any { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                            val hasResumeable = activeDownloads.any { it.status == DownloadStatus.PAUSED }
                            if (hasPauseable || hasResumeable) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (hasPauseable) {
                                        SiloButton(
                                            text = "Pause All",
                                            onClick = { viewModel.pauseAllDownloads() },
                                            variant = SiloButtonVariant.Ghost,
                                            size = SiloButtonSize.ExtraSmall,
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_mn_pause),
                                                    contentDescription = null,
                                                    tint = SiloColors.TextSecondary,
                                                    modifier = Modifier.size(SiloIconSize.Small)
                                                )
                                            }
                                        )
                                    }

                                    if (hasResumeable) {
                                        SiloButton(
                                            text = "Resume All",
                                            onClick = { viewModel.resumeAllDownloads() },
                                            variant = SiloButtonVariant.Ghost,
                                            size = SiloButtonSize.ExtraSmall,
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_mn_play),
                                                    contentDescription = null,
                                                    tint = SiloColors.Accent,
                                                    modifier = Modifier.size(SiloIconSize.Small)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

            if (currentDlList == null && bulkPrepJobs.isEmpty()) {
                item {
                    LoadingState()
                }
            } else if (currentDlList.isNullOrEmpty() && bulkPrepJobs.isEmpty()) {
                item {
                    EmptyState(
                        title = "No downloads yet",
                        message = "Downloads will appear here. Extract a video or playlist from the Home tab.",
                        iconContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_download),
                                contentDescription = null,
                                tint = SiloColors.TextSecondary,
                                modifier = Modifier.size(SiloIconSize.EmptyState)
                            )
                        },
                        modifier = Modifier.padding(top = SiloSpacing.section)
                    )
                }
            } else if (!currentDlList.isNullOrEmpty()) {
                // -----------------------------------------------------------------
                // Download Storage & Status Overview Card
                // -----------------------------------------------------------------
                item {
                    DownloadStatsCard(downloads = currentDlList)
                }
            }

            // -----------------------------------------------------------------
            // Bulk Download Preparation Progress Cards (Non-blocking)
            // -----------------------------------------------------------------
            if (bulkPrepJobs.isNotEmpty()) {
                items(bulkPrepJobs, key = { "bulk_prep_${it.id}" }) { job ->
                    BulkPrepProgressCard(
                        job = job,
                        onCancel = { viewModel.cancelBulkJob(job.id) }
                    )
                }
            }

            // -----------------------------------------------------------------
            // Active Downloads Section
            // -----------------------------------------------------------------
            if (activeDownloads.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = SiloSpacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                        ) {
                            Text(
                                text = "Active Queue",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(SiloColors.AccentDeep)
                                    .padding(
                                        horizontal = SiloSpacing.sm,
                                        vertical = SiloSpacing.xxs
                                    )
                            ) {
                                Text(
                                    text = "${activeDownloads.size}",
                                    style = MaterialTheme.typography.labelSmall.tabular().copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = SiloColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                itemsIndexed(activeDownloads, key = { _, dl -> dl.id }) { index, download ->
                    ActiveDownloadCard(
                        download = download,
                        index = index,
                        totalCount = activeDownloads.size,
                        onDragMove = { targetIndex ->
                            viewModel.reorderDownloads(index, targetIndex, activeDownloads)
                        },
                        videosMap = videosMap,
                        onVideoClick = onVideoClick,
                        onDeleteClick = { showDeleteDialogFor = it },
                        onRestartClick = { showRestartDialogFor = it },
                        onCopyLink = copyDownloadLink,
                        viewModel = viewModel,
                        defaultResolution = defaultResolution,
                        fullTitles = fullTitles
                    )
                }
                item { EndOfListIndicator() }
            }

            // -----------------------------------------------------------------
            // Completed Downloads Section & Filters
            // -----------------------------------------------------------------
            if (completedDownloads.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (activeDownloads.isNotEmpty()) SiloSpacing.sm else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                            ) {
                                Text(
                                    text = "Completed downloads",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = SiloColors.TextPrimary
                                    )
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(SiloColors.Raised)
                                        .padding(
                                            horizontal = SiloSpacing.sm,
                                            vertical = SiloSpacing.xxs
                                        )
                                ) {
                                    Text(
                                        text = "${completedDownloads.size}",
                                        style = MaterialTheme.typography.labelSmall.tabular().copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = SiloColors.TextSecondary
                                    )
                                }
                            }

                            // Batch Select Toggle
                            SiloIconButton(
                                onClick = {
                                    isBatchMode = !isBatchMode
                                    if (!isBatchMode) selectedBatchIds = emptySet()
                                },
                                size = SiloIconButtonSize.Small,
                                tint = if (isBatchMode) SiloColors.Accent else SiloColors.TextSecondary,
                                containerColor = if (isBatchMode) SiloColors.Raised else Color.Transparent,
                                contentDescription = "Batch Select Mode"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_checkbox),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                            }
                        }

                        // Segmented Filter Bar: All / Video / Audio
                        SiloFilterRow(
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = SiloSpacing.xxs)
                        ) {
                            SiloChip(
                                label = "All",
                                badgeText = "${completedDownloads.size}",
                                selected = completedFilter == CompletedMediaFilter.ALL,
                                onClick = { completedFilter = CompletedMediaFilter.ALL }
                            )

                            SiloChip(
                                label = "Video",
                                badgeText = "$completedVideoCount",
                                selected = completedFilter == CompletedMediaFilter.VIDEO,
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_video),
                                        contentDescription = null,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                },
                                onClick = { completedFilter = CompletedMediaFilter.VIDEO }
                            )

                            SiloChip(
                                label = "Audio",
                                badgeText = "$completedAudioCount",
                                selected = completedFilter == CompletedMediaFilter.AUDIO,
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_music),
                                        contentDescription = null,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                },
                                onClick = { completedFilter = CompletedMediaFilter.AUDIO }
                            )
                        }

                        // Batch Selection Action Toolbar
                        AnimatedVisibility(
                            visible = isBatchMode,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = SiloShapes.Card,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = SiloSpacing.CardPaddingCompact,
                                            vertical = SiloSpacing.sm
                                        ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                                    ) {
                                        val allSelected = selectedBatchIds.size == filteredCompleted.size && filteredCompleted.isNotEmpty()
                                        SiloButton(
                                            text = if (allSelected) "Deselect All" else "Select All",
                                            onClick = {
                                                selectedBatchIds = if (allSelected) emptySet() else filteredCompleted.map { it.id }.toSet()
                                            },
                                            variant = SiloButtonVariant.Secondary,
                                            size = SiloButtonSize.ExtraSmall
                                        )

                                        Text(
                                            text = "${selectedBatchIds.size} selected",
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            color = SiloColors.TextPrimary
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                                    ) {
                                        SiloButton(
                                            text = "Delete",
                                            onClick = { showBatchDeleteDialog = true },
                                            variant = SiloButtonVariant.DangerSolid,
                                            size = SiloButtonSize.ExtraSmall,
                                            enabled = selectedBatchIds.isNotEmpty(),
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_mn_trash),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(SiloIconSize.Small)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredCompleted.isEmpty()) {
                    item {
                        EmptyState(
                            title = "No ${completedFilter.label.lowercase()} downloads",
                            message = "No completed items found for this category.",
                            iconContent = {
                                Icon(
                                    painter = painterResource(
                                        if (completedFilter == CompletedMediaFilter.AUDIO) R.drawable.ic_mn_music else R.drawable.ic_mn_video
                                    ),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.EmptyState)
                                )
                            }
                        )
                    }
                } else {
                    items(filteredCompleted, key = { it.id }) { download ->
                        CompletedDownloadCard(
                            download = download,
                            videosMap = videosMap,
                            onPlayDownload = onPlayDownload,
                            onVideoClick = onVideoClick,
                            onDeleteClick = { showDeleteDialogFor = it },
                            onCopyLink = copyDownloadLink,
                            hasExtractedAudio = sortedDownloads.any {
                                it.videoId == download.videoId && it.format == "audio_extracted"
                            },
                            viewModel = viewModel,
                            isBatchMode = isBatchMode,
                            isSelected = selectedBatchIds.contains(download.id),
                            onToggleSelect = { id ->
                                selectedBatchIds = if (selectedBatchIds.contains(id)) {
                                    selectedBatchIds - id
                                } else {
                                    selectedBatchIds + id
                                }
                            },
                            playingVideoId = playingVideoId,
                            playingUri = playingUri,
                            isPlaying = isPlaying,
                            defaultResolution = defaultResolution,
                            fullTitles = fullTitles
                        )
                    }
                }
            }

            if (downloads?.isNotEmpty() == true) {
                item {
                    EndOfListIndicator()
                }
            }
        }
    }
        }

        SiloSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = SiloSpacing.lg)
        )
    }

    // -------------------------------------------------------------------------
    // Dialogs & Sheets
    // -------------------------------------------------------------------------

    // Sort Bottom Sheet
    if (showSortBottomSheet) {
        val currentCategory = getSortCategory(sortMode)
        val isAsc = isSortAscending(sortMode)

        SiloSortBottomSheet(
            onDismissRequest = { showSortBottomSheet = false },
            selectedSortBy = if (currentCategory == DownloadSortCategory.DATE) "DATE_ADDED" else currentCategory.name,
            isAscending = isAsc,
            options = SiloSortOption.DefaultDownloadOptions,
            fullTitles = fullTitles,
            onFullTitlesChange = { fullTitles = it },
            onSortSelected = { newCat, newAsc ->
                val mappedCat = if (newCat == "DATE_ADDED") "DATE" else newCat
                val dir = if (newAsc) "ASC" else "DESC"
                val newMode = "${mappedCat}_$dir"
                viewModel.clearCustomOrder()
                coroutineScope.launch {
                    prefs.setSortMode(newMode)
                }
            }
        )
    }

    // Max Concurrent Downloads Dialog
    if (showMaxConcurrentDialog) {
        AlertDialog(
            onDismissRequest = { showMaxConcurrentDialog = false },
            containerColor = SiloColors.Raised,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_sliders),
                        contentDescription = null,
                        tint = SiloColors.Accent,
                        modifier = Modifier.size(SiloIconSize.Action)
                    )
                    Text(
                        text = "Max Concurrent Downloads",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                ) {
                    Text(
                        text = "Select maximum number of downloads running simultaneously:",
                        style = MaterialTheme.typography.bodySmall,
                        color = SiloColors.TextSecondary
                    )
                    Spacer(Modifier.height(SiloSpacing.xs))
                    (1..5).forEach { count ->
                        val isSelected = uiState.maxConcurrent == count
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SiloShapes.Card)
                                .clickable {
                                    viewModel.setMaxConcurrent(count)
                                    showMaxConcurrentDialog = false
                                },
                            shape = SiloShapes.Card,
                            color = if (isSelected) SiloColors.AccentDeep else SiloColors.Card,
                            border = if (isSelected) null else BorderStroke(SiloSizes.Hairline, SiloColors.Border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = SiloSpacing.CardPadding,
                                        vertical = SiloSpacing.md
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$count concurrent download${if (count > 1) "s" else ""}",
                                    style = MaterialTheme.typography.bodyMedium.tabular().copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) SiloColors.TextPrimary else SiloColors.TextSecondary
                                    )
                                )
                                if (isSelected) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_check),
                                        contentDescription = "Selected",
                                        tint = SiloColors.Accent,
                                        modifier = Modifier.size(SiloIconSize.Default)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                SiloButton(
                    text = "Close",
                    onClick = { showMaxConcurrentDialog = false },
                    variant = SiloButtonVariant.Ghost,
                    size = SiloButtonSize.Small
                )
            }
        )
    }

    // Delete Single Download Dialog
    if (showDeleteDialogFor != null) {
        val download = showDeleteDialogFor!!
        val isActive = download.status == DownloadStatus.DOWNLOADING || download.status == DownloadStatus.QUEUED
        val effectiveQuality = download.quality.ifEmpty { resolveDownloadResolution(null, defaultResolution) }
        val displayTitle = download.title.ifEmpty { effectiveQuality }

        AlertDialog(
            onDismissRequest = { showDeleteDialogFor = null },
            containerColor = SiloColors.Raised,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = {
                Text(
                    text = if (isActive) "Cancel Download" else "Delete Download",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            text = {
                Text(
                    text = if (isActive) {
                        "Are you sure you want to cancel downloading \"$displayTitle\"?"
                    } else {
                        "Choose how you want to delete \"$displayTitle\"."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SiloColors.TextSecondary
                )
            },
            confirmButton = {
                if (isActive) {
                    SiloButton(
                        text = "Cancel Download",
                        onClick = {
                            viewModel.cancelDownload(download.id)
                            showDeleteDialogFor = null
                        },
                        variant = SiloButtonVariant.DangerSolid,
                        size = SiloButtonSize.Small
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SiloButton(
                            text = "List Only",
                            onClick = {
                                viewModel.deleteDownload(download, deleteFile = false)
                                showDeleteDialogFor = null
                            },
                            variant = SiloButtonVariant.Secondary,
                            size = SiloButtonSize.Small
                        )
                        SiloButton(
                            text = "Delete File & List",
                            onClick = {
                                viewModel.deleteDownload(download, deleteFile = true)
                                showDeleteDialogFor = null
                            },
                            variant = SiloButtonVariant.DangerSolid,
                            size = SiloButtonSize.Small
                        )
                    }
                }
            },
            dismissButton = {
                SiloButton(
                    text = "Keep",
                    onClick = { showDeleteDialogFor = null },
                    variant = SiloButtonVariant.Ghost,
                    size = SiloButtonSize.Small
                )
            }
        )
    }

    // Batch Delete Confirmation Dialog
    if (showBatchDeleteDialog) {
        val count = selectedBatchIds.size
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            containerColor = SiloColors.Raised,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = {
                Text(
                    text = "Delete $count Download${if (count > 1) "s" else ""}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            text = {
                Text(
                    text = "Choose whether to remove the selected entries from the list only, or also delete the downloaded files from storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SiloColors.TextSecondary
                )
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SiloButton(
                        text = "List Only",
                        onClick = {
                            val targets = completedDownloads.filter { it.id in selectedBatchIds }
                            targets.forEach { dl -> viewModel.deleteDownload(dl, deleteFile = false) }
                            selectedBatchIds = emptySet()
                            isBatchMode = false
                            showBatchDeleteDialog = false
                        },
                        variant = SiloButtonVariant.Secondary,
                        size = SiloButtonSize.Small
                    )
                    SiloButton(
                        text = "Delete Files & List",
                        onClick = {
                            val targets = completedDownloads.filter { it.id in selectedBatchIds }
                            targets.forEach { dl -> viewModel.deleteDownload(dl, deleteFile = true) }
                            selectedBatchIds = emptySet()
                            isBatchMode = false
                            showBatchDeleteDialog = false
                        },
                        variant = SiloButtonVariant.DangerSolid,
                        size = SiloButtonSize.Small
                    )
                }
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

    // Restart Confirmation Dialog
    if (showRestartDialogFor != null) {
        val download = showRestartDialogFor!!
        val effectiveQuality = download.quality.ifEmpty { resolveDownloadResolution(null, defaultResolution) }
        val displayTitle = download.title.ifEmpty { effectiveQuality }
        AlertDialog(
            onDismissRequest = { showRestartDialogFor = null },
            containerColor = SiloColors.Raised,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = {
                Text(
                    text = "Restart Download",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to restart downloading \"$displayTitle\"? This will start downloading from scratch.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SiloColors.TextSecondary
                )
            },
            confirmButton = {
                SiloButton(
                    text = "Restart",
                    onClick = {
                        viewModel.retryDownload(download)
                        showRestartDialogFor = null
                    },
                    variant = SiloButtonVariant.Primary,
                    size = SiloButtonSize.Small
                )
            },
            dismissButton = {
                SiloButton(
                    text = "Cancel",
                    onClick = { showRestartDialogFor = null },
                    variant = SiloButtonVariant.Ghost,
                    size = SiloButtonSize.Small
                )
            }
        )
    }
}

// -----------------------------------------------------------------------------
// Component: Bulk Download Preparation Progress Card
// -----------------------------------------------------------------------------

@Composable
private fun BulkPrepProgressCard(
    job: BulkDownloadJobEntity,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPending = job.status == BulkDownloadJobStatus.PENDING
    val total = job.totalVideos.coerceAtLeast(0)
    val processed = job.processedVideos.coerceIn(0, total.coerceAtLeast(job.processedVideos))
    val progress = if (total > 0) (processed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val statusLabel = if (isPending) {
        "Queued · ${job.quality}"
    } else {
        "Preparing · ${job.quality}"
    }
    val currentTitleText = job.currentTitle.ifBlank {
        if (isPending) "Waiting for previous batch…" else "Fetching video metadata…"
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = SiloShapes.Card
    ) {
        Column(
            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                ) {
                    Box(
                        modifier = Modifier
                            .size(SiloSizes.RowCompact)
                            .clip(CircleShape)
                            .background(SiloColors.Raised),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_download),
                            contentDescription = null,
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = job.sourceName.ifBlank { "Bulk Download" },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$statusLabel · $processed / $total",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = SiloColors.TextSecondary
                        )
                    }
                }

                Spacer(Modifier.width(SiloSpacing.InlineGap))

                SiloButton(
                    text = "Cancel",
                    onClick = onCancel,
                    variant = SiloButtonVariant.Danger,
                    size = SiloButtonSize.ExtraSmall
                )
            }

            DownloadProgressBar(
                progress = progress,
                stage = if (isPending) DownloadProgressStage.QUEUED else DownloadProgressStage.VIDEO,
                statusText = currentTitleText,
                isIndeterminate = isPending || total <= 0,
                percentage = if (total > 0) (progress * 100).toInt() else null
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Component: Download Stats Card
// -----------------------------------------------------------------------------

@Composable
private fun DownloadStatsCard(
    downloads: List<DownloadEntity>,
    modifier: Modifier = Modifier
) {
    val totalCount = downloads.size
    val totalBytes = remember(downloads) { downloads.sumOf { it.fileSizeBytes } }
    val completedBytes = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED && it.errorMessage != "file_missing" }
            .sumOf { it.fileSizeBytes }
    }
    val downloadingCount = remember(downloads) { downloads.count { it.status == DownloadStatus.DOWNLOADING } }
    val queuedCount = remember(downloads) { downloads.count { it.status == DownloadStatus.QUEUED } }
    val pausedCount = remember(downloads) { downloads.count { it.status == DownloadStatus.PAUSED } }
    val failedCount = remember(downloads) { downloads.count { it.status == DownloadStatus.FAILED || it.errorMessage == "file_missing" } }
    val completedCount = remember(downloads) { downloads.count { it.status == DownloadStatus.COMPLETED && it.errorMessage != "file_missing" } }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = SiloShapes.Card
    ) {
        Column(
            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
        ) {
            // Header Row: Chart icon + Title + Total size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                ) {
                    Box(
                        modifier = Modifier
                            .size(SiloSizes.RowCompact)
                            .clip(CircleShape)
                            .background(SiloColors.Raised),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_chart),
                            contentDescription = null,
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }
                    Text(
                        text = "Storage & Status",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = SiloColors.TextPrimary
                        )
                    )
                }

                Text(
                    text = "$totalCount items · ${formatBytes(totalBytes)}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = SiloColors.TextSecondary
                )
            }

            // Status Pills Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (downloadingCount > 0) {
                    StatusStatPill(
                        label = "Downloading",
                        count = downloadingCount,
                        backgroundColor = SiloColors.AccentDeep,
                        contentColor = SiloColors.TextPrimary
                    )
                }
                if (queuedCount > 0) {
                    StatusStatPill(
                        label = "Queued",
                        count = queuedCount,
                        backgroundColor = SiloColors.Raised,
                        contentColor = SiloColors.TextSecondary
                    )
                }
                if (pausedCount > 0) {
                    StatusStatPill(
                        label = "Paused",
                        count = pausedCount,
                        backgroundColor = SiloColors.Raised,
                        contentColor = SiloColors.TextSecondary
                    )
                }
                if (failedCount > 0) {
                    StatusStatPill(
                        label = "Failed",
                        count = failedCount,
                        backgroundColor = SiloColors.Destructive.copy(alpha = 0.2f),
                        contentColor = SiloColors.Destructive
                    )
                }
                if (completedCount > 0) {
                    StatusStatPill(
                        label = "Completed",
                        count = completedCount,
                        backgroundColor = SiloColors.Success.copy(alpha = 0.2f),
                        contentColor = SiloColors.Success
                    )
                }
            }

            // Completed storage usage footer
            if (totalBytes > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Completed Storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = SiloColors.TextSecondary
                    )
                    Text(
                        text = formatBytes(completedBytes),
                        style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                        color = SiloColors.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusStatPill(
    label: String,
    count: Int,
    backgroundColor: Color,
    contentColor: Color
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .padding(horizontal = SiloSpacing.sm, vertical = SiloSpacing.xxs)
    ) {
        Text(
            text = "$label · $count",
            style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
            color = contentColor
        )
    }
}

// -----------------------------------------------------------------------------
// Component: Active Download Card
// -----------------------------------------------------------------------------

@Composable
private fun ActiveDownloadCard(
    download: DownloadEntity,
    index: Int,
    totalCount: Int,
    onDragMove: (targetIndex: Int) -> Unit,
    videosMap: Map<String, VideoEntity>,
    onVideoClick: (String) -> Unit,
    onDeleteClick: (DownloadEntity) -> Unit,
    onRestartClick: (DownloadEntity) -> Unit,
    onCopyLink: (DownloadEntity) -> Unit = {},
    viewModel: DownloadsViewModel,
    defaultResolution: String = DownloadPreferences.DEFAULT_RESOLUTION,
    fullTitles: Boolean = LocalFullTitles.current
) {
    var isTitleExpanded by remember(fullTitles) { mutableStateOf(fullTitles) }
    var dragAccumulator by remember { mutableStateOf(0f) }
    val dragThresholdPx = 120f
    val videoEntity = videosMap[download.videoId]
    val durationSeconds = videoEntity?.durationSeconds ?: 0L
    val effectiveQuality = download.quality.ifEmpty { resolveDownloadResolution(null, defaultResolution) }
    val isAudio = download.format.contains("audio")

    val parsedInfo = remember(download) { parseDownloadProgress(download) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = SiloShapes.Card
    ) {
        Column(
            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
        ) {
            // Header Row: Drag Handle + Thumbnail + Title/Metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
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
                            onDragStopped = { dragAccumulator = 0f }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_grip),
                        contentDescription = "Reorder Drag Handle",
                        tint = SiloColors.TextSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }

                Spacer(Modifier.width(SiloSpacing.xs))

                // Clickable Content Area
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onVideoClick(download.videoId) },
                    verticalAlignment = Alignment.Top
                ) {
                    // 16:9 Thumbnail with Badges
                    Box(
                        modifier = Modifier
                            .size(112.dp, 64.dp)
                            .clip(SiloShapes.Control)
                            .background(SiloColors.Raised)
                    ) {
                        AsyncImage(
                            model = download.thumbnailUrl.orEmpty().ifBlank {
                                "https://i.ytimg.com/vi/${download.videoId}/hqdefault.jpg"
                            },
                            contentDescription = null,
                            placeholder = ColorPainter(SiloColors.ThumbnailPlaceholder),
                            error = ColorPainter(SiloColors.ThumbnailPlaceholder),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Format Badge top-left
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(SiloSpacing.xs)
                                .clip(SiloShapes.Keycap)
                                .background(SiloColors.GlassStrong)
                                .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                        ) {
                            Icon(
                                painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                                contentDescription = null,
                                tint = if (isAudio) SiloColors.ProgressAudio else SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                        }

                        // Status Icon Badge top-right
                        val statusIcon = when (download.status) {
                            DownloadStatus.DOWNLOADING -> R.drawable.ic_mn_download
                            DownloadStatus.PAUSED -> R.drawable.ic_mn_pause
                            DownloadStatus.FAILED -> R.drawable.ic_mn_warning
                            DownloadStatus.CANCELED -> R.drawable.ic_mn_close
                            else -> null
                        }
                        if (statusIcon != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(SiloSpacing.xs)
                                    .clip(CircleShape)
                                    .background(SiloColors.GlassStrong)
                                    .padding(SiloSpacing.xxs)
                            ) {
                                Icon(
                                    painter = painterResource(statusIcon),
                                    contentDescription = null,
                                    tint = when (download.status) {
                                        DownloadStatus.DOWNLOADING -> SiloColors.Accent
                                        DownloadStatus.FAILED -> SiloColors.Destructive
                                        else -> SiloColors.TextSecondary
                                    },
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        }

                        // Duration Badge bottom-right
                        if (durationSeconds > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(SiloSpacing.xs)
                                    .clip(SiloShapes.Keycap)
                                    .background(SiloColors.PlayerSurface.copy(alpha = 0.75f))
                                    .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                            ) {
                                Text(
                                    text = UiUtils.formatDuration(durationSeconds),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = SiloColors.TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(SiloSpacing.md))

                    // Title & Quality Information
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                    ) {
                        Text(
                            text = download.title.ifEmpty { effectiveQuality },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextPrimary
                            ),
                            maxLines = if (isTitleExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { isTitleExpanded = !isTitleExpanded }
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                        ) {
                            Surface(
                                shape = SiloShapes.Keycap,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
                            ) {
                                Text(
                                    text = effectiveQuality,
                                    style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.Accent,
                                    modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                                )
                            }

                            if (download.errorMessage == "file_missing") {
                                Text(
                                    text = "Source missing",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = SiloColors.Destructive
                                )
                            }
                        }
                    }
                }

                SiloIconButton(
                    onClick = { onCopyLink(download) },
                    size = SiloIconButtonSize.Small,
                    tint = SiloColors.TextSecondary,
                    contentDescription = "Copy link"
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_copy),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }
            }

            // Progress Bar & Metadata Row
            DownloadProgressBar(
                progress = download.progress,
                stage = parsedInfo.stage,
                videoProgress = parsedInfo.videoProgress,
                audioProgress = parsedInfo.audioProgress,
                statusText = parsedInfo.statusText,
                percentage = parsedInfo.percentage,
                downloadSpeed = parsedInfo.speedText,
                eta = parsedInfo.etaText,
                elapsed = parsedInfo.elapsedText,
                isIndeterminate = (download.errorMessage == "merging"),
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                thickness = SiloSizes.Hairline,
                color = SiloColors.Border
            )

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (download.status) {
                    DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                        SiloButton(
                            text = "Pause",
                            onClick = { viewModel.pauseDownload(download.id) },
                            variant = SiloButtonVariant.Secondary,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_pause),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        SiloButton(
                            text = "Cancel",
                            onClick = { onDeleteClick(download) },
                            variant = SiloButtonVariant.Danger,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_close),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                    }

                    DownloadStatus.PAUSED -> {
                        SiloButton(
                            text = "Resume",
                            onClick = { viewModel.resumeDownload(download.id) },
                            variant = SiloButtonVariant.Primary,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_play),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        SiloButton(
                            text = "Restart",
                            onClick = { onRestartClick(download) },
                            variant = SiloButtonVariant.Secondary,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_refresh),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        SiloButton(
                            text = "Delete",
                            onClick = { onDeleteClick(download) },
                            variant = SiloButtonVariant.Danger,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_trash),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                    }

                    DownloadStatus.FAILED -> {
                        SiloButton(
                            text = "Retry",
                            onClick = { onRestartClick(download) },
                            variant = SiloButtonVariant.Primary,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_refresh),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        SiloButton(
                            text = "Delete",
                            onClick = { onDeleteClick(download) },
                            variant = SiloButtonVariant.Danger,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_trash),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                    }

                    DownloadStatus.CANCELED -> {
                        SiloButton(
                            text = "Restart",
                            onClick = { onRestartClick(download) },
                            variant = SiloButtonVariant.Primary,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_refresh),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        SiloButton(
                            text = "Delete",
                            onClick = { onDeleteClick(download) },
                            variant = SiloButtonVariant.Danger,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_trash),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                    }

                    DownloadStatus.COMPLETED -> {
                        if (download.errorMessage == "file_missing") {
                            SiloButton(
                                text = "Redownload",
                                onClick = { onRestartClick(download) },
                                variant = SiloButtonVariant.Primary,
                                size = SiloButtonSize.Small,
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_refresh),
                                        contentDescription = null,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                }
                            )
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                            SiloButton(
                                text = "Delete",
                                onClick = { onDeleteClick(download) },
                                variant = SiloButtonVariant.Danger,
                                size = SiloButtonSize.Small,
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_trash),
                                        contentDescription = null,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Component: Completed Download Card
// -----------------------------------------------------------------------------

@Composable
private fun CompletedDownloadCard(
    download: DownloadEntity,
    videosMap: Map<String, VideoEntity>,
    onPlayDownload: (DownloadEntity) -> Unit,
    onVideoClick: (String) -> Unit,
    onDeleteClick: (DownloadEntity) -> Unit,
    onCopyLink: (DownloadEntity) -> Unit = {},
    hasExtractedAudio: Boolean,
    viewModel: DownloadsViewModel,
    isBatchMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: (Long) -> Unit,
    playingVideoId: String?,
    playingUri: String?,
    isPlaying: Boolean,
    defaultResolution: String = DownloadPreferences.DEFAULT_RESOLUTION,
    fullTitles: Boolean = LocalFullTitles.current
) {
    var isTitleExpanded by remember(fullTitles) { mutableStateOf(fullTitles) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackHistory by viewModel.playbackHistory.collectAsStateWithLifecycle()

    val videoEntity = videosMap[download.videoId]
    val durationSeconds = videoEntity?.durationSeconds ?: 0L

    val history = playbackHistory.find { it.videoId == download.videoId }
    val positionMillis = history?.positionMillis ?: 0L
    val progressFraction = if (durationSeconds > 0 && positionMillis > 0) {
        ((positionMillis.toFloat() / 1000f) / durationSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val effectiveQuality = download.quality.ifEmpty { resolveDownloadResolution(null, defaultResolution) }
    val isAudio = download.format.contains("audio")

    val isCurrentPlaying = playingVideoId == download.videoId &&
        (playingUri == null || download.filePath.isEmpty() ||
            playingUri == Uri.fromFile(File(download.filePath)).toString())
    val showPause = isCurrentPlaying && isPlaying

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (isBatchMode) {
            { onToggleSelect(download.id) }
        } else null,
        shape = SiloShapes.Card
    ) {
        Column(
            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
        ) {
            // Upper Content Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Batch Checkbox
                if (isBatchMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .size(SiloSizes.IconBox)
                            .clip(SiloShapes.Keycap)
                            .background(if (isSelected) SiloColors.Accent else SiloColors.Raised)
                            .border(
                                SiloSizes.Hairline,
                                if (isSelected) SiloColors.Accent else SiloColors.Border,
                                SiloShapes.Keycap
                            )
                            .clickable { onToggleSelect(download.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_check),
                                contentDescription = "Selected",
                                tint = SiloColors.OnAccent,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                        }
                    }
                    Spacer(Modifier.width(SiloSpacing.md))
                }

                // Clickable Content Area
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !isBatchMode) { onVideoClick(download.videoId) },
                    verticalAlignment = Alignment.Top
                ) {
                    // 16:9 Thumbnail with Badges
                    Box(
                        modifier = Modifier
                            .size(112.dp, 64.dp)
                            .clip(SiloShapes.Control)
                            .background(SiloColors.Raised)
                    ) {
                        AsyncImage(
                            model = download.thumbnailUrl.orEmpty().ifBlank {
                                "https://i.ytimg.com/vi/${download.videoId}/hqdefault.jpg"
                            },
                            contentDescription = null,
                            placeholder = ColorPainter(SiloColors.ThumbnailPlaceholder),
                            error = ColorPainter(SiloColors.ThumbnailPlaceholder),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Format Badge top-left
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(SiloSpacing.xs)
                                .clip(SiloShapes.Keycap)
                                .background(SiloColors.GlassStrong)
                                .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                        ) {
                            Icon(
                                painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                                contentDescription = null,
                                tint = if (isAudio) SiloColors.ProgressAudio else SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                        }

                        // Completed Checkmark Badge top-right
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(SiloSpacing.xs)
                                .clip(CircleShape)
                                .background(SiloColors.GlassStrong)
                                .padding(SiloSpacing.xxs)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_check_circle),
                                contentDescription = "Completed",
                                tint = SiloColors.Success,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                        }

                        // Duration Badge bottom-right
                        if (durationSeconds > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(SiloSpacing.xs)
                                    .clip(SiloShapes.Keycap)
                                    .background(SiloColors.PlayerSurface.copy(alpha = 0.75f))
                                    .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                            ) {
                                Text(
                                    text = UiUtils.formatDuration(durationSeconds),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = SiloColors.TextPrimary
                                )
                            }
                        }

                        // Watch Progress Bar
                        if (durationSeconds > 0 && positionMillis > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(SiloSpacing.xxs)
                                    .align(Alignment.BottomCenter)
                                    .background(SiloColors.ProgressTrack)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressFraction)
                                        .height(SiloSpacing.xxs)
                                        .background(SiloColors.YouTubeRed)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(SiloSpacing.md))

                    // Title & Metadata
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                    ) {
                        Text(
                            text = download.title.ifEmpty { effectiveQuality },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextPrimary
                            ),
                            maxLines = if (isTitleExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { isTitleExpanded = !isTitleExpanded }
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                        ) {
                            Surface(
                                shape = SiloShapes.Keycap,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
                            ) {
                                Text(
                                    text = effectiveQuality,
                                    style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.Accent,
                                    modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                                )
                            }

                            if (download.fileSizeBytes > 0L) {
                                Text(
                                    text = formatBytes(download.fileSizeBytes),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = SiloColors.TextSecondary
                                )
                            }
                        }

                        if (positionMillis > 0) {
                            Text(
                                text = "Left off at ${UiUtils.formatDuration(positionMillis / 1000L)}",
                                style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.Medium),
                                color = SiloColors.Accent
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                thickness = SiloSizes.Hairline,
                color = SiloColors.Border
            )

            // Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Play / Pause Action Button
                if (download.filePath.isNotEmpty()) {
                    SiloButton(
                        text = if (showPause) "Pause" else "Play",
                        onClick = {
                            if (isCurrentPlaying) {
                                viewModel.togglePlayPause()
                            } else {
                                onPlayDownload(download)
                            }
                        },
                        variant = SiloButtonVariant.Primary,
                        size = SiloButtonSize.Small,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(
                                    if (showPause) R.drawable.ic_mn_pause else R.drawable.ic_mn_play
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                        }
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Extract Audio Button (for video files without extracted audio)
                    if (!isAudio && !hasExtractedAudio) {
                        val isExtracting = uiState.extractingVideoId == download.videoId
                        SiloButton(
                            text = "Extract Audio",
                            onClick = { viewModel.extractAudio(download) },
                            enabled = !isExtracting,
                            variant = SiloButtonVariant.Secondary,
                            size = SiloButtonSize.Small,
                            leadingIcon = {
                                if (isExtracting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(SiloSpacing.md),
                                        strokeWidth = SiloSpacing.xxs,
                                        color = SiloColors.Accent
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_music),
                                        contentDescription = null,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                }
                            }
                        )
                    }

                    // Copy Link Button
                    SiloIconButton(
                        onClick = { onCopyLink(download) },
                        size = SiloIconButtonSize.Small,
                        tint = SiloColors.TextSecondary,
                        contentDescription = "Copy link"
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_copy),
                            contentDescription = null,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }

                    // Delete Button
                    SiloIconButton(
                        onClick = { onDeleteClick(download) },
                        size = SiloIconButtonSize.Small,
                        tint = SiloColors.Destructive,
                        contentDescription = "Delete"
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_trash),
                            contentDescription = null,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }
                }
            }
        }
    }
}
