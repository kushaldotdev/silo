package com.example.silo.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloSpacing

@Composable
fun YoutubeSubscribeButton(
    isSubscribed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (isSubscribed) {
        SiloColors.AccentDeep
    } else {
        SiloColors.Accent
    }

    val contentColor = if (isSubscribed) {
        SiloColors.TextPrimary
    } else {
        SiloColors.OnAccent
    }

    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            contentColor = contentColor
        ),
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = SiloSpacing.lg, vertical = SiloSpacing.sm),
        modifier = modifier
    ) {
        Text(
            text = if (isSubscribed) "Subscribed" else "Subscribe",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}
