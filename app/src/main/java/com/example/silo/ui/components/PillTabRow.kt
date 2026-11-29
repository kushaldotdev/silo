package com.example.silo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
 * Generic horizontally-scrollable pill tab row for sub-tab navigation per design-2 specification.
 *
 * @param items List of tab items.
 * @param selected Currently selected tab item.
 * @param onSelect Callback invoked when a tab item is clicked.
 * @param label Function returning text label for an item.
 * @param iconRes Function returning optional drawable resource ID for an item.
 * @param modifier Root layout modifier.
 * @param contentPadding Padding applied around the horizontal row content.
 */
@Composable
fun <T> PillTabRow(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    iconRes: (T) -> Int? = { null },
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = SiloSpacing.lg, vertical = SiloSpacing.sm),
    scrollState: ScrollState = rememberScrollState()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(SiloSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            val pillBg = if (isSelected) SiloColors.AccentDeep else SiloColors.Card
            val contentColor = if (isSelected) SiloColors.TextPrimary else SiloColors.TextSecondary
            val border = if (isSelected) null else BorderStroke(SiloSizes.Hairline, SiloColors.Border)
            val iconDrawableRes = iconRes(item)
            val shape = RoundedCornerShape(999.dp)
            val interactionSource = remember { MutableInteractionSource() }

            Surface(
                shape = shape,
                color = pillBg,
                contentColor = contentColor,
                border = border,
                modifier = Modifier
                    .clip(shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true),
                        role = Role.Tab,
                        onClick = { onSelect(item) }
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
                ) {
                    if (iconDrawableRes != null && iconDrawableRes != 0) {
                        Icon(
                            painter = painterResource(iconDrawableRes),
                            contentDescription = null,
                            modifier = Modifier.size(SiloIconSize.Small),
                            tint = contentColor
                        )
                    }
                    Text(
                        text = label(item),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor
                        )
                    )
                }
            }
        }
    }
}

private enum class SampleTab(val label: String, val iconRes: Int) {
    HISTORY("History", R.drawable.ic_mn_history),
    WATCHED("Watched", R.drawable.ic_mn_watched),
    FOLDERS("Folders", R.drawable.ic_mn_folder),
    FAVORITES("Favorites", R.drawable.ic_mn_heart),
    PLAYLISTS("Playlists", R.drawable.ic_mn_playlist),
    CHANNELS("Channels", R.drawable.ic_mn_channel)
}

@Preview(showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun PillTabRowPreview() {
    SiloTheme {
        Box(modifier = Modifier.padding(vertical = 16.dp)) {
            PillTabRow(
                items = SampleTab.entries,
                selected = SampleTab.FOLDERS,
                onSelect = {},
                label = { it.label },
                iconRes = { it.iconRes }
            )
        }
    }
}
