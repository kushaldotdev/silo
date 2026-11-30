package com.example.silo.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.silo.R
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloMotion
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing

/**
 * Data model for sortable options in Silo.
 */
data class SiloSortOption(
    val id: String,
    val label: String,
    val iconRes: Int? = null,
    val description: String? = null
) {
    companion object {
        val DATE_PUBLISHED = SiloSortOption(
            id = "DATE_PUBLISHED",
            label = "Published Date",
            iconRes = R.drawable.ic_mn_history,
            description = "YouTube release or upload date"
        )
        val LAST_WATCHED = SiloSortOption(
            id = "LAST_WATCHED",
            label = "Last Watched",
            iconRes = R.drawable.ic_mn_watched,
            description = "Recently played or streamed"
        )
        val DATE_ADDED = SiloSortOption(
            id = "DATE_ADDED",
            label = "Date Added",
            iconRes = R.drawable.ic_mn_folder,
            description = "Added to library or folder"
        )
        val DATE = DATE_ADDED
        val TITLE = SiloSortOption(
            id = "TITLE",
            label = "Title",
            iconRes = R.drawable.ic_mn_sort,
            description = "Alphabetical order by title"
        )
        val DURATION = SiloSortOption(
            id = "DURATION",
            label = "Duration",
            iconRes = R.drawable.ic_mn_speed,
            description = "Playback time length"
        )
        val SIZE = SiloSortOption(
            id = "SIZE",
            label = "File Size",
            iconRes = R.drawable.ic_mn_sliders,
            description = "Storage space consumed"
        )
        val PROGRESS = SiloSortOption(
            id = "PROGRESS",
            label = "Download Progress",
            iconRes = R.drawable.ic_mn_check_circle,
            description = "Completion percentage"
        )
        val STATUS = SiloSortOption(
            id = "STATUS",
            label = "Download Status",
            iconRes = R.drawable.ic_mn_check_circle,
            description = "Active, queued, paused, completed"
        )

        /** Singular unified options for all media collections, history, and subscriptions. */
        val DefaultMediaOptions = listOf(DATE_PUBLISHED, LAST_WATCHED, DATE_ADDED, TITLE, DURATION, SIZE)

        /** Unified options for general media collections. */
        val CollectionsMediaOptions = DefaultMediaOptions

        /** Unified options for subscription channels/playlists. */
        val SubscriptionMediaOptions = DefaultMediaOptions

        /** Unified options for watch history. */
        val HistoryMediaOptions = DefaultMediaOptions

        /** Default sort options for download queue screens. */
        val DefaultDownloadOptions = listOf(DATE_PUBLISHED, LAST_WATCHED, DATE_ADDED, PROGRESS, SIZE, STATUS)
    }
}

/**
 * Sort direction enumeration.
 */
enum class SiloSortDirection(val label: String, val isAscending: Boolean) {
    ASCENDING("Ascending (↑)", true),
    DESCENDING("Descending (↓)", false);

    companion object {
        fun fromBoolean(isAscending: Boolean): SiloSortDirection =
            if (isAscending) ASCENDING else DESCENDING
    }
}

/**
 * Design 2.0 modal bottom sheet for selecting sort category and direction.
 *
 * Features:
 * - Raised surface (#382027) with top rounded border.
 * - Pill drag handle.
 * - Icon-supported sort category selection list with Accent check/highlighting.
 * - Segmented control for Ascending / Descending order toggle.
 * - High-emphasis Primary Apply button.
 *
 * @param onDismissRequest Called when user dismisses the bottom sheet.
 * @param selectedSortBy Currently selected sort category id (e.g. "DATE", "TITLE").
 * @param isAscending Whether ascending sorting is active.
 * @param onSortSelected Callback receiving new (sortBy, isAscending) values.
 * @param modifier Custom modifier.
 * @param sheetState Bottom sheet state controller.
 * @param title Header title text.
 * @param options List of sort categories displayed to the user.
 * @param showDirectionSection Whether to include the Ascending/Descending direction section.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiloSortBottomSheet(
    onDismissRequest: () -> Unit,
    selectedSortBy: String,
    isAscending: Boolean,
    onSortSelected: (sortBy: String, isAscending: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    title: String = "Sort By",
    options: List<SiloSortOption> = SiloSortOption.DefaultMediaOptions,
    showDirectionSection: Boolean = true,
    fullTitles: Boolean? = null,
    onFullTitlesChange: ((Boolean) -> Unit)? = null
) {
    var tempSortBy by remember(selectedSortBy) { mutableStateOf(selectedSortBy) }
    var tempIsAscending by remember(isAscending) { mutableStateOf(isAscending) }
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.8f).dp

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = SiloColors.Raised,
        contentColor = SiloColors.TextPrimary,
        scrimColor = SiloColors.Scrim,
        shape = SiloShapes.Sheet,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = SiloSpacing.md, bottom = SiloSpacing.xs)
                    .width(SiloSpacing.section)
                    .height(SiloSpacing.xs)
                    .clip(CircleShape)
                    .background(SiloColors.Border)
            )
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = SiloSpacing.lg)
                .padding(bottom = SiloSpacing.xxl)
        ) {
            // Fixed Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = SiloSpacing.xs, bottom = SiloSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = SiloColors.TextPrimary
                    )
                )

                SiloIconButton(
                    onClick = onDismissRequest,
                    size = SiloIconButtonSize.Small,
                    tint = SiloColors.TextSecondary,
                    contentDescription = "Close"
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_close),
                        contentDescription = null,
                        modifier = Modifier.size(SiloIconSize.Small)
                    )
                }
            }

            HorizontalDivider(
                thickness = SiloSizes.Hairline,
                color = SiloColors.Border
            )

            // Scrollable Middle Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = SiloSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.lg)
            ) {
                // Category section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                ) {
                    Text(
                        text = "Sort by",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = SiloColors.TextSecondary
                        )
                    )

                    options.forEach { option ->
                        val isSelected = option.id.equals(tempSortBy, ignoreCase = true)
                        SortOptionRow(
                            option = option,
                            isSelected = isSelected,
                            onClick = {
                                tempSortBy = option.id
                            }
                        )
                    }
                }

                // Direction section
                if (showDirectionSection) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                    ) {
                        Text(
                            text = "Order",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SiloColors.TextSecondary
                            )
                        )

                        val directionOptions = listOf(
                            SiloSortDirection.DESCENDING,
                            SiloSortDirection.ASCENDING
                        )
                        val selectedDirectionIndex = if (tempIsAscending) 1 else 0

                        SiloSegmentedControl(
                            items = directionOptions,
                            selectedIndex = selectedDirectionIndex,
                            onItemSelected = { index ->
                                tempIsAscending = directionOptions[index].isAscending
                            },
                            itemLabel = { it.label },
                            itemPainter = {
                                if (it.isAscending) painterResource(R.drawable.ic_mn_arrow_up) else painterResource(R.drawable.ic_mn_arrow_down)
                            }
                        )
                    }
                }

                // Full titles section
                if (fullTitles != null && onFullTitlesChange != null) {
                    HorizontalDivider(
                        thickness = SiloSizes.Hairline,
                        color = SiloColors.Border
                    )
                    FullTitlesToggle(
                        checked = fullTitles,
                        onCheckedChange = onFullTitlesChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Fixed Footer
            HorizontalDivider(
                thickness = SiloSizes.Hairline,
                color = SiloColors.Border
            )

            Spacer(modifier = Modifier.height(SiloSpacing.lg))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
            ) {
                SiloButton(
                    text = "Cancel",
                    onClick = onDismissRequest,
                    variant = SiloButtonVariant.Secondary,
                    modifier = Modifier.weight(1f)
                )

                SiloButton(
                    text = "Apply",
                    onClick = {
                        onSortSelected(tempSortBy, tempIsAscending)
                        onDismissRequest()
                    },
                    variant = SiloButtonVariant.Primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Single sort option row within [SiloSortBottomSheet].
 */
