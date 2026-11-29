package com.example.silo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing

/**
 * Branded SnackbarHost for Silo adhering to the design-2 design system (.mn-toast).
 *
 * Renders toast/snackbar notifications using [SiloColors.Raised] background,
 * [SiloColors.Border] border, 12dp rounded corners, [SiloColors.TextPrimary] message text,
 * a leading [SiloColors.Accent] dot, and an optional [SiloColors.Accent] action button.
 */
@Composable
fun SiloSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
        snackbar = { data ->
            SiloSnackbar(snackbarData = data)
        }
    )
}

/**
 * Branded snackbar composable representing a single .mn-toast element.
 */
@Composable
fun SiloSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.padding(SiloSpacing.md),
        color = SiloColors.Raised,
        shape = SiloShapes.Card,
        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloSpacing.lg, vertical = SiloSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(SiloSpacing.sm)
                    .clip(CircleShape)
                    .background(SiloColors.Accent)
            )

            Spacer(modifier = Modifier.width(SiloSpacing.md))

            Text(
                text = snackbarData.visuals.message,
                color = SiloColors.TextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )

            snackbarData.visuals.actionLabel?.let { actionLabel ->
                Spacer(modifier = Modifier.width(SiloSpacing.sm))
                TextButton(
                    onClick = { snackbarData.performAction() },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = SiloColors.Accent
                    )
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
