package com.example.medianest.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private fun buildDarkColorScheme(palette: MediaNestPalette): ColorScheme = darkColorScheme(
    primary = palette.accent,
    onPrimary = palette.onAccent,
    primaryContainer = palette.accentDeep,
    onPrimaryContainer = palette.textPrimary,
    inversePrimary = palette.accentDeep,
    secondary = palette.textSecondary,
    onSecondary = palette.background,
    secondaryContainer = palette.navigationActive,
    onSecondaryContainer = palette.textPrimary,
    tertiary = palette.youTubeRed,
    onTertiary = palette.textPrimary,
    tertiaryContainer = palette.raised,
    onTertiaryContainer = palette.textPrimary,
    background = palette.background,
    onBackground = palette.textPrimary,
    surface = palette.card,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.raised,
    onSurfaceVariant = palette.textSecondary,
    surfaceTint = palette.accent,
    inverseSurface = palette.textPrimary,
    inverseOnSurface = palette.background,
    error = palette.destructive,
    onError = palette.textPrimary,
    errorContainer = Color(0xFF5C141C),
    onErrorContainer = palette.textPrimary,
    outline = palette.border,
    outlineVariant = palette.border,
    scrim = Color(0xFF000000)
)

@Composable
fun MediaNestTheme(
    themeOption: MediaNestThemeOption = MediaNestThemeOption.Default,
    content: @Composable () -> Unit
) {
    MediaNestColors.activePalette = themeOption.palette
    val colorScheme = buildDarkColorScheme(themeOption.palette)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            findActivity(view.context)?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(
        LocalMediaNestColors provides MediaNestColors,
        LocalMediaNestTheme provides themeOption,
        LocalMediaNestSpacing provides MediaNestSpacing,
        LocalMediaNestSizes provides MediaNestSizes,
        LocalMediaNestIconSize provides MediaNestIconSize
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MediaNestTypography,
            shapes = MediaNestShapes.shapes,
            content = content
        )
    }
}

private tailrec fun findActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findActivity(context.baseContext)
    else -> null
}
