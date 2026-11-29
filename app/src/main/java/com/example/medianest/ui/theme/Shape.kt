package com.example.medianest.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object MediaNestShapes {
    val Keycap = RoundedCornerShape(4.dp)
    val Chip = RoundedCornerShape(8.dp)
    val Control = RoundedCornerShape(8.dp)
    val Card = RoundedCornerShape(12.dp)
    val Hero = RoundedCornerShape(16.dp)
    val Panel = RoundedCornerShape(20.dp)
    val Sheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(20.dp)
    )
}

val Shapes = MediaNestShapes.shapes
