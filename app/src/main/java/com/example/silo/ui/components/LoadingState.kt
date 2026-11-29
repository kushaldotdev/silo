package com.example.silo.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloSpacing

/**
 * Standard centered circular loading indicator for list & collection states.
 */
@Composable
fun LoadingState(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = SiloSpacing.xxxl),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(SiloSpacing.xxxl),
            color = SiloColors.Accent,
            strokeWidth = 3.dp
        )
    }
}