@Composable
private fun SortOptionRow(
    option: SiloSortOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) SiloColors.Card else Color.Transparent,
        animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
        label = "sortOptionRowBg"
    )

    val border = if (isSelected) BorderStroke(SiloSizes.Hairline, SiloColors.Border) else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloShapes.Card)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.RadioButton,
                onClick = onClick
            ),
        shape = SiloShapes.Card,
        color = backgroundColor,
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloSpacing.lg, vertical = SiloSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md)
        ) {
            // Icon
            if (option.iconRes != null) {
                Box(
                    modifier = Modifier
                        .size(SiloSizes.RowDefault)
                        .clip(CircleShape)
                        .background(if (isSelected) SiloColors.AccentDeep else SiloColors.Raised),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(option.iconRes),
                        contentDescription = null,
                        tint = if (isSelected) SiloColors.TextPrimary else SiloColors.TextSecondary,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
            }

            // Labels
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) SiloColors.Accent else SiloColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!option.description.isNullOrEmpty()) {
                    Text(
                        text = option.description,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = SiloColors.TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Selection indicator
            if (isSelected) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_check),
                    contentDescription = "Selected",
                    tint = SiloColors.Accent,
                    modifier = Modifier.size(SiloIconSize.Action)
                )
            }
        }
    }
}

/**
 * Compact sort trigger button showing active sort label with direction arrow indicator.
 */
@Composable
fun SiloSortButton(
    currentSortBy: String,
    isAscending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    options: List<SiloSortOption> = SiloSortOption.DefaultMediaOptions
) {
    val option = options.find { it.id.equals(currentSortBy, ignoreCase = true) }
    val baseLabel = option?.label ?: currentSortBy
    val directionSymbol = if (isAscending) "↑" else "↓"
    val displayLabel = "$baseLabel $directionSymbol"

    SiloChip(
        label = displayLabel,
        selected = true,
        onClick = onClick,
        modifier = modifier,
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_mn_sort),
                contentDescription = "Sort",
                tint = SiloColors.TextPrimary,
                modifier = Modifier.size(SiloIconSize.Small)
            )
        }
    )
}

/**
 * Dropdown menu alternative for sorting when a bottom sheet is not preferred.
 */
@Composable
fun SiloSortDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    selectedSortBy: String,
    isAscending: Boolean,
    onSortSelected: (sortBy: String, isAscending: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    options: List<SiloSortOption> = SiloSortOption.DefaultMediaOptions
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.background(SiloColors.Raised)
    ) {
        options.forEach { option ->
            val isSelected = option.id.equals(selectedSortBy, ignoreCase = true)
            DropdownMenuItem(
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                    ) {
                        Text(
                            text = option.label,
                            color = if (isSelected) SiloColors.Accent else SiloColors.TextPrimary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (isSelected) {
                            Text(
                                text = if (isAscending) "↑" else "↓",
                                color = SiloColors.Accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                leadingIcon = option.iconRes?.let { iconRes ->
                    {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (isSelected) SiloColors.Accent else SiloColors.TextSecondary,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                    }
                },
                trailingIcon = if (isSelected) {
                    {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_check),
                            contentDescription = "Selected",
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Small)
                        )
                    }
                } else null,
                onClick = {
                    val newAsc = if (isSelected) !isAscending else false
                    onSortSelected(option.id, newAsc)
                    onDismissRequest()
                }
            )
        }
    }
}
