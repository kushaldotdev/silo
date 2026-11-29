package com.example.silo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.silo.R
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.SiloTheme

/**
 * Visual styling variants for [MnNoteBox] callout containers per design-2 specification.
 */
enum class NoteBoxVariant {
    STANDARD,
    WARNING,
    SUCCESS
}

/**
 * Structured callout container (.mn-note-box) with an icon, title header, and supporting content.
 *
 * @param title Header title text.
 * @param modifier Modifier for the root container.
 * @param variant Visual variant determining colors and default icon (STANDARD, WARNING, SUCCESS).
 * @param iconPainter Optional custom icon painter. If null, a variant-appropriate icon is used.
 * @param content Composable column content rendered below the header.
 */
@Composable
fun MnNoteBox(
    title: String,
    modifier: Modifier = Modifier,
    variant: NoteBoxVariant = NoteBoxVariant.STANDARD,
    iconPainter: Painter? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val backgroundColor = when (variant) {
        NoteBoxVariant.STANDARD -> SiloColors.NoteBoxBgStandard
        NoteBoxVariant.WARNING -> SiloColors.NoteBoxBgWarning
        NoteBoxVariant.SUCCESS -> SiloColors.NoteBoxBgSuccess
    }

    val borderColor = when (variant) {
        NoteBoxVariant.STANDARD -> SiloColors.Border
        NoteBoxVariant.WARNING -> SiloColors.NoteBoxBorderWarning
        NoteBoxVariant.SUCCESS -> SiloColors.NoteBoxBorderSuccess
    }

    val headerColor = when (variant) {
        NoteBoxVariant.STANDARD -> SiloColors.Accent
        NoteBoxVariant.WARNING -> SiloColors.NoteBoxTextWarning
        NoteBoxVariant.SUCCESS -> SiloColors.NoteBoxTextSuccess
    }

    val effectiveIconPainter = iconPainter ?: when (variant) {
        NoteBoxVariant.STANDARD -> painterResource(R.drawable.ic_mn_info)
        NoteBoxVariant.WARNING -> painterResource(R.drawable.ic_mn_warning)
        NoteBoxVariant.SUCCESS -> painterResource(R.drawable.ic_mn_check_circle)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SiloShapes.Card,
        color = backgroundColor,
        border = BorderStroke(SiloSizes.Hairline, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloSpacing.lg, vertical = SiloSpacing.md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.InlineGap)
            ) {
                Icon(
                    painter = effectiveIconPainter,
                    contentDescription = null,
                    modifier = Modifier.size(SiloIconSize.Small),
                    tint = headerColor
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = headerColor
                    )
                )
            }

            Spacer(modifier = Modifier.height(SiloSpacing.xs))

            val contentTextStyle = MaterialTheme.typography.labelSmall.copy(
                color = SiloColors.TextSecondary
            )

            CompositionLocalProvider(LocalTextStyle provides contentTextStyle) {
                content()
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun MnNoteBoxStandardPreview() {
    SiloTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            MnNoteBox(
                title = "Library Storage Info",
                variant = NoteBoxVariant.STANDARD
            ) {
                Text("Media files are stored securely in internal app storage. SAF exports can be configured in preferences.")
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun MnNoteBoxWarningPreview() {
    SiloTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            MnNoteBox(
                title = "Network Metered",
                variant = NoteBoxVariant.WARNING
            ) {
                Text("Background downloading paused while connected to a metered Wi-Fi network.")
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF120B0E)
@Composable
private fun MnNoteBoxSuccessPreview() {
    SiloTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            MnNoteBox(
                title = "Sync Complete",
                variant = NoteBoxVariant.SUCCESS
            ) {
                Text("All 42 collection items synchronized successfully with your remote instance.")
            }
        }
    }
}
