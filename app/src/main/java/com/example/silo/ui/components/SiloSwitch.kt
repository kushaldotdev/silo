package com.example.silo.ui.components

import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloSpacing

/**
 * Universal Switch colors for Silo matching Design & Brand Guidelines:
 * - Checked: Deep Red accent track (SiloColors.AccentDeep) with white thumb (Color.White)
 * - Unchecked: Muted dark track (SiloColors.ProgressTrack) with white thumb (Color.White) and subtle border (SiloColors.Border)
 */
@Composable
fun siloSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedTrackColor = SiloColors.AccentDeep,
    checkedThumbColor = Color.White,
    checkedBorderColor = Color.Transparent,
    uncheckedTrackColor = SiloColors.ProgressTrack,
    uncheckedThumbColor = Color.White,
    uncheckedBorderColor = SiloColors.Border,
    disabledCheckedTrackColor = SiloColors.Border.copy(alpha = 0.4f),
    disabledUncheckedTrackColor = SiloColors.Border.copy(alpha = 0.4f),
    disabledCheckedThumbColor = SiloColors.TextSecondary.copy(alpha = 0.6f),
    disabledUncheckedThumbColor = SiloColors.TextSecondary.copy(alpha = 0.6f)
)

/**
 * Universal Silo Switch component.
 *
 * [label] is the accessible name announced for the switch ("Always Show Full Titles", not
 * "checkbox, unchecked"). Pass the same string the user sees next to the switch.
 */
@Composable
fun SiloSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier.scale(0.8f),
    enabled: Boolean = true,
    label: String? = null
) {
    // The name must sit on the switch node itself: the visible Text next to it is a sibling,
    // so screen readers otherwise announce only "checkbox, unchecked".
    val namedModifier = if (label == null) modifier else modifier.semantics { contentDescription = label }
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = namedModifier,
        enabled = enabled,
        colors = siloSwitchColors()
    )
}

@Composable
fun FullTitlesToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String = "Full titles",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = SiloColors.TextSecondary)
        Spacer(Modifier.width(SiloSpacing.xs))
        SiloSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            label = label
        )
    }
}
