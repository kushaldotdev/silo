package com.example.silo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.example.silo.R
import com.example.silo.ui.components.EndOfListIndicator
import com.example.silo.ui.components.GlassCard
import com.example.silo.ui.components.SiloButton
import com.example.silo.ui.components.SiloButtonSize
import com.example.silo.ui.components.SiloButtonVariant
import com.example.silo.ui.components.SiloTopAppBar
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.viewmodel.StatisticsUiState
import com.example.silo.ui.viewmodel.StatisticsViewModel
import com.example.silo.ui.viewmodel.TopVideoStat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    onBack: () -> Unit,
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var topVideosLimit by remember { mutableStateOf(5) }
    var channelsLimit by remember { mutableStateOf(10) }
    var foldersLimit by remember { mutableStateOf(10) }

    Scaffold(
        topBar = {
            SiloTopAppBar(
                title = "App Statistics",
                subtitle = "Library & storage insights",
                onNavigateBack = onBack
            )
        },
        containerColor = SiloColors.Background
    ) { padding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(SiloColors.Background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = SiloColors.Accent,
                    strokeWidth = 3.dp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(
                        horizontal = SiloSpacing.ScreenHorizontal,
                        vertical = SiloSpacing.sm
                    ),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.GroupGap)
            ) {
                // =====================================================================
                // HERO STORAGE & OVERVIEW METER BANNER
                // =====================================================================
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(SiloSpacing.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(SiloSizes.RowDefault)
                                            .clip(SiloShapes.Control)
                                            .background(SiloColors.AccentDeep),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_chart),
                                            contentDescription = null,
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Action)
                                        )
                                    }
                                    Spacer(Modifier.width(SiloSpacing.md))
                                    Column {
                                        Text(
                                            "Overview & Storage",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = SiloColors.TextPrimary
                                        )
                                        Text(
                                            "Total Disk Footprint",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SiloColors.TextSecondary
                                        )
                                    }
                                }

                                Surface(
                                    shape = SiloShapes.Chip,
                                    color = SiloColors.Raised,
                                    border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
                                ) {
                                    Text(
                                        text = formatBytes(uiState.totalDownloadBytes),
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = SiloColors.Accent,
                                        modifier = Modifier.padding(
                                            horizontal = SiloSpacing.md,
                                            vertical = SiloSpacing.xs
                                        )
                                    )
                                }
                            }

                            // Storage Multi-segment Meter Bar
                            StorageBreakdownBar(
                                videoBytes = uiState.videoBytes,
                                audioBytes = uiState.audioBytes,
                                totalBytes = uiState.totalDownloadBytes
                            )

                            // Storage Legend Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StorageLegendItem(
                                    color = SiloColors.Accent,
                                    label = "Video",
                                    value = formatBytes(uiState.videoBytes)
                                )
                                StorageLegendItem(
                                    color = SiloColors.ProgressAudio,
                                    label = "Audio",
                                    value = formatBytes(uiState.audioBytes)
                                )
                                StorageLegendItem(
                                    color = SiloColors.Success,
                                    label = "On Disk",
                                    value = formatBytes(uiState.completedBytes)
                                )
                            }
                        }
                    }
                }

                // =====================================================================
                // 1. OVERALL ENGAGEMENT & LIBRARY OVERVIEW
                // =====================================================================
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)) {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_video,
                            title = "Library Overview",
                            badge = "${uiState.totalTracked} tracked items"
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Tracked Media",
                                value = uiState.totalTracked.toString(),
                                iconRes = R.drawable.ic_mn_video,
                                subtitle = "library items",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Library Ratio",
                                value = "${uiState.videoRatioPct}% / ${uiState.audioRatioPct}%",
                                iconRes = R.drawable.ic_mn_music,
                                subtitle = "${uiState.videoTrackCount} video • ${uiState.audioTrackCount} audio",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Completion",
                                value = "${uiState.completionPct}%",
                                iconRes = R.drawable.ic_mn_check_circle,
                                subtitle = "${uiState.watchedVideos} of ${uiState.totalTracked} watched",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Total Plays",
                                value = uiState.totalPlayCount.toString(),
                                iconRes = R.drawable.ic_mn_play,
                                subtitle = "playback sessions",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Favorites",
                                value = uiState.favorites.toString(),
                                iconRes = R.drawable.ic_mn_heart,
                                subtitle = "favorited items",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Subscriptions",
                                value = uiState.subCount.toString(),
                                iconRes = R.drawable.ic_mn_bell,
                                subtitle = "${uiState.autoDownloadCount} auto-syncing",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // =====================================================================
                // 2. ENGAGEMENT & WATCH METRICS
                // =====================================================================
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)) {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_history,
                            title = "Watch Metrics",
                            badge = "${uiState.sessionsThisWeek} sessions this week"
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Total Watch Time",
                                value = formatWatchTime(uiState.totalWatchTimeMillis),
                                iconRes = R.drawable.ic_mn_history,
                                subtitle = "cumulative watch time",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Watch This Week",
                                value = formatWatchTime(uiState.weekWatchTimeMillis),
                                iconRes = R.drawable.ic_mn_speed,
                                subtitle = "${uiState.sessionsThisWeek} sessions",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Average Session",
                                value = formatWatchTime(uiState.avgSessionMillis),
                                iconRes = R.drawable.ic_mn_play,
                                subtitle = "per playback session",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Longest Session",
                                value = formatWatchTime(uiState.longestSessionMillis),
                                iconRes = R.drawable.ic_mn_star,
                                subtitle = "single longest session",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // =====================================================================
                // 3. STORAGE DETAILS & BREAKDOWN
                // =====================================================================
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)) {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_download,
                            title = "Storage Details",
                            badge = "${formatBytes(uiState.totalDownloadBytes)} on disk"
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Total Downloads",
                                value = uiState.totalDownloadsCount.toString(),
                                iconRes = R.drawable.ic_mn_download,
                                subtitle = formatBytes(uiState.totalDownloadBytes),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Average File Size",
                                value = formatBytes(uiState.avgFileSizeBytes),
                                iconRes = R.drawable.ic_mn_file,
                                subtitle = "per download",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Video Storage",
                                value = formatBytes(uiState.videoBytes),
                                iconRes = R.drawable.ic_mn_video,
                                subtitle = "video files",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Audio Storage",
                                value = formatBytes(uiState.audioBytes),
                                iconRes = R.drawable.ic_mn_music,
                                subtitle = "audio files",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        StatCard(
                            title = "Audio Extractions",
                            value = uiState.audioExtractionCount.toString(),
                            iconRes = R.drawable.ic_mn_extract,
                            subtitle = "extracted audio tracks",
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Storage breakdown progress bars card
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                            ) {
                                val totalBytes = uiState.totalDownloadBytes.coerceAtLeast(1L)
                                StatBarRow(
                                    label = "Video Storage",
                                    count = uiState.videoBytes,
                                    total = totalBytes,
                                    color = SiloColors.Accent
                                )
                                StatBarRow(
                                    label = "Audio Storage",
                                    count = uiState.audioBytes,
                                    total = totalBytes,
                                    color = SiloColors.ProgressAudio
                                )
                                HorizontalDivider(
                                    color = SiloColors.Border,
                                    thickness = SiloSizes.Hairline,
                                    modifier = Modifier.padding(vertical = SiloSpacing.xxs)
                                )
                                StatTextRow("Completed on disk", formatBytes(uiState.completedBytes))
                                StatTextRow("Total download footprint", formatBytes(uiState.totalDownloadBytes))
                            }
                        }
                    }
                }

                // =====================================================================
                // 4. DOWNLOAD HEALTH
                // =====================================================================
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)) {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_check_circle,
                            title = "Download Health",
                            badge = "${uiState.downloadSuccessRate}% success rate"
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Success Rate",
                                value = "${uiState.downloadSuccessRate}%",
                                iconRes = R.drawable.ic_mn_check_circle,
                                subtitle = "${uiState.completedDownloads} completed",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Completed",
                                value = uiState.completedDownloads.toString(),
                                iconRes = R.drawable.ic_mn_download_done,
                                subtitle = formatBytes(uiState.completedBytes),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Active / Queued",
                                value = uiState.activeDownloads.toString(),
                                iconRes = R.drawable.ic_mn_refresh,
                                subtitle = "in progress",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Failed / Canceled",
                                value = (uiState.failedDownloads + uiState.canceledDownloads).toString(),
                                iconRes = R.drawable.ic_mn_warning,
                                subtitle = "unsuccessful",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // =====================================================================
                // 5. LINK EXTRACTION & FOLDERS
                // =====================================================================
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)) {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_playlist,
                            title = "Link Extraction & Folders",
                            badge = "${uiState.totalExtractedLinks} extracted links"
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Extracted Links",
                                value = uiState.totalExtractedLinks.toString(),
                                iconRes = R.drawable.ic_mn_playlist,
                                subtitle = "in link history",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Single Videos",
                                value = uiState.videoLinksCount.toString(),
                                iconRes = R.drawable.ic_mn_video,
                                subtitle = "video URLs",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            StatCard(
                                title = "Playlist Links",
                                value = uiState.playlistLinksCount.toString(),
                                iconRes = R.drawable.ic_mn_playlist,
                                subtitle = "playlist URLs",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            StatCard(
                                title = "Channel Links",
                                value = uiState.channelLinksCount.toString(),
                                iconRes = R.drawable.ic_mn_channel,
                                subtitle = "channel URLs",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        StatCard(
                            title = "Total Folders",
                            value = uiState.totalFolders.toString(),
                            iconRes = R.drawable.ic_mn_folder,
                            subtitle = "organized media folders",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // =====================================================================
                // 6. TOP CONTENT
                // =====================================================================
                val displayedTopVideos = uiState.topVideos.take(topVideosLimit)
                item {
                    StatSectionHeader(
                        iconRes = R.drawable.ic_mn_star,
                        title = "Top Content",
                        badge = if (uiState.topVideos.isNotEmpty()) "${displayedTopVideos.size} most played" else null
                    )
                }

                if (uiState.topVideos.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(SiloSpacing.xxl),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(SiloIconSize.EmptyState)
                                        .clip(CircleShape)
                                        .background(SiloColors.Raised),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_star),
                                        contentDescription = null,
                                        tint = SiloColors.Accent,
                                        modifier = Modifier.size(SiloIconSize.Nav)
                                    )
                                }
                                Spacer(Modifier.height(SiloSpacing.md))
                                Text(
                                    "No playback history yet",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.TextPrimary
                                )
                                Spacer(Modifier.height(SiloSpacing.xs))
                                Text(
                                    "Play some videos to populate your top content analytics.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(displayedTopVideos, key = { it.id }) { video ->
                        val rank = uiState.topVideos.indexOf(video) + 1
                        TopVideoCard(video = video, rank = rank)
                    }
                    if (uiState.topVideos.size > topVideosLimit) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = SiloSpacing.xs),
                                contentAlignment = Alignment.Center
                            ) {
                                SiloButton(
                                    text = "Show more top content (${uiState.topVideos.size - topVideosLimit} remaining)",
                                    onClick = { topVideosLimit += 5 },
                                    variant = SiloButtonVariant.Deep,
                                    size = SiloButtonSize.Small
                                )
                            }
                        }
                    } else {
                        item {
                            EndOfListIndicator()
                        }
                    }
                }

                // =====================================================================
                // 7. BREAKDOWN BY RESOLUTION
                // =====================================================================
                if (uiState.resolutionMap.isNotEmpty()) {
                    item {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_sliders,
                            title = "By Resolution",
                            badge = "${uiState.resolutionMap.size} qualities"
                        )
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                            ) {
                                val total = uiState.resolutionMap.values.sum().coerceAtLeast(1)
                                uiState.resolutionMap.entries.sortedByDescending { it.value }.forEach { (quality, count) ->
                                    StatBarRow(
                                        label = quality,
                                        count = count.toLong(),
                                        total = total.toLong(),
                                        color = if (quality.equals("Audio", ignoreCase = true)) SiloColors.ProgressAudio else SiloColors.Accent
                                    )
                                }
                            }
                        }
                    }
                }

                // =====================================================================
                // 8. BREAKDOWN BY CHANNEL
                // =====================================================================
                if (uiState.channelMap.isNotEmpty()) {
                    item {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_channel,
                            title = "By Channel",
                            badge = "${uiState.channelMap.size} channels"
                        )
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                            ) {
                                val sortedChannels = remember(uiState.channelMap) {
                                    uiState.channelMap.entries.sortedByDescending { it.value }
                                }
                                sortedChannels.take(channelsLimit).forEach { (channel, count) ->
                                    StatTextRow(channel, "$count videos")
                                }
                                if (sortedChannels.size > channelsLimit) {
                                    SiloButton(
                                        text = "Show more channels (${sortedChannels.size - channelsLimit} remaining)",
                                        onClick = { channelsLimit += 10 },
                                        variant = SiloButtonVariant.Ghost,
                                        size = SiloButtonSize.Small,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                } else {
                                    EndOfListIndicator()
                                }
                            }
                        }
                    }
                }

                // =====================================================================
                // 9. BREAKDOWN BY FOLDER
                // =====================================================================
                if (uiState.folderMap.isNotEmpty()) {
                    item {
                        StatSectionHeader(
                            iconRes = R.drawable.ic_mn_folder,
                            title = "By Folder",
                            badge = "${uiState.folderMap.size} folders"
                        )
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                            ) {
                                val sortedFolders = remember(uiState.folderMap) {
                                    uiState.folderMap.entries.sortedByDescending { it.value }
                                }
                                sortedFolders.take(foldersLimit).forEach { (folderName, count) ->
                                    StatTextRow(folderName, "$count items")
                                }
                                if (sortedFolders.size > foldersLimit) {
                                    SiloButton(
                                        text = "Show more folders (${sortedFolders.size - foldersLimit} remaining)",
                                        onClick = { foldersLimit += 10 },
                                        variant = SiloButtonVariant.Ghost,
                                        size = SiloButtonSize.Small,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                } else {
                                    EndOfListIndicator()
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(SiloSpacing.SectionGap))
                }
            }
        }
    }
}

