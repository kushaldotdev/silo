package com.example.medianest.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.medianest.ui.theme.MediaNestColors
import com.example.medianest.ui.theme.MediaNestSpacing

/**
 * Displays a full-width banner/cover image at its natural uncropped height once loaded,
 * using a fixed-height placeholder only while loading or on error so it doesn't collapse to 0dp.
 */
@Composable
fun FullWidthBanner(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    placeholderHeight: Dp = 160.dp
) {
    SubcomposeAsyncImage(
        model = model,
        contentDescription = contentDescription,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(placeholderHeight),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(MediaNestSpacing.xxxl),
                    color = MediaNestColors.Accent,
                    strokeWidth = 3.dp
                )
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(placeholderHeight)
                    .background(MediaNestColors.ThumbnailPlaceholder)
            )
        },
        contentScale = ContentScale.FillWidth,
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .clip(RoundedCornerShape(cornerRadius))
            .background(MediaNestColors.PlayerSurface)
    )
}
