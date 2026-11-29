package com.example.silo.ui.screens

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
import com.example.silo.R
import com.example.silo.data.local.entity.AppNotificationEntity
import com.example.silo.ui.components.EmptyState
import com.example.silo.ui.components.EndOfListIndicator
import com.example.silo.ui.components.GlassCard
import com.example.silo.ui.components.SiloButton
import com.example.silo.ui.components.SiloButtonSize
import com.example.silo.ui.components.SiloButtonVariant
import com.example.silo.ui.components.SiloChip
import com.example.silo.ui.components.SiloFilterRow
import com.example.silo.ui.components.SiloTopAppBar
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils
import com.example.silo.ui.viewmodel.NotificationsViewModel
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
            containerColor = SiloColors.Raised,
            title = {
                Text(
                    text = "Clear all notifications?",
                    style = MaterialTheme.typography.titleMedium,
                    color = SiloColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to clear all notifications? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SiloColors.TextSecondary
                )
            },
            confirmButton = {
                SiloButton(
                    text = "Clear All",
                    variant = SiloButtonVariant.Danger,
                    size = SiloButtonSize.Small,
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
                        color = SiloColors.TextSecondary
                    )
                }
            }
        )
    }

    Scaffold(
        topBar = {
            SiloTopAppBar(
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
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(SiloIconSize.Action)
                        )
                    }
                    IconButton(
                        onClick = { showClearDialog = true }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_trash),
                            contentDescription = "Clear all",
                            tint = SiloColors.TextPrimary,
                            modifier = Modifier.size(SiloIconSize.Action)
                        )
                    }
                }
            )
        },
        containerColor = SiloColors.Background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Filter Pills Row
            SiloFilterRow(
                contentPadding = PaddingValues(
                    horizontal = SiloSpacing.ScreenHorizontal,
                    vertical = SiloSpacing.sm
                )
            ) {
                FILTER_OPTIONS.forEach { option ->
                    SiloChip(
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
                        .padding(horizontal = SiloSpacing.ScreenHorizontal),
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
                                tint = SiloColors.TextSecondary,
                                modifier = Modifier.size(SiloIconSize.EmptyState)
                            )
                        }
                    )
                }
            } else {
                val displayedList = notifications.take(visibleCount)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = SiloSpacing.ScreenHorizontal,
                        vertical = SiloSpacing.sm
                    ),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = SiloSpacing.xs,
                                    vertical = SiloSpacing.xxs
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Showing ${displayedList.size} of ${notifications.size}",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = SiloColors.TextSecondary
                            )
                            if (unreadCount > 0) {
                                Text(
                                    text = "$unreadCount unread",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = SiloColors.Accent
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
                                    .padding(vertical = SiloSpacing.sm),
                                contentAlignment = Alignment.Center
                            ) {
                                SiloButton(
                                    text = "Show more (${notifications.size - visibleCount} remaining)",
                                    variant = SiloButtonVariant.Secondary,
                                    size = SiloButtonSize.Small,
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
        AppNotificationEntity.TYPE_DOWNLOAD -> SiloColors.Accent
        AppNotificationEntity.TYPE_SUBSCRIPTION -> SiloColors.Accent
        AppNotificationEntity.TYPE_SYNC -> SiloColors.Success
        AppNotificationEntity.TYPE_SYSTEM -> SiloColors.TextSecondary
        else -> SiloColors.TextSecondary
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notification_card_${notification.id}")
            .alpha(notificationCardAlpha(notification.isRead)),
        onClick = onItemClick,
        shape = SiloShapes.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SiloSpacing.CardPaddingCompact),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
        ) {
            // Event Type Icon Container
            Box(
                modifier = Modifier
                    .size(SiloSpacing.section)
                    .clip(SiloShapes.Control)
                    .background(SiloColors.Raised)
                    .border(SiloSizes.Hairline, SiloColors.Border, SiloShapes.Control),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(SiloIconSize.Action)
                )
            }

            // Notification Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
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
                        color = SiloColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(Modifier.size(SiloSpacing.InlineGap))

                    Text(
                        text = UiUtils.formatRelativeTime(Date(notification.timestamp)),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = SiloColors.TextSecondary
                    )
                }

                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SiloColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (!notification.targetVideoId.isNullOrBlank() || notification.targetDownloadId != null) {
                    Text(
                        text = "Tap to view →",
                        style = MaterialTheme.typography.labelMedium,
                        color = SiloColors.Accent,
                        modifier = Modifier.padding(top = SiloSpacing.xxs)
                    )
                }
            }

            // Unread Dot Indicator
            if (!notification.isRead) {
                Box(
                    modifier = Modifier
                        .size(SiloSpacing.sm)
                        .clip(CircleShape)
                        .background(SiloColors.Accent)
                        .align(Alignment.CenterVertically)
                )
            }
        }
    }
}
