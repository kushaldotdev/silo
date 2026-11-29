package com.example.medianest.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.medianest.R
import com.example.medianest.data.local.entity.AppNotificationEntity
import com.example.medianest.ui.components.EmptyState
import com.example.medianest.ui.components.EndOfListIndicator
import com.example.medianest.ui.components.GlassCard
import com.example.medianest.ui.components.MediaNestButton
import com.example.medianest.ui.components.MediaNestButtonSize
import com.example.medianest.ui.components.MediaNestButtonVariant
import com.example.medianest.ui.components.MediaNestChip
import com.example.medianest.ui.components.MediaNestFilterRow
import com.example.medianest.ui.components.MediaNestTopAppBar
import com.example.medianest.ui.theme.MediaNestColors
import com.example.medianest.ui.theme.MediaNestIconSize
import com.example.medianest.ui.theme.MediaNestShapes
import com.example.medianest.ui.theme.MediaNestSizes
import com.example.medianest.ui.theme.MediaNestSpacing
import com.example.medianest.ui.theme.tabular
import com.example.medianest.ui.utils.UiUtils
import com.example.medianest.ui.viewmodel.NotificationsViewModel
import java.util.Date

private data class FilterOption(val key: String, val label: String)

private val FILTER_OPTIONS = listOf(
    FilterOption("ALL", "All"),
    FilterOption(AppNotificationEntity.TYPE_DOWNLOAD, "Downloads"),
    FilterOption(AppNotificationEntity.TYPE_SUBSCRIPTION, "Subscriptions"),
    FilterOption(AppNotificationEntity.TYPE_SYSTEM, "System"),
    FilterOption(AppNotificationEntity.TYPE_SYNC, "Sync")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onNavigateToVideo: ((String) -> Unit)? = null,
    onNavigateToDownloads: (() -> Unit)? = null,
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val unreadCount by viewModel.unreadCount.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val notifications by viewModel.filteredNotifications.collectAsState()

    var visibleCount by remember { mutableIntStateOf(10) }
    var showClearDialog by remember { mutableStateOf(false) }

    // Reset pagination batch when filter changes
    LaunchedEffect(selectedFilter) {
        visibleCount = 10
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MediaNestColors.Raised,
            title = {
                Text(
                    text = "Clear all notifications?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MediaNestColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to clear all notifications? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MediaNestColors.TextSecondary
                )
            },
            confirmButton = {
                MediaNestButton(
                    text = "Clear All",
                    variant = MediaNestButtonVariant.Danger,
                    size = MediaNestButtonSize.Small,
                    onClick = {
                        viewModel.clearAll()
                        showClearDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDialog = false }
                ) {
                    Text(
                        text = "Cancel",
                        color = MediaNestColors.TextSecondary
                    )
                }
            }
        )
    }

    Scaffold(
        topBar = {
            MediaNestTopAppBar(
                title = "Notifications",
                subtitle = if (unreadCount > 0) "$unreadCount unread" else null,
                onNavigateBack = onBack,
                actions = {
                    IconButton(
                        onClick = { viewModel.markAllAsRead() }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_check),
                            contentDescription = "Mark all read",
                            tint = MediaNestColors.TextPrimary,
                            modifier = Modifier.size(MediaNestIconSize.Action)
                        )
                    }
                    IconButton(
                        onClick = { showClearDialog = true }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_trash),
                            contentDescription = "Clear all",
                            tint = MediaNestColors.TextPrimary,
                            modifier = Modifier.size(MediaNestIconSize.Action)
                        )
                    }
                }
            )
        },
        containerColor = MediaNestColors.Background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Filter Pills Row
            MediaNestFilterRow(
                contentPadding = PaddingValues(
                    horizontal = MediaNestSpacing.ScreenHorizontal,
                    vertical = MediaNestSpacing.sm
                )
            ) {
                FILTER_OPTIONS.forEach { option ->
                    MediaNestChip(
                        label = option.label,
                        selected = selectedFilter == option.key,
                        onClick = { viewModel.setFilter(option.key) }
                    )
                }
            }

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = MediaNestSpacing.ScreenHorizontal),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "No notifications",
                        message = if (selectedFilter == "ALL") {
                            "Download completions, new uploads, sync and other events will appear here."
                        } else {
                            "No ${FILTER_OPTIONS.firstOrNull { it.key == selectedFilter }?.label ?: selectedFilter} notifications found."
                        },
                        iconContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_bell),
                                contentDescription = null,
                                tint = MediaNestColors.TextSecondary,
                                modifier = Modifier.size(MediaNestIconSize.EmptyState)
                            )
                        }
                    )
                }
            } else {
                val displayedList = notifications.take(visibleCount)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = MediaNestSpacing.ScreenHorizontal,
                        vertical = MediaNestSpacing.sm
                    ),
                    verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.ItemGap)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = MediaNestSpacing.xs,
                                    vertical = MediaNestSpacing.xxs
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Showing ${displayedList.size} of ${notifications.size}",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MediaNestColors.TextSecondary
                            )
                            if (unreadCount > 0) {
                                Text(
                                    text = "$unreadCount unread",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = MediaNestColors.Accent
                                )
                            }
                        }
                    }

                    items(
                        items = displayedList,
                        key = { it.id }
                    ) { notification ->
                        NotificationCard(
                            notification = notification,
                            onItemClick = {
                                viewModel.markAsRead(notification.id)
                                if (!notification.targetVideoId.isNullOrBlank()) {
                                    onNavigateToVideo?.invoke(notification.targetVideoId)
                                } else if (notification.targetDownloadId != null || notification.type == AppNotificationEntity.TYPE_DOWNLOAD) {
                                    onNavigateToDownloads?.invoke()
                                }
                            }
                        )
                    }

                    if (notifications.size > visibleCount) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = MediaNestSpacing.sm),
                                contentAlignment = Alignment.Center
                            ) {
                                MediaNestButton(
                                    text = "Show more (${notifications.size - visibleCount} remaining)",
                                    variant = MediaNestButtonVariant.Secondary,
                                    size = MediaNestButtonSize.Small,
                                    onClick = { visibleCount += 10 }
                                )
                            }
                        }
                    } else {
                        item {
                            EndOfListIndicator()
                        }
                    }
                }
            }
        }
    }
}

