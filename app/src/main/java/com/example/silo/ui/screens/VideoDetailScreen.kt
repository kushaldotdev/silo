package com.example.silo.ui.screens

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import coil.compose.SubcomposeAsyncImage
import com.example.silo.R
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.model.ExtractedVideoInfo
import com.example.silo.data.model.StreamSource
import com.example.silo.ui.components.EndOfListIndicator
import com.example.silo.ui.components.SiloButton
import com.example.silo.ui.components.SiloButtonSize
import com.example.silo.ui.components.SiloButtonVariant
import com.example.silo.ui.components.SiloSnackbarHost
import com.example.silo.ui.components.SiloTopAppBar
import com.example.silo.ui.components.WatchCountDialog
import com.example.silo.ui.components.YoutubeSubscribeButton
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloMotion
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailScreen(
    videoInfo: ExtractedVideoInfo,
    localVideo: VideoEntity? = null,
    downloads: List<DownloadEntity> = emptyList(),
    onPlay: (StreamSource) -> Unit,
    onPlayDownload: (DownloadEntity) -> Unit = {},
    onDeleteDownload: (DownloadEntity, Boolean) -> Unit = { _, _ -> },
    onDownload: (StreamSource) -> Unit,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    isFavorite: Boolean = false,
    onSubscribe: () -> Unit = {},
    isSubscribed: Boolean = false,
    videoHistory: com.example.silo.data.local.entity.HistoryEntity? = null,
    watchSessions: List<com.example.silo.data.local.entity.WatchSessionEntity> = emptyList(),
    isFetchingOnline: Boolean = false,
    onRefresh: () -> Unit = {},
    onResetWatchPosition: () -> Unit = {},
    onMarkWatched: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showWatchCountDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDeleteDownloadDialogFor by remember { mutableStateOf<DownloadEntity?>(null) }
    val completedDownloads = remember(downloads) { downloads.filter { it.status == DownloadStatus.COMPLETED } }
    var downloadedLimit by remember { mutableStateOf(10) }
    var watchSessionsLimit by remember { mutableStateOf(10) }
    var streamsLimit by remember { mutableStateOf(10) }

    val videoStreams = remember(videoInfo.streamSources) {
        videoInfo.streamSources.filter { it.format == "video" || it.format == "video_only" }
    }
    val audioStreams = remember(videoInfo.streamSources) {
        videoInfo.streamSources.filter { it.format == "audio" }
    }

    val groupedVideos = remember(videoStreams) { videoStreams.groupBy { it.quality } }
    val sortedResolutions = remember(groupedVideos) {
        groupedVideos.keys.sortedByDescending {
            it.replace("p", "").toIntOrNull() ?: 0
        }
    }

    val bestAudioStream = remember(audioStreams) {
        audioStreams.maxByOrNull {
            it.quality.replace("kbps", "").toIntOrNull() ?: 0
        }
    }

    val isAudio = remember(localVideo, videoStreams, audioStreams) {
        localVideo?.mediaType?.equals("AUDIO", ignoreCase = true) == true || (videoStreams.isEmpty() && audioStreams.isNotEmpty())
    }

    Scaffold(
        snackbarHost = { SiloSnackbarHost(snackbarHostState) },
        containerColor = SiloColors.Background,
        contentColor = SiloColors.TextPrimary,
        topBar = {
            Column {
                SiloTopAppBar(
                    title = "Details",
                    onNavigateBack = onBack,
                    actions = {
                        IconToggleButton(
                            checked = isFavorite,
                            onCheckedChange = {
                                onToggleFavorite()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(if (isFavorite) "Removed from favorites" else "Added to favorites")
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(if (isFavorite) R.drawable.ic_mn_heart_filled else R.drawable.ic_mn_heart),
                                contentDescription = "Favorite",
                                tint = if (isFavorite) SiloColors.Accent else SiloColors.TextSecondary
                            )
                        }
                    }
                )
                if (isFetchingOnline) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = SiloColors.Accent,
                        trackColor = SiloColors.Raised
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PullToRefreshBox(
                isRefreshing = isFetchingOnline,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = SiloSpacing.ScreenHorizontal)
                        .animateContentSize(
                            animationSpec = tween(
                                durationMillis = SiloMotion.DurationMedium,
                                easing = SiloMotion.EaseOut
                            )
                        ),
                    contentPadding = PaddingValues(
                        top = SiloSpacing.ScreenVertical,
                        bottom = SiloSpacing.ListBottomClearance
                    )
                ) {
                    // Media Stage (16:9 Thumbnail Hero)
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(SiloShapes.Card)
                                .background(SiloColors.PlayerSurface)
                        ) {
                            SubcomposeAsyncImage(
                                model = videoInfo.thumbnailUrl,
                                contentDescription = videoInfo.title,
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
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                            // Media type badge (ic_mn_video / ic_mn_music) at Top-Start
                            Surface(
                                color = if (isAudio) SiloColors.AccentDeep.copy(alpha = 0.85f) else SiloColors.PlayerSurface.copy(alpha = 0.7f),
                                contentColor = SiloColors.TextPrimary,
                                shape = SiloShapes.Keycap,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(SiloSpacing.ItemGap)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                ) {
                                    Icon(
                                        painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                                        contentDescription = if (isAudio) "Audio" else "Video",
                                        tint = SiloColors.TextPrimary,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                }
                            }

                            // Personal Watch Count badge at Top-End
                            val localWatches = localVideo?.watchCount ?: 0
                            if (localWatches > 0) {
                                Surface(
                                    color = SiloColors.PlayerSurface.copy(alpha = 0.7f),
                                    contentColor = SiloColors.TextPrimary,
                                    shape = SiloShapes.Keycap,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(SiloSpacing.ItemGap)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs),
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
                                            text = "$localWatches",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = SiloColors.TextPrimary
                                            ).tabular()
                                        )
                                    }
                                }
                            }

                            // Play overlay button in center
                            IconButton(
                                onClick = {
                                    val completedVideoDownloads = downloads.filter { it.status == DownloadStatus.COMPLETED && it.format != "audio" && it.format != "audio_extracted" }
                                    if (completedVideoDownloads.isNotEmpty()) {
                                        val highestDownloaded = completedVideoDownloads.maxByOrNull { download ->
                                            download.quality.substringBefore("p").toIntOrNull() ?: 0
                                        }
                                        if (highestDownloaded != null) {
                                            onPlayDownload(highestDownloaded)
                                            return@IconButton
                                        }
                                    }
                                    val completedAudioDownloads = downloads.filter { it.status == DownloadStatus.COMPLETED && (it.format == "audio" || it.format == "audio_extracted") }
                                    if (isAudio && completedAudioDownloads.isNotEmpty()) {
                                        onPlayDownload(completedAudioDownloads.first())
                                        return@IconButton
                                    }
                                    val vStreams = videoInfo.streamSources.filter { it.format == "video" || it.format == "video_only" }
                                    val targetStream = vStreams.find { it.format == "video" && it.quality.startsWith("360p") }
                                        ?: vStreams.find { it.format == "video" }
                                        ?: vStreams.maxByOrNull { it.quality.substringBefore("p").toIntOrNull() ?: 0 }
                                        ?: bestAudioStream
                                        ?: videoInfo.streamSources.firstOrNull()
                                    if (targetStream != null) {
                                        onPlay(targetStream)
                                    } else {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("No playable streams available")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(SiloSizes.TopBarHeight)
                                    .background(SiloColors.PlayerSurface.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_play),
                                    contentDescription = "Play Video",
                                    tint = SiloColors.TextPrimary,
                                    modifier = Modifier.size(SiloSizes.RowDefault)
                                )
                            }

                            // Playback progress (watched position at Bottom-Start)
                            val positionMillis = videoHistory?.positionMillis ?: 0L
                            if (positionMillis > 0) {
                                val watchedSeconds = positionMillis / 1000L
                                Surface(
                                    color = SiloColors.PlayerSurface.copy(alpha = 0.7f),
                                    contentColor = SiloColors.TextPrimary,
                                    shape = SiloShapes.Keycap,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(SiloSpacing.ItemGap)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_history),
                                            contentDescription = null,
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Small)
                                        )
                                        Text(
                                            text = UiUtils.formatDuration(watchedSeconds),
                                            color = SiloColors.TextPrimary,
                                            style = MaterialTheme.typography.labelSmall.tabular()
                                        )
                                    }
                                }
                            }

                            // Duration at Bottom-End
                            if (videoInfo.durationSeconds > 0) {
                                Surface(
                                    color = SiloColors.PlayerSurface.copy(alpha = 0.7f),
                                    contentColor = SiloColors.TextPrimary,
                                    shape = SiloShapes.Keycap,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(SiloSpacing.ItemGap)
                                ) {
                                    Text(
                                        text = UiUtils.formatDuration(videoInfo.durationSeconds),
                                        color = SiloColors.TextPrimary,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        modifier = Modifier.padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs)
                                    )
                                }
                            }

                            // Red progress strip at the absolute bottom
                            if (videoInfo.durationSeconds > 0 && positionMillis > 0) {
                                val progress = (positionMillis.toFloat() / 1000f) / videoInfo.durationSeconds.toFloat()
                                val coercedProgress = progress.coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .align(Alignment.BottomCenter)
                                        .background(SiloColors.ProgressTrack)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(coercedProgress)
                                            .height(3.dp)
                                            .background(SiloColors.YouTubeRed)
                                    )
                                }
                            }
                        }
                    }

                    // Title & Media Type Badge / Resolution Pill
                    item {
                        Spacer(Modifier.height(SiloSpacing.md))
                        Text(
                            text = videoInfo.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(SiloSpacing.ItemGap))

                        // Media Type Badge & Resolution Pill Row
                        val topResolution = if (isAudio) "Audio" else (sortedResolutions.firstOrNull() ?: if (videoInfo.durationSeconds > 0) "HD" else "Auto")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                        ) {
                            // Media Type Pill
                            Surface(
                                color = if (isAudio) SiloColors.AccentDeep.copy(alpha = 0.25f) else SiloColors.Raised,
                                shape = SiloShapes.Chip,
                                border = BorderStroke(SiloSizes.Hairline, if (isAudio) SiloColors.AccentDeep else SiloColors.Border),
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(horizontal = SiloSpacing.ItemGap, vertical = SiloSpacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                ) {
                                    Icon(
                                        painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                                        contentDescription = null,
                                        tint = SiloColors.Accent,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                    Text(
                                        text = if (isAudio) "Audio" else "Video",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.TextPrimary
                                    )
                                }
                            }

                            // Resolution Pill
                            Surface(
                                color = SiloColors.Raised,
                                shape = SiloShapes.Chip,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxHeight(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = topResolution,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                        color = SiloColors.Accent,
                                        modifier = Modifier.padding(horizontal = SiloSpacing.ItemGap, vertical = SiloSpacing.xs)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(SiloSpacing.md))
                    }

                    // Channel Info Section
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = videoInfo.channelName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = SiloColors.TextSecondary
                                ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            YoutubeSubscribeButton(
                                isSubscribed = isSubscribed,
                                onClick = {
                                    onSubscribe()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (isSubscribed) "Unsubscribed from ${videoInfo.channelName}"
                                            else "Subscribed to ${videoInfo.channelName}"
                                        )
                                    }
                                }
                            )
                        }
                    }

                    // Released and Metadata
                    item {
                        val formattedReleaseDate = UiUtils.formatAbsoluteReleaseDate(videoInfo.uploadDate)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SiloSpacing.xs)
                        ) {
                            if (!formattedReleaseDate.isNullOrEmpty()) {
                                Text(
                                    text = "Released: $formattedReleaseDate",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = SiloColors.TextSecondary
                                )
                                Spacer(Modifier.height(SiloSpacing.xs))
                            }
                            val publicViews = videoInfo.viewCount
                            val formattedViews = if (publicViews > 0) {
                                java.text.NumberFormat.getInstance(java.util.Locale.forLanguageTag("en-IN")).format(publicViews) + " views"
                            } else {
                                "—"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_eye),
                                    contentDescription = "Public views",
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                                Text(
                                    text = "Public views: $formattedViews",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = SiloColors.TextSecondary
                                )
                            }
                        }
                    }

                    // Downloaded Versions List (Card with size, bitrate, Play, Delete)
                    if (completedDownloads.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = SiloColors.Card
                                ),
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                shape = SiloShapes.Card
                            ) {
                                Column(modifier = Modifier.padding(SiloSpacing.CardPaddingCompact)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_check_circle),
                                            contentDescription = null,
                                            tint = SiloColors.Success,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Text(
                                            text = "Downloaded versions (${completedDownloads.size})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                            color = SiloColors.Success
                                        )
                                    }

                                    Spacer(Modifier.height(SiloSpacing.ItemGap))

                                    completedDownloads.take(downloadedLimit).forEachIndexed { index, cdl ->
                                        if (index > 0) {
                                            HorizontalDivider(
                                                color = SiloColors.Border.copy(alpha = 0.5f),
                                                modifier = Modifier.padding(vertical = SiloSpacing.ItemGap)
                                            )
                                        }
                                        val isAudioDl = cdl.format == "audio" || cdl.format == "audio_extracted"
                                        val qLabel = if (isAudioDl) "Audio · ${cdl.quality}" else cdl.quality
                                        val fileSizeStr = Formatter.formatShortFileSize(context, cdl.fileSizeBytes)
                                        val bitrateStr = when {
                                            cdl.quality.contains("kbps", ignoreCase = true) -> cdl.quality.substringAfter("·").trim()
                                            videoInfo.durationSeconds > 0 && cdl.fileSizeBytes > 0 -> {
                                                val bps = (cdl.fileSizeBytes * 8L) / videoInfo.durationSeconds
                                                if (bps >= 1_000_000) "%.1f Mbps".format(bps / 1_000_000f) else "${bps / 1000} kbps"
                                            }
                                            else -> null
                                        }
                                        val downloadDate = if (cdl.downloadedAt > 0) cdl.downloadedAt else (localVideo?.downloadedAt ?: 0L)
                                        val dateStr = if (downloadDate > 0) UiUtils.formatAbsoluteDate(downloadDate) else null

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(SiloSizes.RowDefault)
                                                        .background(SiloColors.Raised, SiloShapes.Chip),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(if (isAudioDl) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                                                        contentDescription = null,
                                                        tint = SiloColors.Accent,
                                                        modifier = Modifier.size(SiloIconSize.Default)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = qLabel,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                                        color = SiloColors.TextPrimary
                                                    )
                                                    val metaParts = listOfNotNull(
                                                        fileSizeStr,
                                                        bitrateStr,
                                                        dateStr
                                                    )
                                                    Text(
                                                        text = metaParts.joinToString(" • "),
                                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                                        color = SiloColors.TextSecondary
                                                    )
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                            ) {
                                                IconButton(
                                                    onClick = { onPlayDownload(cdl) },
                                                    modifier = Modifier.size(SiloSizes.RowDefault)
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_mn_play),
                                                        contentDescription = "Play",
                                                        tint = SiloColors.Accent,
                                                        modifier = Modifier.size(SiloIconSize.Action)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        showDeleteDownloadDialogFor = cdl
                                                    },
                                                    modifier = Modifier.size(SiloSizes.RowDefault)
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_mn_trash),
                                                        contentDescription = "Delete",
                                                        tint = SiloColors.Destructive,
                                                        modifier = Modifier.size(SiloIconSize.Action)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (completedDownloads.size > downloadedLimit) {
                                        Spacer(Modifier.height(SiloSpacing.ItemGap))
                                        TextButton(
                                            onClick = { downloadedLimit += 10 },
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        ) {
                                            Text(
                                                "Show more (${completedDownloads.size - downloadedLimit} remaining)",
                                                color = SiloColors.Accent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Action Buttons (YouTube, Copy Link & Set Watched)
                    item {
                        Spacer(Modifier.height(SiloSpacing.GroupGap))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                        ) {
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(UiUtils.videoUrl(videoInfo.videoId)))
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Unable to open YouTube link")
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SiloColors.AccentDeep,
                                    contentColor = SiloColors.TextPrimary
                                ),
                                shape = SiloShapes.Control,
                                contentPadding = PaddingValues(horizontal = SiloSpacing.ItemGap, vertical = SiloSpacing.ItemGap),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_youtube),
                                        contentDescription = "YouTube Logo",
                                        tint = SiloColors.TextPrimary,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                    Spacer(Modifier.width(SiloSpacing.xs))
                                    Text(
                                        text = "YouTube",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val copied = UiUtils.copyLink(context, UiUtils.videoUrl(videoInfo.videoId))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (copied) "Link copied to clipboard" else "Failed to copy link"
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SiloColors.Raised,
                                    contentColor = SiloColors.TextPrimary
                                ),
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                shape = SiloShapes.Control,
                                contentPadding = PaddingValues(horizontal = SiloSpacing.ItemGap, vertical = SiloSpacing.ItemGap),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_copy),
                                        contentDescription = "Copy Link",
                                        tint = SiloColors.Accent,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                    Spacer(Modifier.width(SiloSpacing.xs))
                                    Text(
                                        text = "Copy Link",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    showWatchCountDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SiloColors.Raised,
                                    contentColor = SiloColors.TextPrimary
                                ),
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                shape = SiloShapes.Control,
                                contentPadding = PaddingValues(horizontal = SiloSpacing.ItemGap, vertical = SiloSpacing.ItemGap),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_eye),
                                        contentDescription = "Set as Watched",
                                        tint = SiloColors.Accent,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                    Spacer(Modifier.width(SiloSpacing.xs))
                                    Text(
                                        text = "Set Watched",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Collapsible Description Container
                    if (!videoInfo.description.isNullOrBlank()) {
                        item {
                            Spacer(Modifier.height(SiloSpacing.GroupGap))
                            var isDescriptionExpanded by remember { mutableStateOf(false) }
                            val textColor = SiloColors.TextSecondary.toArgb()
                            val linkColor = SiloColors.Accent.toArgb()
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = SiloColors.Card
                                ),
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                shape = SiloShapes.Card
                            ) {
                                Column(modifier = Modifier.padding(SiloSpacing.CardPadding)) {
                                    Text(
                                        text = "Description",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.TextPrimary
                                    )
                                    Spacer(Modifier.height(SiloSpacing.ItemGap))
                                    AndroidView(
                                        factory = { ctx ->
                                            TextView(ctx).apply {
                                                movementMethod = LinkMovementMethod.getInstance()
                                                ellipsize = android.text.TextUtils.TruncateAt.END
                                            }
                                        },
                                        update = { textView ->
                                            textView.setTextColor(textColor)
                                            textView.setLinkTextColor(linkColor)
                                            textView.textSize = 13.5f
                                            textView.maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 3
                                            textView.text = HtmlCompat.fromHtml(
                                                videoInfo.description ?: "",
                                                HtmlCompat.FROM_HTML_MODE_LEGACY
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(SiloSpacing.ItemGap))
                                    Row(
                                        modifier = Modifier
                                            .clickable { isDescriptionExpanded = !isDescriptionExpanded }
                                            .padding(vertical = SiloSpacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                                    ) {
                                        Text(
                                            text = if (isDescriptionExpanded) "Show less" else "Show more",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                            color = SiloColors.Accent
                                        )
                                        Icon(
                                            painter = painterResource(if (isDescriptionExpanded) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                            contentDescription = null,
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Small)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Your Statistics Card
                    if (videoHistory != null || watchSessions.isNotEmpty() || (localVideo?.watchCount ?: 0) > 0) {
                        item {
                            Spacer(Modifier.height(SiloSpacing.GroupGap))
                            Text(
                                text = "Your Statistics",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = SiloSpacing.ItemGap),
                                colors = CardDefaults.cardColors(
                                    containerColor = SiloColors.Card
                                ),
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                shape = SiloShapes.Card
                            ) {
                                Column(modifier = Modifier.padding(SiloSpacing.CardPadding)) {
                                    val totalTimeStr = formatWatchTime(videoHistory?.totalWatchTimeMillis ?: 0L)
                                    val dateFormat = java.text.SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", java.util.Locale.getDefault())

                                    // Watch Count Row (Personal)
                                    val currentWatchCount = localVideo?.watchCount ?: 0
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_eye),
                                            contentDescription = null,
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                                        Text(
                                            "Your watch count: ",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SiloColors.TextSecondary
                                        )
                                        Text(
                                            "$currentWatchCount ${if (currentWatchCount == 1) "view" else "views"}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                            color = SiloColors.TextPrimary
                                        )
                                    }
                                    Spacer(Modifier.height(SiloSpacing.ItemGap))

                                    // Last Watch Position Row
                                    if (videoHistory != null && videoHistory.positionMillis > 0) {
                                        val positionDuration = UiUtils.formatDuration(videoHistory.positionMillis / 1000L)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_history),
                                                contentDescription = null,
                                                tint = SiloColors.Accent,
                                                modifier = Modifier.size(SiloIconSize.Default)
                                            )
                                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                                            Text(
                                                "Last watch position: ",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SiloColors.TextSecondary
                                            )
                                            Text(
                                                text = positionDuration,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                                color = SiloColors.TextPrimary
                                            )
                                        }
                                        Spacer(Modifier.height(SiloSpacing.ItemGap))
                                    }

                                    // Total Watch Time Row
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_play),
                                            contentDescription = null,
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                                        Text(
                                            "Total Watch Time: ",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SiloColors.TextSecondary
                                        )
                                        Text(
                                            totalTimeStr,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                            color = SiloColors.TextPrimary
                                        )
                                    }

                                    // Last Watched Row
                                    videoHistory?.playedAt?.let { playedAt ->
                                        Spacer(Modifier.height(SiloSpacing.ItemGap))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_check),
                                                contentDescription = null,
                                                tint = SiloColors.Accent,
                                                modifier = Modifier.size(SiloIconSize.Default)
                                            )
                                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                                            Text(
                                                "Last Watched: ",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SiloColors.TextSecondary
                                            )
                                            Text(
                                                dateFormat.format(java.util.Date(playedAt)),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tabular(),
                                                color = SiloColors.TextPrimary
                                            )
                                        }
                                    }

                                    // Average Session and Play Count Row
                                    val sessionCount = if (watchSessions.isNotEmpty()) watchSessions.size else 1
                                    val averageSessionTime = (videoHistory?.totalWatchTimeMillis ?: 0L) / sessionCount
                                    if (averageSessionTime > 0L) {
                                        val averageTimeStr = formatWatchTime(averageSessionTime)
                                        Spacer(Modifier.height(SiloSpacing.ItemGap))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_speed),
                                                contentDescription = null,
                                                tint = SiloColors.Accent,
                                                modifier = Modifier.size(SiloIconSize.Default)
                                            )
                                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                                            Text(
                                                "Average Session: ",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SiloColors.TextSecondary
                                            )
                                            Text(
                                                averageTimeStr,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tabular(),
                                                color = SiloColors.TextPrimary
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(SiloSpacing.ItemGap))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_chart),
                                            contentDescription = null,
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                                        Text(
                                            "Play Count: ",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SiloColors.TextSecondary
                                        )
                                        Text(
                                            "$sessionCount ${if (sessionCount == 1) "play" else "plays"}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tabular(),
                                            color = SiloColors.TextPrimary
                                        )
                                    }

                                    // First Played At & History Log (Dynamic list with 10-item batching + EndOfListIndicator)
                                    if (watchSessions.isNotEmpty()) {
                                        val oldestSession = watchSessions.minByOrNull { it.watchedAt }
                                        oldestSession?.watchedAt?.let { firstWatched ->
                                            Spacer(Modifier.height(SiloSpacing.ItemGap))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_mn_check_circle),
                                                    contentDescription = null,
                                                    tint = SiloColors.Success,
                                                    modifier = Modifier.size(SiloIconSize.Default)
                                                )
                                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                                Text(
                                                    "First Watched: ",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = SiloColors.TextSecondary
                                                )
                                                Text(
                                                    dateFormat.format(java.util.Date(firstWatched)),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tabular(),
                                                    color = SiloColors.TextPrimary
                                                )
                                            }
                                        }

                                        Spacer(Modifier.height(SiloSpacing.md))
                                        HorizontalDivider(color = SiloColors.Border)
                                        Spacer(Modifier.height(SiloSpacing.ItemGap))

                                        var expanded by remember { mutableStateOf(false) }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clickable { expanded = !expanded }
                                                .padding(vertical = SiloSpacing.xs)
                                        ) {
                                            Text(
                                                "View Watch History Log (${watchSessions.size})",
                                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                                color = SiloColors.Accent
                                            )
                                            Spacer(Modifier.width(SiloSpacing.xs))
                                            Icon(
                                                painter = painterResource(if (expanded) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                                contentDescription = null,
                                                tint = SiloColors.Accent,
                                                modifier = Modifier.size(SiloIconSize.Small)
                                            )
                                        }
                                        if (expanded) {
                                            Spacer(Modifier.height(SiloSpacing.xs))
                                            val sortedSessions = remember(watchSessions) { watchSessions.sortedByDescending { it.watchedAt } }
                                            sortedSessions.take(watchSessionsLimit).forEach { session ->
                                                val dateStr = dateFormat.format(java.util.Date(session.watchedAt))
                                                Text(
                                                    "• Watched on: $dateStr",
                                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                                    color = SiloColors.TextSecondary
                                                )
                                            }
                                            if (sortedSessions.size > watchSessionsLimit) {
                                                TextButton(
                                                    onClick = { watchSessionsLimit += 10 },
                                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                                ) {
                                                    Text(
                                                        "Show more (${sortedSessions.size - watchSessionsLimit} remaining)",
                                                        color = SiloColors.Accent
                                                    )
                                                }
                                            } else {
                                                EndOfListIndicator()
                                            }
                                        }
                                    }

                                    if (videoHistory != null && videoHistory.positionMillis > 0) {
                                        Spacer(Modifier.height(SiloSpacing.md))
                                        Button(
                                            onClick = { showResetConfirm = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SiloColors.Raised,
                                                contentColor = SiloColors.TextPrimary
                                            ),
                                            border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                            shape = SiloShapes.Control,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Reset Last Watch Position")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Available Streams Ladder (Dynamic list with 10-item batching + EndOfListIndicator)
                    item {
                        Spacer(Modifier.height(SiloSpacing.GroupGap))
                        Text(
                            text = "Available streams",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextPrimary
                            )
                        )
                    }

                    val bestAudioLength = bestAudioStream?.contentLength
                    val totalStreams = videoStreams.size + audioStreams.size
                    var renderedStreamsCount = 0

                    if (sortedResolutions.isNotEmpty()) {
                        for (resolution in sortedResolutions) {
                            val streamsInResolution = groupedVideos[resolution] ?: emptyList()
                            val availableToRender = (streamsLimit - renderedStreamsCount).coerceAtLeast(0)
                            if (availableToRender > 0) {
                                val toRender = streamsInResolution.take(availableToRender)
                                item(key = "res_header_$resolution") {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = resolution,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = SiloColors.TextPrimary
                                        )
                                    )
                                }
                                items(toRender, key = { "stream_${it.format}_${it.quality}_${it.codec}_${it.url.hashCode()}" }) { stream ->
                                    StreamQualityRow(
                                        stream = stream,
                                        downloads = downloads,
                                        bestAudioLength = bestAudioLength,
                                        onPlay = onPlay,
                                        onDownload = onDownload,
                                        onShowSnackbar = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } }
                                    )
                                }
                                renderedStreamsCount += toRender.size
                            }
                        }
                    }

                    val remainingForAudio = (streamsLimit - renderedStreamsCount).coerceAtLeast(0)
                    if (audioStreams.isNotEmpty() && remainingForAudio > 0) {
                        val sortedAudios = audioStreams.sortedByDescending {
                            it.quality.replace("kbps", "").toIntOrNull() ?: 0
                        }
                        val toRenderAudio = sortedAudios.take(remainingForAudio)
                        item(key = "audio_header") {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Audio Only",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = SiloColors.TextPrimary
                                )
                            )
                        }
                        items(toRenderAudio, key = { "audio_${it.quality}_${it.codec}_${it.url.hashCode()}" }) { stream ->
                            StreamQualityRow(
                                stream = stream,
                                downloads = downloads,
                                bestAudioLength = null,
                                onPlay = onPlay,
                                onDownload = onDownload,
                                onShowSnackbar = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                        renderedStreamsCount += toRenderAudio.size
                    }

                    if (totalStreams > streamsLimit) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = SiloSpacing.ItemGap),
                                contentAlignment = Alignment.Center
                            ) {
                                Button(
                                    onClick = { streamsLimit += 10 },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SiloColors.Raised,
                                        contentColor = SiloColors.TextPrimary
                                    ),
                                    border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                    shape = SiloShapes.Control
                                ) {
                                    Text("Show more streams (${totalStreams - streamsLimit} remaining)")
                                }
                            }
                        }
                    } else if (totalStreams > 0) {
                        item {
                            EndOfListIndicator()
                        }
                    }

                    if (videoStreams.isEmpty() && audioStreams.isEmpty()) {
                        item {
                            if (isFetchingOnline) {
                                Text(
                                    "Loading streams…",
                                    color = SiloColors.TextSecondary
                                )
                            } else {
                                Text(
                                    "No streams available",
                                    color = SiloColors.Destructive
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWatchCountDialog) {
        WatchCountDialog(
            videoTitle = videoInfo.title,
            initialCount = localVideo?.watchCount ?: 0,
            onDismiss = { showWatchCountDialog = false },
            onConfirm = { newCount ->
                onMarkWatched(newCount)
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = SiloColors.Raised,
            title = {
                Text(
                    text = "Reset watch position?",
                    color = SiloColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "This clears your saved playback position for this video.",
                    color = SiloColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetWatchPosition()
                        showResetConfirm = false
                    }
                ) {
                    Text(
                        text = "Reset",
                        color = SiloColors.Destructive
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetConfirm = false }
                ) {
                    Text(
                        text = "Cancel",
                        color = SiloColors.TextSecondary
                    )
                }
            }
        )
    }

    if (showDeleteDownloadDialogFor != null) {
        val download = showDeleteDownloadDialogFor!!
        val isActive = download.status == DownloadStatus.DOWNLOADING || download.status == DownloadStatus.QUEUED
        val displayTitle = download.title.ifEmpty { download.quality }

        AlertDialog(
            onDismissRequest = { showDeleteDownloadDialogFor = null },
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
                            onDeleteDownload(download, true)
                            showDeleteDownloadDialogFor = null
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
                                onDeleteDownload(download, false)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Removed from downloads list")
                                }
                                showDeleteDownloadDialogFor = null
                            },
                            variant = SiloButtonVariant.Secondary,
                            size = SiloButtonSize.Small
                        )
                        SiloButton(
                            text = "Delete File & List",
                            onClick = {
                                onDeleteDownload(download, true)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Download deleted")
                                }
                                showDeleteDownloadDialogFor = null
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
                    onClick = { showDeleteDownloadDialogFor = null },
                    variant = SiloButtonVariant.Ghost,
                    size = SiloButtonSize.Small
                )
            }
        )
    }
}

