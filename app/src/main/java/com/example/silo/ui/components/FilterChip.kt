package com.example.silo.ui.components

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
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloMotion
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular

/**
 * Silo filter chip with pill shape, dark red styling, and active/inactive states.
 *
 * Active state: AccentDeep (#8F1D2C) background, TextPrimary (#FFF7F8) text.
 * Inactive state: Transparent background with Border (#4B2B33) stroke, TextSecondary (#C8AEB4) text.
 */
@Composable
fun SiloChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    val targetBackgroundColor = when {
        !enabled -> if (selected) SiloColors.AccentDeep.copy(alpha = 0.45f) else Color.Transparent
        selected -> SiloColors.AccentDeep
        else -> Color.Transparent
    }

    val targetContentColor = when {
        !enabled -> if (selected) SiloColors.TextPrimary.copy(alpha = 0.45f) else SiloColors.TextSecondary.copy(alpha = 0.45f)
        selected -> SiloColors.TextPrimary
        else -> SiloColors.TextSecondary
    }

    val targetBorderColor = when {
        !enabled -> if (selected) Color.Transparent else SiloColors.Border.copy(alpha = 0.45f)
        selected -> Color.Transparent
        else -> SiloColors.Border
    }

    val backgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
        label = "chipBackground"
    )

    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
        label = "chipContent"
    )

    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
        label = "chipBorder"
    )

    val border = if (selected) null else BorderStroke(SiloSizes.Hairline, borderColor)
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = SiloSizes.RowCompact)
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
            modifier = Modifier.padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

/**
 * Text-based overload for [SiloChip].
 */
@Composable
fun SiloChip(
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
                modifier = Modifier.size(SiloIconSize.Small)
            )
        }
    } else null,
    trailingIcon: (@Composable () -> Unit)? = null,
    badgeText: String? = null,
    shape: Shape = CircleShape
) {
    SiloChip(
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
                    .background(if (selected) SiloColors.Accent else SiloColors.Raised)
                    .padding(horizontal = SiloSpacing.xs, vertical = SiloSpacing.xxs),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.tabular().copy(
                        color = if (selected) SiloColors.OnAccent else SiloColors.TextSecondary,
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
 * Horizontal scrollable row container for [SiloChip] items.
 */
@Composable
fun SiloFilterRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = SiloSpacing.lg, vertical = SiloSpacing.xs),
    horizontalSpacing: Dp = SiloSpacing.sm,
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
fun <T> SiloSegmentedControl(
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
        shape = SiloShapes.Control,
        color = SiloColors.NavigationBar,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SiloSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val backgroundColor by animateColorAsState(
                    targetValue = if (isSelected) SiloColors.AccentDeep else Color.Transparent,
                    animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
                    label = "segmentItemBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) SiloColors.TextPrimary else SiloColors.TextSecondary,
                    animationSpec = tween(durationMillis = SiloMotion.DurationFast, easing = SiloMotion.EaseOut),
                    label = "segmentItemText"
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = SiloSizes.RowDefault)
                        .clip(SiloShapes.Keycap)
                        .background(backgroundColor)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true),
                            role = Role.Tab,
                            onClick = { onItemSelected(index) }
                        )
                        .padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.xs),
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
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                            Spacer(modifier = Modifier.width(SiloSpacing.InlineGap))
                        } else if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                            Spacer(modifier = Modifier.width(SiloSpacing.InlineGap))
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
 * String-list overload for [SiloSegmentedControl].
 */
@Composable
fun SiloSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    SiloSegmentedControl(
        items = items,
        selectedIndex = selectedIndex,
        onItemSelected = onItemSelected,
        itemLabel = { it },
        modifier = modifier
    )
}
