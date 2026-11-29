package com.example.silo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.SiloTypography
import com.example.silo.ui.theme.tabular

/**
 * Visual variants for Silo buttons following Design 2.0 specifications.
 */
enum class SiloButtonVariant {
    /** High-emphasis primary action (Accent background, OnAccent text). */
    Primary,

    /** Secondary outlined action (Transparent background, Border stroke, Accent text). */
    Secondary,

    /** Deep accent action (AccentDeep background, TextPrimary text). */
    Deep,

    /** Ghost/subtle action (Transparent background, TextSecondary text). */
    Ghost,

    /** Outlined destructive action (Transparent background, Destructive border and text). */
    Danger,

    /** Solid destructive action (Destructive background, White text). */
    DangerSolid
}

/**
 * Sizing options for Silo buttons.
 */
enum class SiloButtonSize(
    val minHeight: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val textStyle: TextStyle,
    val defaultShape: Shape,
    val iconSize: Dp,
    val iconSpacing: Dp
) {
    /** Standard button size: min-height 44dp, 16dp horizontal padding. */
    Standard(
        minHeight = SiloSizes.ButtonDefault,
        horizontalPadding = SiloSpacing.lg,
        verticalPadding = 0.dp,
        textStyle = SiloTypography.labelLarge.copy(
            fontWeight = FontWeight.SemiBold
        ),
        defaultShape = SiloShapes.Panel,
        iconSize = SiloIconSize.Default,
        iconSpacing = SiloSpacing.InlineGap
    ),

    /** Small button size: min-height 32dp, 12dp horizontal padding, pill shape. */
    Small(
        minHeight = SiloSizes.RowCompact,
        horizontalPadding = SiloSpacing.md,
        verticalPadding = 0.dp,
        textStyle = SiloTypography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold
        ),
        defaultShape = CircleShape,
        iconSize = SiloIconSize.Small,
        iconSpacing = SiloSpacing.InlineGap
    ),

    /** Extra-small button size: min-height 28dp, 12dp horizontal padding, pill shape. */
    ExtraSmall(
        minHeight = 28.dp,
        horizontalPadding = SiloSpacing.md,
        verticalPadding = 0.dp,
        textStyle = SiloTypography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold
        ),
        defaultShape = CircleShape,
        iconSize = SiloIconSize.Small,
        iconSpacing = SiloSpacing.xs
    )
}

/**
 * Visual sizing options for Silo icon buttons.
 * All sizes maintain at least a 48dp accessible touch target.
 */
enum class SiloIconButtonSize(
    val visualSize: Dp,
    val iconSize: Dp
) {
    /** Standard icon button (40dp visual target, 20dp icon). */
    Standard(visualSize = 40.dp, iconSize = SiloIconSize.Action),

    /** Small icon button (32dp visual target, 16dp icon). */
    Small(visualSize = SiloSizes.RowCompact, iconSize = SiloIconSize.Small),

    /** Extra-small icon button (24dp visual target, 16dp icon). */
    ExtraSmall(visualSize = SiloSizes.IconBox, iconSize = SiloIconSize.Small)
}

/**
 * Primary Silo button component supporting all Design 2.0 variants and sizes.
 */
@Composable
fun SiloButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: SiloButtonVariant = SiloButtonVariant.Primary,
    size: SiloButtonSize = SiloButtonSize.Standard,
    enabled: Boolean = true,
    shape: Shape? = null,
    contentPadding: PaddingValues? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    fullWidth: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val containerColor = when (variant) {
        SiloButtonVariant.Primary -> SiloColors.Accent
        SiloButtonVariant.Secondary -> Color.Transparent
        SiloButtonVariant.Deep -> SiloColors.AccentDeep
        SiloButtonVariant.Ghost -> Color.Transparent
        SiloButtonVariant.Danger -> Color.Transparent
        SiloButtonVariant.DangerSolid -> SiloColors.Destructive
    }

    val contentColor = when (variant) {
        SiloButtonVariant.Primary -> SiloColors.OnAccent
        SiloButtonVariant.Secondary -> SiloColors.Accent
        SiloButtonVariant.Deep -> SiloColors.TextPrimary
        SiloButtonVariant.Ghost -> SiloColors.TextSecondary
        SiloButtonVariant.Danger -> SiloColors.Destructive
        SiloButtonVariant.DangerSolid -> Color.White
    }

    val disabledContainerColor = when (variant) {
        SiloButtonVariant.Primary -> SiloColors.Accent.copy(alpha = 0.45f)
        SiloButtonVariant.Secondary -> Color.Transparent
        SiloButtonVariant.Deep -> SiloColors.AccentDeep.copy(alpha = 0.45f)
        SiloButtonVariant.Ghost -> Color.Transparent
        SiloButtonVariant.Danger -> Color.Transparent
        SiloButtonVariant.DangerSolid -> SiloColors.Destructive.copy(alpha = 0.45f)
    }

    val disabledContentColor = when (variant) {
        SiloButtonVariant.Primary -> SiloColors.OnAccent.copy(alpha = 0.45f)
        SiloButtonVariant.Secondary -> SiloColors.Accent.copy(alpha = 0.45f)
        SiloButtonVariant.Deep -> SiloColors.TextPrimary.copy(alpha = 0.45f)
        SiloButtonVariant.Ghost -> SiloColors.TextSecondary.copy(alpha = 0.45f)
        SiloButtonVariant.Danger -> SiloColors.Destructive.copy(alpha = 0.45f)
        SiloButtonVariant.DangerSolid -> Color.White.copy(alpha = 0.45f)
    }

    val border: BorderStroke? = when (variant) {
        SiloButtonVariant.Secondary -> {
            val borderColor = if (enabled) SiloColors.Border else SiloColors.Border.copy(alpha = 0.45f)
            BorderStroke(1.5.dp, borderColor)
        }
        SiloButtonVariant.Danger -> {
            val borderColor = if (enabled) SiloColors.Destructive else SiloColors.Destructive.copy(alpha = 0.45f)
            BorderStroke(1.5.dp, borderColor)
        }
        else -> null
    }

    val buttonShape = shape ?: size.defaultShape
    val padding = contentPadding ?: PaddingValues(
        horizontal = size.horizontalPadding,
        vertical = size.verticalPadding
    )

    Button(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = size.minHeight)
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier),
        enabled = enabled,
        shape = buttonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = disabledContainerColor,
            disabledContentColor = disabledContentColor
        ),
        elevation = null,
        border = border,
        contentPadding = padding
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(size.iconSpacing))
            }

            content()

            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(size.iconSpacing))
                trailingIcon()
            }
        }
    }
}