@Composable
private fun StreamQualityRow(
    stream: StreamSource,
    downloads: List<DownloadEntity>,
    bestAudioLength: Long?,
    onPlay: (StreamSource) -> Unit,
    onDownload: (StreamSource) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val isAudio = stream.format == "audio"
    val typeLabel = when (stream.format) {
        "video_only", "video" -> stream.quality
        "audio" -> {
            val langSuffix = if (!stream.language.isNullOrBlank()) " [${stream.language}]" else ""
            "Audio (${stream.quality})$langSuffix"
        }
        else -> stream.format
    }
    val label = if (stream.codec.isNotEmpty()) {
        "${typeLabel} • ${stream.codec.uppercase()}"
    } else {
        typeLabel
    }
    val sizeText = when {
        stream.contentLength != null && stream.contentLength > 0 -> {
            val videoSize = "%.1f MB".format(stream.contentLength / (1024f * 1024f))
            if (stream.format == "video_only" && bestAudioLength != null && bestAudioLength > 0) {
                val audioSize = "%.1f MB".format(bestAudioLength / (1024f * 1024f))
                "~$videoSize + $audioSize"
            } else {
                "~$videoSize"
            }
        }
        else -> "Resolving size…"
    }

    val dbQuality = if (stream.format == "audio") stream.quality else "${stream.quality} (${stream.codec})"
    val downloadState = downloads.find { it.format == stream.format && it.quality == dbQuality }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = SiloSpacing.xs),
        colors = CardDefaults.cardColors(
            containerColor = SiloColors.Card
        ),
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        shape = SiloShapes.Card,
        onClick = { onPlay(stream) }
    ) {
        Row(
            modifier = Modifier
                .padding(SiloSpacing.CardPaddingCompact)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(SiloSizes.RowDefault)
                        .background(SiloColors.Raised, SiloShapes.Chip),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(if (isAudio) R.drawable.ic_mn_music else R.drawable.ic_mn_video),
                        contentDescription = null,
                        tint = SiloColors.Accent,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                        color = SiloColors.TextPrimary
                    )
                    Text(
                        text = sizeText,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = SiloColors.TextSecondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
            ) {
                IconButton(
                    onClick = { onPlay(stream) },
                    modifier = Modifier.size(SiloSizes.RowDefault)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_play),
                        contentDescription = "Play",
                        tint = SiloColors.Accent,
                        modifier = Modifier.size(SiloIconSize.Action)
                    )
                }

                if (downloadState != null) {
                    when (downloadState.status) {
                        DownloadStatus.COMPLETED -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs),
                                modifier = Modifier.padding(horizontal = SiloSpacing.sm)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_check_circle),
                                    contentDescription = "Downloaded",
                                    tint = SiloColors.Success,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                                Text(
                                    text = "Saved",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SiloColors.Success,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                            TextButton(onClick = {}, enabled = false) {
                                Text("Downloading", color = SiloColors.Accent)
                            }
                        }
                        DownloadStatus.PAUSED -> {
                            TextButton(onClick = {}, enabled = false) {
                                Text("Paused", color = SiloColors.TextSecondary)
                            }
                        }
                        DownloadStatus.FAILED, DownloadStatus.CANCELED -> {
                            IconButton(
                                onClick = {
                                    onDownload(stream)
                                    onShowSnackbar("Added to download queue")
                                },
                                modifier = Modifier.size(SiloSizes.RowDefault)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_download),
                                    contentDescription = "Download",
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Action)
                                )
                            }
                        }
                    }
                } else {
                    IconButton(
                        onClick = {
                            onDownload(stream)
                            onShowSnackbar("Added to download queue")
                        },
                        modifier = Modifier.size(SiloSizes.RowDefault)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_download),
                            contentDescription = "Download",
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Action)
                        )
                    }
                }
            }
        }
    }
}
