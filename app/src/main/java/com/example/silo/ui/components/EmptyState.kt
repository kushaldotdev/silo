package com.example.silo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import com.example.silo.R
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.SiloTheme

/**
 * Standard Empty State component per Silo Design 2.0 specs (.mn-state).
 *
 * Characteristics:
 * - Icon container: Circular 72dp background with [SiloColors.Raised] (#382027)
 *   and 1px border with [SiloColors.Border] (#4B2B33)
 * - Icon: 32dp centered icon tinted [SiloColors.TextSecondary] or custom tint
 * - Title: [SiloColors.TextPrimary] (#FFF7F8), SemiBold, centered
 * - Message: [SiloColors.TextSecondary] (#C8AEB4), Normal, centered, max-width ~280dp
 * - Optional Action: [SiloButton] or custom action composable slot
 */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconContent: (@Composable () -> Unit)? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionVariant: SiloButtonVariant = SiloButtonVariant.Primary,
    actionIcon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
    iconBackgroundColor: Color = SiloColors.Raised,
    iconBorderColor: Color = SiloColors.Border,
    iconTint: Color = SiloColors.TextSecondary,
    iconContainerSize: Dp = 72.dp,
    iconSize: Dp = SiloIconSize.EmptyState
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SiloSpacing.xxl, vertical = SiloSpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Circular Icon Badge
        if (iconContent != null || icon != null) {
            Box(
                modifier = Modifier
                    .size(iconContainerSize)
                    .clip(CircleShape)
                    .background(iconBackgroundColor)
                    .border(SiloSizes.Hairline, iconBorderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (iconContent != null) {
                    iconContent()
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }

            Spacer(Modifier.height(SiloSpacing.lg))
        }

        // Title
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = SiloColors.TextPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(SiloSpacing.sm))

        // Body Message
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = SiloColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp)
        )

        // Action Slot / SiloButton
        if (action != null) {
            Spacer(Modifier.height(SiloSpacing.xl))
            action()
        } else if (actionText != null && onActionClick != null) {
            Spacer(Modifier.height(SiloSpacing.xl))
            SiloButton(
                text = actionText,
                onClick = onActionClick,
                variant = actionVariant,
                leadingIcon = if (actionIcon != null) {
                    {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = null,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                    }
                } else null
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Previews
// -----------------------------------------------------------------------------

@Preview(name = "Empty Library State", showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun EmptyLibraryPreview() {
    SiloTheme {
        EmptyState(
            title = "Library is Empty",
            message = "No downloaded media or collections found. Start exploring to save content for offline access.",
            iconContent = {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_video),
                    contentDescription = null,
                    tint = SiloColors.TextSecondary,
                    modifier = Modifier.size(32.dp)
                )
            },
            actionText = "Explore Media",
            onActionClick = {},
            actionVariant = SiloButtonVariant.Primary
        )
    }
}

@Preview(name = "Empty Downloads State", showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun EmptyDownloadsPreview() {
    SiloTheme {
        EmptyState(
            title = "No Active Downloads",
            message = "Your download queue is clear. Videos and audio will appear here while downloading.",
            iconContent = {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_download_done),
                    contentDescription = null,
                    tint = SiloColors.TextSecondary,
                    modifier = Modifier.size(32.dp)
                )
            },
            actionText = "Check Library",
            onActionClick = {},
            actionVariant = SiloButtonVariant.Secondary
        )
    }
}

@Preview(name = "No Search Results State", showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun EmptySearchPreview() {
    SiloTheme {
        EmptyState(
            title = "No Results Found",
            message = "We couldn't find anything matching your search. Try different keywords or check spelling.",
            iconContent = {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_search),
                    contentDescription = null,
                    tint = SiloColors.TextSecondary,
                    modifier = Modifier.size(32.dp)
                )
            },
            actionText = "Clear Search",
            onActionClick = {},
            actionVariant = SiloButtonVariant.Secondary
        )
    }
}
