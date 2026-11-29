package com.example.medianest.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.medianest.ui.theme.MediaNestColors
import com.example.medianest.ui.theme.MediaNestIconSize
import com.example.medianest.ui.theme.MediaNestMotion
import com.example.medianest.ui.theme.MediaNestShapes
import com.example.medianest.ui.theme.MediaNestSizes
import com.example.medianest.ui.theme.MediaNestSpacing
import com.example.medianest.ui.theme.tabular

/**
 * MediaNest filter chip with pill shape, dark red styling, and active/inactive states.
 *
 * Active state: AccentDeep (#8F1D2C) background, TextPrimary (#FFF7F8) text.
 * Inactive state: Transparent background with Border (#4B2B33) stroke, TextSecondary (#C8AEB4) text.
 */
@Composable
fun MediaNestChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    val targetBackgroundColor = when {
        !enabled -> if (selected) MediaNestColors.AccentDeep.copy(alpha = 0.45f) else Color.Transparent
        selected -> MediaNestColors.AccentDeep
        else -> Color.Transparent
    }

    val targetContentColor = when {
        !enabled -> if (selected) MediaNestColors.TextPrimary.copy(alpha = 0.45f) else MediaNestColors.TextSecondary.copy(alpha = 0.45f)
        selected -> MediaNestColors.TextPrimary
        else -> MediaNestColors.TextSecondary
    }

    val targetBorderColor = when {
        !enabled -> if (selected) Color.Transparent else MediaNestColors.Border.copy(alpha = 0.45f)
        selected -> Color.Transparent
        else -> MediaNestColors.Border
    }

    val backgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(durationMillis = MediaNestMotion.DurationFast, easing = MediaNestMotion.EaseOut),
        label = "chipBackground"
    )

    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = tween(durationMillis = MediaNestMotion.DurationFast, easing = MediaNestMotion.EaseOut),
        label = "chipContent"
    )

    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(durationMillis = MediaNestMotion.DurationFast, easing = MediaNestMotion.EaseOut),
        label = "chipBorder"
    )

    val border = if (selected) null else BorderStroke(MediaNestSizes.Hairline, borderColor)
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = MediaNestSizes.RowCompact)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick
            ),
        shape = shape,
        color = backgroundColor,
        contentColor = contentColor,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MediaNestSpacing.md, vertical = MediaNestSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.InlineGap)
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

/**
 * Text-based overload for [MediaNestChip].
 */
@Composable
fun MediaNestChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    leadingIcon: (@Composable () -> Unit)? = if (icon != null) {
        {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(MediaNestIconSize.Small)
            )
        }
    } else null,
    trailingIcon: (@Composable () -> Unit)? = null,
    badgeText: String? = null,
    shape: Shape = CircleShape
) {
    MediaNestChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) MediaNestColors.Accent else MediaNestColors.Raised)
                    .padding(horizontal = MediaNestSpacing.xs, vertical = MediaNestSpacing.xxs),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.tabular().copy(
                        color = if (selected) MediaNestColors.OnAccent else MediaNestColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        if (trailingIcon != null) {
            trailingIcon()
        }
    }
}

/**
 * Horizontal scrollable row container for [MediaNestChip] items.
 */
@Composable
fun MediaNestFilterRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = MediaNestSpacing.lg, vertical = MediaNestSpacing.xs),
    horizontalSpacing: Dp = MediaNestSpacing.sm,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

/**
 * Segmented control component following Design 2.0 specifications (.mn-segment).
 *
 * Container: NavigationBar (#241417) background with 1dp Border (#4B2B33), 20dp rounded shape, 4dp padding.
 * Active item: AccentDeep (#8F1D2C) background with TextPrimary (#FFF7F8) text, 16dp rounded shape.
 * Inactive item: Transparent background with TextSecondary (#C8AEB4) text.
 *
 * @param items List of elements to display.
 * @param selectedIndex Currently active item index.
 * @param onItemSelected Invoked when a segment item is clicked.
 * @param itemLabel Mapping from item to display label text.
 * @param modifier Custom modifier.
 * @param itemIcon Optional leading icon mapping for each item.
 */
@Composable
fun <T> MediaNestSegmentedControl(
    items: List<T>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    itemLabel: (T) -> String,
    modifier: Modifier = Modifier,
    itemPainter: (@Composable (T) -> Painter)? = null,
    itemIcon: ((T) -> ImageVector)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MediaNestShapes.Control,
        color = MediaNestColors.NavigationBar,
        border = BorderStroke(MediaNestSizes.Hairline, MediaNestColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MediaNestSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val backgroundColor by animateColorAsState(
                    targetValue = if (isSelected) MediaNestColors.AccentDeep else Color.Transparent,
                    animationSpec = tween(durationMillis = MediaNestMotion.DurationFast, easing = MediaNestMotion.EaseOut),
                    label = "segmentItemBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) MediaNestColors.TextPrimary else MediaNestColors.TextSecondary,
                    animationSpec = tween(durationMillis = MediaNestMotion.DurationFast, easing = MediaNestMotion.EaseOut),
                    label = "segmentItemText"
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = MediaNestSizes.RowDefault)
                        .clip(MediaNestShapes.Keycap)
                        .background(backgroundColor)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true),
                            role = Role.Tab,
                            onClick = { onItemSelected(index) }
                        )
                        .padding(horizontal = MediaNestSpacing.md, vertical = MediaNestSpacing.xs),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val painter = itemPainter?.invoke(item)
                        val icon = itemIcon?.invoke(item)
                        if (painter != null) {
                            Icon(
                                painter = painter,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(MediaNestIconSize.Small)
                            )
                            Spacer(modifier = Modifier.width(MediaNestSpacing.InlineGap))
                        } else if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(MediaNestIconSize.Small)
                            )
                            Spacer(modifier = Modifier.width(MediaNestSpacing.InlineGap))
                        }

                        Text(
                            text = itemLabel(item),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = contentColor,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * String-list overload for [MediaNestSegmentedControl].
 */
@Composable
fun MediaNestSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    MediaNestSegmentedControl(
        items = items,
        selectedIndex = selectedIndex,
        onItemSelected = onItemSelected,
        itemLabel = { it },
        modifier = modifier
    )
}