// =============================================================================
// Helper Composables & Meters
// =============================================================================

@Composable
fun TopVideoCard(video: TopVideoStat, rank: Int) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SiloSpacing.CardPaddingCompact),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 56.dp)
                    .clip(SiloShapes.Control)
                    .background(SiloColors.Raised)
            ) {
                if (!video.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        placeholder = ColorPainter(SiloColors.ThumbnailPlaceholder),
                        error = ColorPainter(SiloColors.ThumbnailPlaceholder),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(SiloSpacing.xs),
                    shape = SiloShapes.Keycap,
                    color = SiloColors.Background.copy(alpha = 0.85f)
                ) {
                    Icon(
                        painter = painterResource(
                            if (video.mediaType.equals("AUDIO", ignoreCase = true)) R.drawable.ic_mn_music else R.drawable.ic_mn_video
                        ),
                        contentDescription = null,
                        modifier = Modifier
                            .size(SiloIconSize.Small)
                            .padding(SiloSpacing.xxs),
                        tint = SiloColors.Accent
                    )
                }
            }

            Spacer(Modifier.width(SiloSpacing.md))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "#$rank",
                    style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                    color = SiloColors.Accent
                )
                Text(
                    video.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = SiloColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    video.channelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = SiloColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(SiloSpacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)) {
                    Surface(
                        shape = SiloShapes.Keycap,
                        color = SiloColors.AccentDeep
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = SiloSpacing.xs,
                                vertical = SiloSpacing.xxs
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_eye),
                                contentDescription = null,
                                modifier = Modifier.size(SiloIconSize.Small),
                                tint = SiloColors.Accent
                            )
                            Spacer(Modifier.width(SiloSpacing.xs))
                            Text(
                                "${video.watchCount} plays",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = SiloColors.Accent
                            )
                        }
                    }
                    if (video.totalWatchTimeMillis > 0L) {
                        Surface(
                            shape = SiloShapes.Keycap,
                            color = SiloColors.Raised,
                            border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = SiloSpacing.xs,
                                    vertical = SiloSpacing.xxs
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_history),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small),
                                    tint = SiloColors.TextSecondary
                                )
                                Spacer(Modifier.width(SiloSpacing.xs))
                                Text(
                                    formatWatchTime(video.totalWatchTimeMillis),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = SiloColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatSectionHeader(
    iconRes: Int,
    title: String,
    badge: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SiloSpacing.sm, bottom = SiloSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(SiloSizes.RowCompact)
                    .clip(SiloShapes.Control)
                    .background(SiloColors.Raised),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = SiloColors.Accent,
                    modifier = Modifier.size(SiloIconSize.Default)
                )
            }
            Spacer(Modifier.width(SiloSpacing.md))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = SiloColors.TextPrimary
            )
        }
        if (badge != null) {
            Surface(
                shape = SiloShapes.Chip,
                color = SiloColors.Raised,
                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = SiloColors.TextSecondary,
                    modifier = Modifier.padding(
                        horizontal = SiloSpacing.sm,
                        vertical = SiloSpacing.xxs
                    )
                )
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    iconRes: Int,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(SiloSpacing.CardPaddingCompact),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = SiloColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(SiloSpacing.xs))
                Box(
                    modifier = Modifier
                        .size(SiloSizes.IconBox)
                        .clip(SiloShapes.Keycap)
                        .background(SiloColors.Raised),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = SiloColors.Accent,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }
            }
            Column(modifier = Modifier.padding(top = SiloSpacing.sm)) {
                Text(
                    value,
                    style = MaterialTheme.typography.titleLarge.tabular().copy(fontWeight = FontWeight.SemiBold),
                    color = SiloColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(SiloSpacing.xxs))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = SiloColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun StatBarRow(
    label: String,
    count: Long,
    total: Long,
    color: Color = SiloColors.Accent
) {
    val pct = if (total > 0) ((count * 100) / total).coerceIn(0, 100).toInt() else 0
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = SiloColors.TextSecondary
            )
            Text(
                "$pct%",
                style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                color = SiloColors.TextPrimary
            )
        }
        Spacer(Modifier.height(SiloSpacing.xs))
        LinearProgressIndicator(
            progress = { (pct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(SiloSpacing.sm)
                .clip(SiloShapes.Keycap),
            color = color,
            trackColor = SiloColors.ProgressTrack
        )
    }
}

