package com.example.medianest.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import com.example.medianest.R
import com.example.medianest.ui.theme.MediaNestColors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.medianest.ui.components.MediaNestSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.medianest.data.local.entity.SubscriptionEntity
import com.example.medianest.data.preferences.CollectionsPreferences
import com.example.medianest.data.preferences.SubscriptionsPreferences
import com.example.medianest.ui.components.ChannelOrPlaylistAvatar
import com.example.medianest.ui.components.GlassCard
import com.example.medianest.ui.components.EndOfListIndicator
import com.example.medianest.ui.components.FullTitlesToggle
import com.example.medianest.ui.components.LoadingState
import com.example.medianest.ui.components.LocalFullTitles
import com.example.medianest.ui.components.MediaNestChip
import com.example.medianest.ui.components.MediaNestSnackbarHost
import com.example.medianest.ui.theme.MediaNestIconSize
import com.example.medianest.ui.theme.MediaNestShapes
import com.example.medianest.ui.theme.MediaNestSizes
import com.example.medianest.ui.theme.MediaNestSpacing
import com.example.medianest.ui.utils.UiUtils
import com.example.medianest.ui.viewmodel.SortCategory
import com.example.medianest.ui.viewmodel.SortDirection
import com.example.medianest.ui.viewmodel.SubscriptionsViewModel
import com.example.medianest.ui.viewmodel.ViewMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    sourceType: String,
    searchQuery: String = "",
    viewMode: ViewMode = ViewMode.LIST,
    sortCategory: SortCategory = SortCategory.DATE_ADDED,
    sortDirection: SortDirection = SortDirection.DESC,
    onSortClick: (() -> Unit)? = null,
    onSubscriptionClick: (String, String) -> Unit,
    viewModel: SubscriptionsViewModel = hiltViewModel(LocalContext.current as ComponentActivity),
    subscriptionsPreferences: SubscriptionsPreferences? = null,
    fullTitles: Boolean? = null,
    showFullTitlesToggle: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    @Suppress("UNUSED_PARAMETER")
    gridState: LazyGridState = rememberLazyGridState(),
    headerContent: @Composable () -> Unit = {}
) {
    val gridListState = rememberLazyListState()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val copySubscriptionLink: (SubscriptionEntity) -> Unit = { sub ->
        val linkUrl = if (sub.sourceType.equals("playlist", ignoreCase = true)) {
            UiUtils.playlistUrl(sub.sourceId)
        } else {
            UiUtils.channelUrl(sub.sourceId)
        }
        val copied = UiUtils.copyLink(context, linkUrl)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(if (copied) "Link copied to clipboard" else "Failed to copy link")
        }
    }
    val activity = context as ComponentActivity
    val prefs = remember(context, subscriptionsPreferences) {
        subscriptionsPreferences ?: SubscriptionsPreferences(context.applicationContext)
    }
    val collectionsPreferences = remember(context) { CollectionsPreferences(context.applicationContext) }
    val listKey = if (sourceType.equals("playlist", ignoreCase = true)) {
        CollectionsPreferences.LIST_PLAYLISTS
    } else {
        CollectionsPreferences.LIST_CHANNELS
    }
    val collectedFullTitles by collectionsPreferences.fullTitlesFor(listKey).collectAsStateWithLifecycle(
        initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES
    )
    var localFullTitles by remember(collectedFullTitles) { mutableStateOf(collectedFullTitles) }
    val effectiveFullTitles = fullTitles ?: localFullTitles
    val showShorts by prefs.showShorts.collectAsStateWithLifecycle(initialValue = SubscriptionsPreferences.DEFAULT_SHOW_SHORTS)
    var pendingUnsubscribe by remember { mutableStateOf<SubscriptionEntity?>(null) }

    val currentSubs = subscriptions
    val filtered = currentSubs?.filter { 
        it.sourceType == sourceType && 
        (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true))
    } ?: emptyList()

    val sortedFiltered = remember(filtered, sortCategory, sortDirection) {
        val comparator: Comparator<SubscriptionEntity> = when (sortCategory) {
            SortCategory.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortCategory.LAST_WATCHED -> compareBy { it.lastCheckedAt }
            SortCategory.DATE_ADDED, SortCategory.DATE_PUBLISHED -> compareBy { it.createdAt }
            else -> compareBy { it.createdAt }
        }
        if (sortDirection == SortDirection.ASC) {
            filtered.sortedWith(comparator)
        } else {
            filtered.sortedWith(comparator.reversed())
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val controlsRow: @Composable () -> Unit = {
            val hasLeadingControl = onSortClick != null || showFullTitlesToggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MediaNestSpacing.xs),
                horizontalArrangement = if (hasLeadingControl) Arrangement.SpaceBetween else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onSortClick != null) {
                    val sortDirectionSymbol = if (sortDirection == SortDirection.ASC) "↑" else "↓"
                    MediaNestChip(
                        label = "${sortCategory.label} $sortDirectionSymbol",
                        selected = false,
                        onClick = onSortClick,
                        shape = MediaNestShapes.Chip,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_sort),
                                contentDescription = "Sort",
                                tint = MediaNestColors.TextSecondary,
                                modifier = Modifier.size(MediaNestIconSize.Small)
                            )
                        }
                    )
                } else if (showFullTitlesToggle) {
                    FullTitlesToggle(
                        checked = effectiveFullTitles,
                        onCheckedChange = { checked ->
                            localFullTitles = checked
                        }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.InlineGap)
                ) {
                    Text(
                        text = "Show Shorts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MediaNestSwitch(
                        checked = showShorts,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                prefs.setShowShorts(checked)
                            }
                        },
                        label = "Show Shorts"
                    )
                }
            }
        }

        if (currentSubs == null) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MediaNestSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
            ) {
                item { headerContent() }
                item { controlsRow() }
                item { LoadingState() }
            }
        } else if (sortedFiltered.isEmpty()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MediaNestSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
            ) {
                item { headerContent() }
                item { controlsRow() }
                item {
                    Text(
                        text = when {
                            searchQuery.isNotEmpty() -> "No results found"
                            sourceType.equals("playlist", ignoreCase = true) -> "No saved playlists"
                            else -> "No subscribed channels"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = MediaNestSpacing.xxxl)
                    )
                }
            }
        } else if (viewMode == ViewMode.GRID) {
            val chunkedSubs = remember(sortedFiltered) { sortedFiltered.chunked(2) }
            LazyColumn(
                state = gridListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MediaNestSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
            ) {
                item { headerContent() }
                item { controlsRow() }
                items(
                    items = chunkedSubs,
                    key = { row -> row.joinToString(separator = "|") { it.id.toString() } }
                ) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
                    ) {
                        row.forEach { sub ->
                            SubscriptionCard(
                                subscription = sub,
                                onAutoDownloadChange = { autoDownload, audioOnly ->
                                    viewModel.updateAutoDownload(sub.id, autoDownload, audioOnly)
                                    coroutineScope.launch {
                                        val msg = when {
                                            autoDownload != sub.autoDownload && autoDownload -> "Auto-download enabled for ${sub.name}"
                                            autoDownload != sub.autoDownload && !autoDownload -> "Auto-download disabled for ${sub.name}"
                                            audioOnly != sub.audioOnly && audioOnly -> "Audio-only auto-download enabled for ${sub.name}"
                                            else -> "Audio-only auto-download disabled for ${sub.name}"
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onUnsubscribe = { pendingUnsubscribe = sub },
                                onCopyLink = { copySubscriptionLink(sub) },
                                onClick = { onSubscriptionClick(sub.sourceType, sub.sourceId) },
                                isGrid = true,
                                fullTitles = effectiveFullTitles,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        if (row.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                item {
                    EndOfListIndicator()
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MediaNestSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
            ) {
                item { headerContent() }
                item { controlsRow() }
                items(sortedFiltered, key = { it.id }) { sub ->
                    SubscriptionCard(
                        subscription = sub,
                        onAutoDownloadChange = { autoDownload, audioOnly ->
                            viewModel.updateAutoDownload(sub.id, autoDownload, audioOnly)
                            coroutineScope.launch {
                                val msg = when {
                                    autoDownload != sub.autoDownload && autoDownload -> "Auto-download enabled for ${sub.name}"
                                    autoDownload != sub.autoDownload && !autoDownload -> "Auto-download disabled for ${sub.name}"
                                    audioOnly != sub.audioOnly && audioOnly -> "Audio-only auto-download enabled for ${sub.name}"
                                    else -> "Audio-only auto-download disabled for ${sub.name}"
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onUnsubscribe = { pendingUnsubscribe = sub },
                        onCopyLink = { copySubscriptionLink(sub) },
                        onClick = { onSubscriptionClick(sub.sourceType, sub.sourceId) },
                        isGrid = false,
                        fullTitles = effectiveFullTitles
                    )
                }
                item {
                    EndOfListIndicator()
                }
            }
        }

        MediaNestSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = MediaNestSizes.BottomNavHeight + MediaNestSpacing.lg)
        )

        pendingUnsubscribe?.let { sub ->
            AlertDialog(
                onDismissRequest = { pendingUnsubscribe = null },
                title = {
                    Text(
                        text = "Remove?",
                        color = MediaNestColors.TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "Are you sure you want to remove \"${sub.name}\"?",
                        color = MediaNestColors.TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val subToRemove = sub
                            pendingUnsubscribe = null
                            viewModel.unsubscribe(subToRemove.id)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Unsubscribed from ${subToRemove.name}")
                            }
                        }
                    ) {
                        Text(
                            text = "Remove",
                            color = MediaNestColors.Destructive
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingUnsubscribe = null }) {
                        Text(
                            text = "Cancel",
                            color = MediaNestColors.TextSecondary
                        )
                    }
                },
                containerColor = MediaNestColors.Raised
            )
        }
    }
}

@Composable
private fun SubscriptionCard(
    subscription: SubscriptionEntity,
    onAutoDownloadChange: (Boolean, Boolean) -> Unit,
    onUnsubscribe: () -> Unit,
    onCopyLink: () -> Unit = {},
    onClick: () -> Unit,
    isGrid: Boolean = false,
    fullTitles: Boolean = LocalFullTitles.current,
    modifier: Modifier = Modifier
) {
    var isTitleExpanded by remember(fullTitles) { mutableStateOf(fullTitles) }
    val avatarModel = if (subscription.sourceType == "playlist") {
        UiUtils.upgradePlaylistThumbnail(subscription.thumbnailUrl)
    } else {
        UiUtils.upgradeAvatarUrl(subscription.thumbnailUrl)
    }

    val actionButtons: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCopyLink,
                modifier = Modifier.size(MediaNestSizes.RowDefault)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_copy),
                    contentDescription = "Copy link",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(MediaNestIconSize.Default)
                )
            }
            IconButton(
                onClick = onUnsubscribe,
                modifier = Modifier.size(MediaNestSizes.RowDefault)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_trash),
                    contentDescription = if (subscription.sourceType == "playlist") "Delete playlist" else "Unsubscribe",
                    tint = MediaNestColors.Destructive,
                    modifier = Modifier.size(MediaNestIconSize.Default)
                )
            }
        }
    }

    GlassCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .then(if (isGrid) Modifier.fillMaxHeight() else Modifier)
                .padding(MediaNestSpacing.CardPaddingCompact),
            verticalArrangement = if (isGrid) Arrangement.SpaceBetween else Arrangement.Top
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isGrid) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        ChannelOrPlaylistAvatar(
                            model = avatarModel,
                            name = subscription.name,
                            isPlaylist = subscription.sourceType == "playlist",
                            size = 52.dp
                        )
                        actionButtons()
                    }
                    Spacer(Modifier.height(MediaNestSpacing.sm))
                    Text(
                        text = subscription.name,
                        style = MaterialTheme.typography.titleMedium,
                        minLines = 2,
                        maxLines = if (isTitleExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isTitleExpanded = !isTitleExpanded }
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelOrPlaylistAvatar(
                            model = avatarModel,
                            name = subscription.name,
                            isPlaylist = subscription.sourceType == "playlist",
                            size = 52.dp
                        )
                        Spacer(Modifier.width(MediaNestSpacing.GroupGap))
                        Text(
                            text = subscription.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = if (isTitleExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { isTitleExpanded = !isTitleExpanded }
                        )
                        Spacer(Modifier.width(MediaNestSpacing.xs))
                        actionButtons()
                    }
                }
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(MediaNestSpacing.ItemGap))
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    thickness = MediaNestSizes.Hairline,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
                Spacer(Modifier.height(MediaNestSpacing.xs))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Auto-download",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MediaNestSwitch(
                            checked = subscription.autoDownload,
                            onCheckedChange = { onAutoDownloadChange(it, subscription.audioOnly) },
                            label = "Auto-download"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Audio only",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MediaNestSwitch(
                            checked = subscription.audioOnly,
                            onCheckedChange = { onAutoDownloadChange(subscription.autoDownload, it) },
                            label = "Audio only"
                        )
                    }
                }
            }
        }
    }
}
