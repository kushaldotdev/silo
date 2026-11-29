package com.example.silo.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.silo.R
import com.example.silo.ui.viewmodel.NotificationsViewModel

/**
 * Reusable TopAppBar action composable displaying a notification bell icon with an unread count badge.
 */
@Composable
fun NotificationBellAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: NotificationsViewModel = hiltViewModel()
    val unreadCount by viewModel.unreadCount.collectAsStateWithLifecycle()

    SiloAppBarAction(
        painter = painterResource(R.drawable.ic_mn_bell),
        contentDescription = "Notifications",
        onClick = onClick,
        badgeCount = unreadCount,
        modifier = modifier
    )
}
