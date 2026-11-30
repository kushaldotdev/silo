package com.example.silo.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import com.example.silo.R
import com.example.silo.ui.theme.SiloColors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import com.example.silo.ui.components.SiloSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.silo.data.local.entity.SubscriptionEntity
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.data.preferences.SubscriptionsPreferences
import com.example.silo.ui.components.ChannelOrPlaylistAvatar
import com.example.silo.ui.components.GlassCard
import com.example.silo.ui.components.EndOfListIndicator
import com.example.silo.ui.components.FullTitlesToggle
import com.example.silo.ui.components.LoadingState
import com.example.silo.ui.components.LocalFullTitles
import com.example.silo.ui.components.SiloChip
import com.example.silo.ui.components.SiloIconButton
import com.example.silo.ui.components.SiloIconButtonSize
import com.example.silo.ui.components.SiloSnackbarHost
import com.example.silo.ui.components.ThumbnailSelectionOverlay
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils
import com.example.silo.ui.viewmodel.SortCategory
import com.example.silo.ui.viewmodel.SortDirection
import com.example.silo.ui.viewmodel.SubscriptionsViewModel
import com.example.silo.ui.viewmodel.ViewMode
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
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    val toggleSelection: (Long) -> Unit = { id ->
        val next = if (selectedIds.contains(id)) selectedIds - id else selectedIds + id
        selectedIds = next
        if (next.isEmpty()) {
            isSelectionMode = false
        }
    }
    val enterSelectionWith: (Long) -> Unit = { id ->
        isSelectionMode = true
        selectedIds = selectedIds + id
    }
    val clearSelection: () -> Unit = {
        isSelectionMode = false
        selectedIds = emptySet()
    }

    BackHandler(enabled = isSelectionMode) {
        clearSelection()
    }

    DisposableEffect(sourceType) {
        onDispose {
            isSelectionMode = false
            selectedIds = emptySet()
        }
    }

    val currentSubs = subscriptions
    val filtered = currentSubs?.filter { 
        it.sourceType == sourceType && 
        (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true))
    } ?: emptyList()

    val sortedFiltered = remember(filtered, sortCategory, sortDirection) {
        val isAsc = sortDirection == SortDirection.ASC
        val comparator: Comparator<SubscriptionEntity> = when (sortCategory) {
            SortCategory.NAME -> if (isAsc) compareBy(String.CASE_INSENSITIVE_ORDER) { it.name } else compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortCategory.LAST_WATCHED -> if (isAsc) compareBy { it.lastCheckedAt } else compareByDescending { it.lastCheckedAt }
            SortCategory.DATE_PUBLISHED -> if (isAsc) compareBy { it.updatedAt } else compareByDescending { it.updatedAt }
            SortCategory.DATE_ADDED, SortCategory.DURATION, SortCategory.SIZE -> if (isAsc) compareBy { it.createdAt } else compareByDescending { it.createdAt }
        }
        filtered.sortedWith(comparator)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val controlsRow: @Composable () -> Unit = {
            val hasLeadingControl = onSortClick != null || showFullTitlesToggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = SiloSpacing.xs),
                horizontalArrangement = if (hasLeadingControl) Arrangement.SpaceBetween else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onSortClick != null) {
                    val sortDirectionSymbol = if (sortDirection == SortDirection.ASC) "↑" else "↓"
                    SiloChip(
                        label = "${sortCategory.label} $sortDirectionSymbol",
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
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                ) {
                    Text(
                        text = "Show Shorts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SiloSwitch(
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
                    .padding(horizontal = SiloSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                    .padding(horizontal = SiloSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                            .padding(vertical = SiloSpacing.xxxl)
                    )
                }
            }
        } else if (viewMode == ViewMode.GRID) {
            val chunkedSubs = remember(sortedFiltered) { sortedFiltered.chunked(2) }
            LazyColumn(
                state = gridListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SiloSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                                onClick = {
                                    if (isSelectionMode) {
                                        toggleSelection(sub.id)
                                    } else {
                                        onSubscriptionClick(sub.sourceType, sub.sourceId)
                                    }
                                },
                                onLongClick = { enterSelectionWith(sub.id) },
                                isSelectionMode = isSelectionMode,
                                isSelected = selectedIds.contains(sub.id),
                                onSelectionToggle = { toggleSelection(sub.id) },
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
                    .padding(horizontal = SiloSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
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
                        onClick = {
                            if (isSelectionMode) {
                                toggleSelection(sub.id)
                            } else {
                                onSubscriptionClick(sub.sourceType, sub.sourceId)
                            }
                        },
                        onLongClick = { enterSelectionWith(sub.id) },
                        isSelectionMode = isSelectionMode,
                        isSelected = selectedIds.contains(sub.id),
                        onSelectionToggle = { toggleSelection(sub.id) },
                        isGrid = false,
                        fullTitles = effectiveFullTitles
                    )
                }
                item {
                    EndOfListIndicator()
                }
            }
        }

        if (isSelectionMode) {
            val allSubIds = sortedFiltered.map { it.id }
            val isAllSelected = allSubIds.isNotEmpty() && selectedIds.containsAll(allSubIds)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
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
                            text = "${selectedIds.size} selected",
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
                                    selectedIds = emptySet()
                                } else {
                                    selectedIds = allSubIds.toSet()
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
                            onClick = { showBatchDeleteDialog = true },
                            size = SiloIconButtonSize.Small,
                            enabled = selectedIds.isNotEmpty(),
                            tint = SiloColors.Destructive,
                            contentDescription = "Remove selected"
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_trash),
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

        SiloSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = SiloSizes.BottomNavHeight + SiloSpacing.lg)
        )

        if (showBatchDeleteDialog) {
            val itemLabel = if (sourceType.equals("playlist", ignoreCase = true)) {
                if (selectedIds.size == 1) "playlist" else "playlists"
            } else {
                if (selectedIds.size == 1) "channel" else "channels"
            }
            AlertDialog(
                onDismissRequest = { showBatchDeleteDialog = false },
                title = {
                    Text(
                        text = "Remove ${selectedIds.size} $itemLabel?",
                        color = SiloColors.TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "Are you sure you want to remove the selected $itemLabel?",
                        color = SiloColors.TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val idsToRemove = selectedIds
                            val count = idsToRemove.size
                            showBatchDeleteDialog = false
                            clearSelection()
                            viewModel.unsubscribeBatch(idsToRemove)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Removed $count $itemLabel")
                            }
                        }
                    ) {
                        Text(
                            text = "Remove",
                            color = SiloColors.Destructive
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBatchDeleteDialog = false }) {
                        Text(
                            text = "Cancel",
                            color = SiloColors.TextSecondary
                        )
                    }
                },
                containerColor = SiloColors.Raised
            )
        }

        pendingUnsubscribe?.let { sub ->
            AlertDialog(
                onDismissRequest = { pendingUnsubscribe = null },
                title = {
                    Text(
                        text = "Remove?",
                        color = SiloColors.TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "Are you sure you want to remove \"${sub.name}\"?",
                        color = SiloColors.TextSecondary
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
                            color = SiloColors.Destructive
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingUnsubscribe = null }) {
                        Text(
                            text = "Cancel",
                            color = SiloColors.TextSecondary
                        )
                    }
                },
                containerColor = SiloColors.Raised
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubscriptionCard(
    subscription: SubscriptionEntity,
    onAutoDownloadChange: (Boolean, Boolean) -> Unit,
    onUnsubscribe: () -> Unit,
    onCopyLink: () -> Unit = {},
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onSelectionToggle: () -> Unit = {},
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
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
            IconButton(
                onClick = onUnsubscribe,
                modifier = Modifier.size(SiloSizes.RowDefault)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_trash),
                    contentDescription = if (subscription.sourceType == "playlist") "Delete playlist" else "Unsubscribe",
                    tint = SiloColors.Destructive,
                    modifier = Modifier.size(SiloIconSize.Default)
                )
            }
        }
    }

    val isPlaylist = subscription.sourceType == "playlist"
    val avatarShape = if (isPlaylist) SiloShapes.Chip else CircleShape
    val avatarBox: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(avatarShape)
        ) {
            ChannelOrPlaylistAvatar(
                model = avatarModel,
                name = subscription.name,
                isPlaylist = isPlaylist,
                size = 52.dp
            )
            if (isSelectionMode) {
                ThumbnailSelectionOverlay(
                    isSelected = isSelected,
                    onToggle = onSelectionToggle
                )
            }
        }
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(SiloShapes.Card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .then(if (isGrid) Modifier.fillMaxHeight() else Modifier)
                .padding(SiloSpacing.CardPaddingCompact),
            verticalArrangement = if (isGrid) Arrangement.SpaceBetween else Arrangement.Top
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isGrid) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        avatarBox()
                        if (!isSelectionMode) {
                            actionButtons()
                        }
                    }
                    Spacer(Modifier.height(SiloSpacing.sm))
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
                        avatarBox()
                        Spacer(Modifier.width(SiloSpacing.GroupGap))
                        Text(
                            text = subscription.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = if (isTitleExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { isTitleExpanded = !isTitleExpanded }
                        )
                        if (!isSelectionMode) {
                            Spacer(Modifier.width(SiloSpacing.xs))
                            actionButtons()
                        }
                    }
                }
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(SiloSpacing.ItemGap))
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    thickness = SiloSizes.Hairline,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
                Spacer(Modifier.height(SiloSpacing.xs))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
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
                        SiloSwitch(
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
                        SiloSwitch(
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
