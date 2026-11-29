package com.example.silo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.silo.R
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes

/**
 * Displays a channel avatar or playlist cover with a meaningful local fallback
 * (initial letter or local vector icon) whenever artwork is unavailable offline.
 */
@Composable
fun ChannelOrPlaylistAvatar(
    model: String?,
    name: String,
    isPlaylist: Boolean = false,
    size: Dp = 52.dp,
    shape: Shape = if (isPlaylist) SiloShapes.Chip else CircleShape,
    modifier: Modifier = Modifier
) {
    val avatarFallback: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SiloColors.PlayerSurface)
                .border(SiloSizes.Hairline, SiloColors.Border, shape),
            contentAlignment = Alignment.Center
        ) {
            val initial = name.trim().firstOrNull()?.takeIf { it.isLetterOrDigit() }?.uppercaseChar()
            if (!isPlaylist && initial != null) {
                Text(
                    text = initial.toString(),
                    color = SiloColors.Accent,
                    fontSize = (size.value * 0.4f).sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Icon(
                    painter = painterResource(
                        if (isPlaylist) R.drawable.ic_mn_playlist else R.drawable.ic_mn_channel
                    ),
                    contentDescription = name,
                    tint = SiloColors.Accent,
                    modifier = Modifier.size(size * 0.5f)
                )
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(SiloColors.PlayerSurface),
        contentAlignment = Alignment.Center
    ) {
        if (model.isNullOrBlank()) {
            avatarFallback()
        } else {
            SubcomposeAsyncImage(
                model = model,
                contentDescription = name,
                loading = { avatarFallback() },
                error = { avatarFallback() },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
