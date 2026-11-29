package com.example.medianest.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.example.medianest.R
import androidx.compose.material3.ripple
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import com.example.medianest.ui.theme.MediaNestColors
import com.example.medianest.ui.theme.MediaNestIconSize
import com.example.medianest.ui.theme.MediaNestMotion
import com.example.medianest.ui.theme.MediaNestShapes
import com.example.medianest.ui.theme.MediaNestSizes
import com.example.medianest.ui.theme.MediaNestSpacing
import com.example.medianest.ui.theme.MediaNestTheme
import com.example.medianest.ui.theme.tabular

/**
 * Data item representing a destination in the MediaNest bottom navigation bar.
 */
data class MediaNestNavigationItem(
    val route: String,
    val label: String,
    @DrawableRes val iconRes: Int,
    val badgeCount: Int? = null
)

/**
 * The 4 main bottom navigation destinations for MediaNest per Design 2.0.
 */
object MediaNestBottomNavDefaults {
    val Destinations: List<MediaNestNavigationItem> = listOf(
        MediaNestNavigationItem(
            route = "home",
            label = "Home",
            iconRes = R.drawable.ic_mn_home
        ),
        MediaNestNavigationItem(
            route = "collections",
            label = "Collections",
            iconRes = R.drawable.ic_mn_library
        ),
        MediaNestNavigationItem(
            route = "downloads",
            label = "Downloads",
            iconRes = R.drawable.ic_mn_download
        ),
        MediaNestNavigationItem(
            route = "settings",
            label = "Settings",
            iconRes = R.drawable.ic_mn_settings
        )
    )
}

/**
 * Bottom Navigation Bar designed strictly against MediaNest Design 2.0 specifications.
 *
 * Characteristics:
 * - Background: [MediaNestColors.NavigationBar] (#241417)
 * - Top border: [MediaNestColors.Border] (#4B2B33)
 * - Active top indicator: [MediaNestColors.Accent] (#FFB1B6)
 * - Active icon & text: [MediaNestColors.Accent] (#FFB1B6)
 * - Inactive icon & text: [MediaNestColors.TextSecondary] (#C8AEB4)
 * - 4 main destinations: Home, Collections, Downloads, Settings
 */
@Composable
fun MediaNestBottomNavigation(
    currentRoute: String?,
    onNavigate: (route: String) -> Unit,
    modifier: Modifier = Modifier,
    currentDestination: NavDestination? = null,
    onReselect: (route: String) -> Unit = {},
    items: List<MediaNestNavigationItem> = MediaNestBottomNavDefaults.Destinations,
    badgeCounts: Map<String, Int> = emptyMap(),
    barHeight: Dp = MediaNestSizes.BottomNavHeight,
    windowInsets: WindowInsets = WindowInsets.navigationBars
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MediaNestColors.NavigationBar)
            .windowInsetsPadding(windowInsets)
    ) {
        // Top 1px border divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(MediaNestSizes.Hairline)
                .background(MediaNestColors.Border)
        )

        // Navigation items row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .padding(horizontal = MediaNestSpacing.sm),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = when {
                    currentDestination != null -> currentDestination.hierarchy.any { it.route == item.route }
                    currentRoute == null -> false
                    currentRoute == item.route -> true
                    // Support matching tab-scoped routes and query arguments
                    currentRoute.substringBefore("?").substringBefore("/") == item.route -> true
                    item.route == "collections" && currentRoute.startsWith("library") -> true
                    else -> false
                }

                val badge = badgeCounts[item.route] ?: item.badgeCount

                MediaNestBottomNavigationItemView(
                    item = item,
                    selected = isSelected,
                    badgeCount = badge,
                    onClick = {
                        if (isSelected) {
                            onReselect(item.route)
                        } else {
                            onNavigate(item.route)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Individual Navigation Item composable with top active indicator bar and Accent tint.
 */
@Composable
fun MediaNestBottomNavigationItemView(
    item: MediaNestNavigationItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int? = null
) {
    val iconColor by animateColorAsState(
        targetValue = if (selected) MediaNestColors.Accent else MediaNestColors.TextSecondary,
        animationSpec = tween(durationMillis = MediaNestMotion.DurationMedium, easing = MediaNestMotion.EaseOut),
        label = "navIconColor"
    )

    val labelColor by animateColorAsState(
        targetValue = if (selected) MediaNestColors.Accent else MediaNestColors.TextSecondary,
        animationSpec = tween(durationMillis = MediaNestMotion.DurationMedium, easing = MediaNestMotion.EaseOut),
        label = "navLabelColor"
    )

    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = MediaNestMotion.DurationMedium, easing = MediaNestMotion.EaseOut),
        label = "navIndicatorAlpha"
    )

    val scale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = MediaNestMotion.DurationMedium, easing = MediaNestMotion.EaseOut),
        label = "navIconScale"
    )

    Column(
        modifier = modifier
            .height(MediaNestSizes.BottomNavHeight)
            .clip(MediaNestShapes.Card)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, radius = 28.dp),
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Top active indicator bar (Design 2.0 CSS .mn-nav__item__indicator)
        Box(
            modifier = Modifier
                .width(MediaNestSpacing.section)
                .height(MediaNestSpacing.xxs)
                .graphicsLayer { alpha = indicatorAlpha }
                .clip(RoundedCornerShape(bottomStart = MediaNestSpacing.xxs, bottomEnd = MediaNestSpacing.xxs))
                .background(MediaNestColors.Accent)
        )

        Spacer(Modifier.height(MediaNestSpacing.xs))

        // Icon with Badge
        Box(
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(item.iconRes),
                contentDescription = item.label,
                tint = iconColor,
                modifier = Modifier
                    .size(MediaNestIconSize.Nav)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
            )

            // Badge Counter Pill
            if (badgeCount != null && badgeCount > 0) {
                val displayCount = if (badgeCount > 99) "99+" else badgeCount.toString()
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = MediaNestSpacing.xs, y = -MediaNestSpacing.xs)
                        .widthIn(min = MediaNestSpacing.lg)
                        .height(MediaNestSpacing.lg)
                        .clip(MediaNestShapes.Chip)
                        .background(MediaNestColors.Destructive)
                        .padding(horizontal = MediaNestSpacing.xs),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayCount,
                        style = MaterialTheme.typography.labelSmall.tabular().copy(
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 10.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(Modifier.height(MediaNestSpacing.xxs))

        // Text Label
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// -----------------------------------------------------------------------------
// Previews
// -----------------------------------------------------------------------------

@Preview(name = "Bottom Navigation - Home Selected", showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun MediaNestBottomNavigationHomePreview() {
    MediaNestTheme {
        MediaNestBottomNavigation(
            currentRoute = "home",
            onNavigate = {},
            badgeCounts = mapOf("downloads" to 2)
        )
    }
}

@Preview(name = "Bottom Navigation - Downloads Selected", showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun MediaNestBottomNavigationDownloadsPreview() {
    MediaNestTheme {
        MediaNestBottomNavigation(
            currentRoute = "downloads",
            onNavigate = {},
            badgeCounts = mapOf("downloads" to 4)
        )
    }
}
