package com.example.medianest.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Unslop 4dp spacing scale and semantic layout tokens.
 *
 * All margins, paddings, gaps, and fixed sizes sit on the 4dp grid
 * (with 2dp reserved strictly for micro-nudges inside compact controls).
 */
object MediaNestSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val section = 40.dp
    val hero = 48.dp

    // Semantic layout tokens
    val ScreenHorizontal = lg      // 16.dp
    val ScreenVertical = lg        // 16.dp
    val CardPadding = lg           // 16.dp
    val CardPaddingCompact = md    // 12.dp
    val CardPaddingFeatured = xl   // 20.dp
    val SectionGap = xxl           // 24.dp — between distinct sections
    val GroupGap = lg              // 16.dp — between groups / cards
    val ItemGap = sm               // 8.dp  — between related rows in a list
    val InlineGap = sm             // 8.dp  — between icon and label
    val ControlHorizontal = lg     // 16.dp
    val ControlVertical = md       // 12.dp
    val ListBottomClearance = 96.dp
}

/**
 * Standardized component dimensions on the 4dp grid.
 */
object MediaNestSizes {
    val RowCompact = 32.dp
    val RowDefault = 36.dp
    val RowTouch = 48.dp
    val ButtonCompact = 36.dp
    val ButtonDefault = 44.dp
    val ButtonHero = 48.dp
    val TopBarHeight = 56.dp
    val BottomNavHeight = 64.dp
    val IconBox = 24.dp
    val Hairline = 1.dp
}

/**
 * Standardized icon sizes across the app.
 */
object MediaNestIconSize {
    val Small = 16.dp
    val Default = 18.dp
    val Action = 20.dp
    val Nav = 24.dp
    val EmptyState = 48.dp
}

/**
 * Single easing curve and duration tokens for motion.
 */
object MediaNestMotion {
    val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val DurationFast = 150
    const val DurationMedium = 200
    const val DurationSlow = 350
    const val StaggerMs = 48
    const val PressScale = 0.97f
}

val LocalMediaNestSpacing = staticCompositionLocalOf { MediaNestSpacing }
val LocalMediaNestSizes = staticCompositionLocalOf { MediaNestSizes }
val LocalMediaNestIconSize = staticCompositionLocalOf { MediaNestIconSize }
