package com.example.silo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.silo.R
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.SiloTheme

/**
 * Single-category sort trigger pill button per design-2 specification §5.6.
 * Displays sort direction arrow icon and active category label.
 *
 * @param categoryLabel Label of currently active sort category (e.g., "Date", "Name", "Duration").
 * @param ascending True if sorting ascending (arrow up), false for descending (arrow down).
 * @param onClick Callback invoked when the pill is tapped to toggle sort order or open sort sheet.
 * @param modifier Root layout modifier.
 */
@Composable
fun SortPill(
    categoryLabel: String,
    ascending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(999.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = shape,
        color = SiloColors.Card,
        contentColor = SiloColors.TextPrimary,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
        modifier = modifier
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
        ) {
            Icon(
                painter = painterResource(
                    if (ascending) R.drawable.ic_mn_arrow_up else R.drawable.ic_mn_arrow_down
                ),
                contentDescription = if (ascending) "Sort ascending" else "Sort descending",
                modifier = Modifier.size(SiloIconSize.Small),
                tint = SiloColors.Accent
            )
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = SiloColors.TextPrimary
                )
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun SortPillDescendingPreview() {
    SiloTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            SortPill(
                categoryLabel = "Date",
                ascending = false,
                onClick = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun SortPillAscendingPreview() {
    SiloTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            SortPill(
                categoryLabel = "Duration",
                ascending = true,
                onClick = {}
            )
        }
    }
}