internal fun notificationCardAlpha(isRead: Boolean): Float = if (isRead) 0.5f else 1f

@Composable
private fun NotificationCard(
    notification: AppNotificationEntity,
    onItemClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconRes = when (notification.type) {
        AppNotificationEntity.TYPE_DOWNLOAD -> R.drawable.ic_mn_download
        AppNotificationEntity.TYPE_SUBSCRIPTION -> R.drawable.ic_mn_channel
        AppNotificationEntity.TYPE_SYNC -> R.drawable.ic_mn_cloud
        AppNotificationEntity.TYPE_SYSTEM -> R.drawable.ic_mn_info
        else -> R.drawable.ic_mn_info
    }

    val iconTint = when (notification.type) {
        AppNotificationEntity.TYPE_DOWNLOAD -> MediaNestColors.Accent
        AppNotificationEntity.TYPE_SUBSCRIPTION -> MediaNestColors.Accent
        AppNotificationEntity.TYPE_SYNC -> MediaNestColors.Success
        AppNotificationEntity.TYPE_SYSTEM -> MediaNestColors.TextSecondary
        else -> MediaNestColors.TextSecondary
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notification_card_${notification.id}")
            .alpha(notificationCardAlpha(notification.isRead)),
        onClick = onItemClick,
        shape = MediaNestShapes.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MediaNestSpacing.CardPaddingCompact),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
        ) {
            // Event Type Icon Container
            Box(
                modifier = Modifier
                    .size(MediaNestSpacing.section)
                    .clip(MediaNestShapes.Control)
                    .background(MediaNestColors.Raised)
                    .border(MediaNestSizes.Hairline, MediaNestColors.Border, MediaNestShapes.Control),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(MediaNestIconSize.Action)
                )
            }

            // Notification Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (!notification.isRead) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = MediaNestColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(Modifier.size(MediaNestSpacing.InlineGap))

                    Text(
                        text = UiUtils.formatRelativeTime(Date(notification.timestamp)),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MediaNestColors.TextSecondary
                    )
                }

                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MediaNestColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (!notification.targetVideoId.isNullOrBlank() || notification.targetDownloadId != null) {
                    Text(
                        text = "Tap to view →",
                        style = MaterialTheme.typography.labelMedium,
                        color = MediaNestColors.Accent,
                        modifier = Modifier.padding(top = MediaNestSpacing.xxs)
                    )
                }
            }

            // Unread Dot Indicator
            if (!notification.isRead) {
                Box(
                    modifier = Modifier
                        .size(MediaNestSpacing.sm)
                        .clip(CircleShape)
                        .background(MediaNestColors.Accent)
                        .align(Alignment.CenterVertically)
                )
            }
        }
    }
}