@Composable
fun StatTextRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = SiloSpacing.xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = SiloColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(SiloSpacing.InlineGap))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.tabular().copy(fontWeight = FontWeight.SemiBold),
            color = SiloColors.TextPrimary
        )
    }
}

@Composable
private fun StorageBreakdownBar(
    videoBytes: Long,
    audioBytes: Long,
    totalBytes: Long
) {
    val effectiveTotal = totalBytes.coerceAtLeast(1L).toFloat()
    val videoWeight = (videoBytes.toFloat() / effectiveTotal).coerceIn(0f, 1f)
    val audioWeight = (audioBytes.toFloat() / effectiveTotal).coerceIn(0f, 1f)
    val remainingWeight = (1f - videoWeight - audioWeight).coerceAtLeast(0f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SiloSpacing.sm)
            .clip(SiloShapes.Keycap)
            .background(SiloColors.ProgressTrack)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (videoWeight > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(videoWeight)
                        .background(SiloColors.Accent)
                )
            }
            if (audioWeight > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(audioWeight)
                        .background(SiloColors.ProgressAudio)
                )
            }
            if (remainingWeight > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(remainingWeight)
                        .background(Color.Transparent)
                )
            }
        }
    }
}

@Composable
private fun StorageLegendItem(
    color: Color,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(SiloSpacing.sm)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(SiloSpacing.sm))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SiloColors.TextSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = SiloColors.TextPrimary
            )
        }
    }
}

fun formatWatchTime(millis: Long): String {
    if (millis <= 0L) return "0s"
    val seconds = millis / 1000
    if (seconds < 60) return "${seconds}s"
    val mins = seconds / 60
    val hours = mins / 60
    val days = hours / 24
    return when {
        days > 0 -> "${days}d ${hours % 24}h"
        hours > 0 -> "${hours}h ${mins % 60}m"
        else -> "${mins}m ${seconds % 60}s"
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, units.size - 1)
    return String.format(Locale.US, "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}
