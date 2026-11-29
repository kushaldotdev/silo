package com.example.silo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes

/**
 * A reusable glassmorphism Card wrapper that applies standard background
 * and outline borders to maintain consistent styling across the application.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = SiloShapes.Card,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = SiloColors.Glass
            ),
            border = BorderStroke(
                SiloSizes.Hairline,
                SiloColors.GlassBorder
            ),
            onClick = onClick
        ) {
            content()
        }
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = SiloColors.Glass
            ),
            border = BorderStroke(
                SiloSizes.Hairline,
                SiloColors.GlassBorder
            )
        ) {
            content()
        }
    }
}