/**
 * Text-based overload for [SiloButton].
 */
@Composable
fun SiloButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: SiloButtonVariant = SiloButtonVariant.Primary,
    size: SiloButtonSize = SiloButtonSize.Standard,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape? = null,
    contentPadding: PaddingValues? = null,
    fullWidth: Boolean = false
) {
    SiloButton(
        onClick = onClick,
        modifier = modifier,
        variant = variant,
        size = size,
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        fullWidth = fullWidth
    ) {
        Text(
            text = text,
            style = size.textStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Icon button for Silo with 48dp minimum accessible touch target and ripple effect.
 *
 * @param onClick Invoked when button is pressed.
 * @param modifier Custom modifier.
 * @param size Visual size of the button (Standard: 40dp, Small: 32dp, ExtraSmall: 24dp).
 * @param enabled Whether the button responds to interaction.
 * @param tint Color tint applied to the icon.
 * @param containerColor Optional background fill for the button surface.
 * @param badgeText Optional badge count / text displayed at the top-right corner.
 * @param showBadge Whether to display an uncounted indicator badge.
 * @param contentDescription Accessibility description for the action.
 * @param icon Composable icon content.
 */
@Composable
fun SiloIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: SiloIconButtonSize = SiloIconButtonSize.Standard,
    enabled: Boolean = true,
    tint: Color = SiloColors.TextSecondary,
    containerColor: Color = Color.Transparent,
    badgeText: String? = null,
    showBadge: Boolean = false,
    contentDescription: String? = null,
    icon: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val effectiveTint = if (enabled) tint else tint.copy(alpha = 0.45f)
    val effectiveContainer = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = SiloSizes.RowTouch, minHeight = SiloSizes.RowTouch)
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = (size.visualSize / 2) + SiloSpacing.xs),
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size.visualSize)
                .clip(CircleShape)
                .background(effectiveContainer),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides effectiveTint) {
                icon()
            }
        }

        // Badge indicator
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = SiloSpacing.xxs, y = -SiloSpacing.xxs)
                    .defaultMinSize(minWidth = SiloSpacing.lg, minHeight = SiloSpacing.lg)
                    .clip(CircleShape)
                    .background(SiloColors.Destructive)
                    .padding(horizontal = SiloSpacing.xs),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    style = SiloTypography.labelSmall.tabular().copy(
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 16.sp
                    ),
                    textAlign = TextAlign.Center
                )
            }
        } else if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 0.dp, y = 0.dp)
                    .size(SiloSpacing.sm)
                    .clip(CircleShape)
                    .background(SiloColors.Destructive)
            )
        }
    }
}

/**
 * ImageVector overload for [SiloIconButton].
 */
@Composable
fun SiloIconButton(
    imageVector: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: SiloIconButtonSize = SiloIconButtonSize.Standard,
    enabled: Boolean = true,
    tint: Color = SiloColors.TextSecondary,
    containerColor: Color = Color.Transparent,
    badgeText: String? = null,
    showBadge: Boolean = false
) {
    SiloIconButton(
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
        tint = tint,
        containerColor = containerColor,
        badgeText = badgeText,
        showBadge = showBadge,
        contentDescription = contentDescription
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            modifier = Modifier.size(size.iconSize)
        )
    }
}

/**
 * Silo Floating Action Button with pill radius, 52dp height, Accent background, and OnAccent content.
 */
@Composable
fun SiloFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color = SiloColors.Accent,
    contentColor: Color = SiloColors.OnAccent,
    elevation: FloatingActionButtonElevation = FloatingActionButtonDefaults.elevation(
        defaultElevation = SiloSpacing.xs,
        pressedElevation = SiloSpacing.sm
    )
) {
    if (text != null) {
        // Extended Pill FAB (height: 52dp)
        ExtendedFloatingActionButton(
            onClick = onClick,
            modifier = modifier
                .height(52.dp),
            shape = CircleShape,
            containerColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
            contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.45f),
            elevation = elevation,
            icon = {
                if (icon != null) {
                    icon()
                }
            },
            text = {
                Text(
                    text = text,
                    style = SiloTypography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        )
    } else {
        // Standard Pill FAB (height: 52dp)
        FloatingActionButton(
            onClick = onClick,
            modifier = modifier
                .size(52.dp),
            shape = CircleShape,
            containerColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
            contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.45f),
            elevation = elevation
        ) {
            if (icon != null) {
                icon()
            }
        }
    }
}

/**
 * Convenience ImageVector overload for [SiloFloatingActionButton].
 */
@Composable
fun SiloFloatingActionButton(
    imageVector: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    enabled: Boolean = true,
    containerColor: Color = SiloColors.Accent,
    contentColor: Color = SiloColors.OnAccent
) {
    SiloFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        text = text,
        icon = {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(SiloIconSize.Nav)
            )
        },
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor
    )
}
