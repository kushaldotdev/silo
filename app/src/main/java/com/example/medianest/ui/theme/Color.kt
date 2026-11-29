package com.example.medianest.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Complete color palette contract for a MediaNest theme.
 *
 * All colors across the entire app are driven by [MediaNestColors.activePalette].
 * Changing that single variable (or picking a [MediaNestThemeOption] in Settings)
 * updates every surface, border, text role, and accent uniformly.
 */
@Immutable
data class MediaNestPalette(
    val background: Color,
    val navigationBar: Color,
    val card: Color,
    val raised: Color,
    val thumbnailPlaceholder: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentDeep: Color,
    val navigationActive: Color,
    val success: Color,
    val destructive: Color,
    val youTubeRed: Color,
    val progressTrack: Color,
    val progressVideo: Color,
    val progressAudio: Color,
    val progressMerge: Color,
    val playerSurface: Color,
    val onAccent: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val scrim: Color,
    val overlay: Color,
    val noteBoxBgWarning: Color = Color(0x14EAB308),
    val noteBoxBgSuccess: Color = Color(0x1422C55E),
    val noteBoxBgStandard: Color = Color(0x08FFFFFF),
    val noteBoxBorderWarning: Color = Color(0x40EAB308),
    val noteBoxBorderSuccess: Color = Color(0x4022C55E),
    val noteBoxTextWarning: Color = Color(0xFFEAB308),
    val noteBoxTextSuccess: Color = Color(0xFF22C55E),
)

/**
 * Curated dark theme palettes selectable from Settings.
 */
enum class MediaNestThemeOption(
    val id: String,
    val displayName: String,
    val description: String,
    val palette: MediaNestPalette
) {
    ROSEWOOD(
        id = "rosewood",
        displayName = "Rosewood",
        description = "Original deep burgundy surfaces with soft rose accent",
        palette = MediaNestPalette(
            background = Color(0xFF120B0E),
            navigationBar = Color(0xFF241417),
            card = Color(0xFF2A1A1F),
            raised = Color(0xFF382027),
            thumbnailPlaceholder = Color(0xFF4A3A40),
            border = Color(0xFF4B2B33),
            textPrimary = Color(0xFFFFF7F8),
            textSecondary = Color(0xFFC8AEB4),
            accent = Color(0xFFFFB1B6),
            accentDeep = Color(0xFF8F1D2C),
            navigationActive = Color(0xFF682B38),
            success = Color(0xFF67D98A),
            destructive = Color(0xFFEA4A59),
            youTubeRed = Color(0xFFD21F31),
            progressTrack = Color(0xFF54333C),
            progressVideo = Color(0xFFFFB1B6),
            progressAudio = Color(0xFFFF9800),
            progressMerge = Color(0xFF67D98A),
            playerSurface = Color(0xFF090506),
            onAccent = Color(0xFF3A0B12),
            glass = Color(0x9E2A1A1F),
            glassStrong = Color(0xB8382027),
            glassBorder = Color(0x24FFB7BF),
            scrim = Color(0x9E090506),
            overlay = Color(0x80090506),
        )
    ),
    GRAPHITE_CORAL(
        id = "graphite_coral",
        displayName = "Graphite Coral",
        description = "Neutral graphite surfaces with crisp coral accent",
        palette = MediaNestPalette(
            background = Color(0xFF141415),
            navigationBar = Color(0xFF0F0F10),
            card = Color(0xFF19191B),
            raised = Color(0xFF232325),
            thumbnailPlaceholder = Color(0xFF2C2C30),
            border = Color(0xFF2E2E32),
            textPrimary = Color(0xFFEDEDED),
            textSecondary = Color(0xFFA1A1A6),
            accent = Color(0xFFFF5C5C),
            accentDeep = Color(0xFFC23030),
            navigationActive = Color(0xFF2E1E1F),
            success = Color(0xFF4CC38A),
            destructive = Color(0xFFE5484D),
            youTubeRed = Color(0xFFE5484D),
            progressTrack = Color(0xFF323236),
            progressVideo = Color(0xFFFF5C5C),
            progressAudio = Color(0xFFF5A623),
            progressMerge = Color(0xFF4CC38A),
            playerSurface = Color(0xFF09090A),
            onAccent = Color(0xFF140707),
            glass = Color(0x9E19191B),
            glassStrong = Color(0xB8232325),
            glassBorder = Color(0x18FFFFFF),
            scrim = Color(0x9E09090A),
            overlay = Color(0x8009090A),
        )
    ),
    GRAPHITE_AMBER(
        id = "graphite_amber",
        displayName = "Graphite Amber",
        description = "Neutral studio graphite with warm amber highlights",
        palette = MediaNestPalette(
            background = Color(0xFF141415),
            navigationBar = Color(0xFF0F0F10),
            card = Color(0xFF19191B),
            raised = Color(0xFF232325),
            thumbnailPlaceholder = Color(0xFF2C2C30),
            border = Color(0xFF2E2E32),
            textPrimary = Color(0xFFEDEDED),
            textSecondary = Color(0xFFA1A1A6),
            accent = Color(0xFFF5A623),
            accentDeep = Color(0xFF7A4E08),
            navigationActive = Color(0xFF2C261B),
            success = Color(0xFF4CC38A),
            destructive = Color(0xFFE5484D),
            youTubeRed = Color(0xFFE5484D),
            progressTrack = Color(0xFF323236),
            progressVideo = Color(0xFFF5A623),
            progressAudio = Color(0xFFFFB84D),
            progressMerge = Color(0xFF4CC38A),
            playerSurface = Color(0xFF09090A),
            onAccent = Color(0xFF1A1204),
            glass = Color(0x9E19191B),
            glassStrong = Color(0xB8232325),
            glassBorder = Color(0x18FFFFFF),
            scrim = Color(0x9E09090A),
            overlay = Color(0x8009090A),
        )
    ),
    INK_TEAL(
        id = "ink_teal",
        displayName = "Ink Teal",
        description = "Deep slate-ink surfaces with vivid teal accent",
        palette = MediaNestPalette(
            background = Color(0xFF0B0D14),
            navigationBar = Color(0xFF07080D),
            card = Color(0xFF11141C),
            raised = Color(0xFF1A1E28),
            thumbnailPlaceholder = Color(0xFF242A38),
            border = Color(0xFF252B3B),
            textPrimary = Color(0xFFEEF0F5),
            textSecondary = Color(0xFFA3A9B8),
            accent = Color(0xFF2DD4BF),
            accentDeep = Color(0xFF115E59),
            navigationActive = Color(0xFF152A2C),
            success = Color(0xFF4CC38A),
            destructive = Color(0xFFE5484D),
            youTubeRed = Color(0xFFE5484D),
            progressTrack = Color(0xFF262C3A),
            progressVideo = Color(0xFF2DD4BF),
            progressAudio = Color(0xFFF5A623),
            progressMerge = Color(0xFF4CC38A),
            playerSurface = Color(0xFF05060A),
            onAccent = Color(0xFF051C19),
            glass = Color(0x9E11141C),
            glassStrong = Color(0xB81A1E28),
            glassBorder = Color(0x18EEF0F5),
            scrim = Color(0x9E05060A),
            overlay = Color(0x8005060A),
        )
    ),
    INK_SKY(
        id = "ink_sky",
        displayName = "Ink Sky",
        description = "Deep slate-ink surfaces with clear sky blue",
        palette = MediaNestPalette(
            background = Color(0xFF0B0D14),
            navigationBar = Color(0xFF07080D),
            card = Color(0xFF11141C),
            raised = Color(0xFF1A1E28),
            thumbnailPlaceholder = Color(0xFF242A38),
            border = Color(0xFF252B3B),
            textPrimary = Color(0xFFEEF0F5),
            textSecondary = Color(0xFFA3A9B8),
            accent = Color(0xFF38BDF8),
            accentDeep = Color(0xFF0C4A6E),
            navigationActive = Color(0xFF162738),
            success = Color(0xFF4CC38A),
            destructive = Color(0xFFE5484D),
            youTubeRed = Color(0xFFE5484D),
            progressTrack = Color(0xFF262C3A),
            progressVideo = Color(0xFF38BDF8),
            progressAudio = Color(0xFFF5A623),
            progressMerge = Color(0xFF4CC38A),
            playerSurface = Color(0xFF05060A),
            onAccent = Color(0xFF051724),
            glass = Color(0x9E11141C),
            glassStrong = Color(0xB81A1E28),
            glassBorder = Color(0x18EEF0F5),
            scrim = Color(0x9E05060A),
            overlay = Color(0x8005060A),
        )
    ),
    WARM_EMBER(
        id = "warm_ember",
        displayName = "Warm Ember",
        description = "Warm charcoal surfaces with ember orange accent",
        palette = MediaNestPalette(
            background = Color(0xFF161513),
            navigationBar = Color(0xFF12110F),
            card = Color(0xFF1C1A18),
            raised = Color(0xFF262421),
            thumbnailPlaceholder = Color(0xFF33302B),
            border = Color(0xFF34302B),
            textPrimary = Color(0xFFEFE9DE),
            textSecondary = Color(0xFFAAA398),
            accent = Color(0xFFFB923C),
            accentDeep = Color(0xFF9A3412),
            navigationActive = Color(0xFF30231B),
            success = Color(0xFF4CC38A),
            destructive = Color(0xFFE5484D),
            youTubeRed = Color(0xFFE5484D),
            progressTrack = Color(0xFF36322D),
            progressVideo = Color(0xFFFB923C),
            progressAudio = Color(0xFFFACC15),
            progressMerge = Color(0xFF4CC38A),
            playerSurface = Color(0xFF0A0908),
            onAccent = Color(0xFF230E03),
            glass = Color(0x9E1C1A18),
            glassStrong = Color(0xB8262421),
            glassBorder = Color(0x18EFE9DE),
            scrim = Color(0x9E0A0908),
            overlay = Color(0x800A0908),
        )
    ),
    OBSIDIAN_SAGE(
        id = "obsidian_sage",
        displayName = "Obsidian Sage",
        description = "Neutral graphite with calm botanical sage accent",
        palette = MediaNestPalette(
            background = Color(0xFF141415),
            navigationBar = Color(0xFF0F0F10),
            card = Color(0xFF19191B),
            raised = Color(0xFF232325),
            thumbnailPlaceholder = Color(0xFF2C2C30),
            border = Color(0xFF2E2E32),
            textPrimary = Color(0xFFEDEDED),
            textSecondary = Color(0xFFA1A1A6),
            accent = Color(0xFF6EE7B7),
            accentDeep = Color(0xFF166534),
            navigationActive = Color(0xFF192B24),
            success = Color(0xFF4CC38A),
            destructive = Color(0xFFE5484D),
            youTubeRed = Color(0xFFE5484D),
            progressTrack = Color(0xFF323236),
            progressVideo = Color(0xFF6EE7B7),
            progressAudio = Color(0xFFF5A623),
            progressMerge = Color(0xFF4CC38A),
            playerSurface = Color(0xFF09090A),
            onAccent = Color(0xFF062015),
            glass = Color(0x9E19191B),
            glassStrong = Color(0xB8232325),
            glassBorder = Color(0x18FFFFFF),
            scrim = Color(0x9E09090A),
            overlay = Color(0x8009090A),
        )
    );

    companion object {
        val Default = GRAPHITE_CORAL

        fun fromId(id: String?): MediaNestThemeOption =
            entries.firstOrNull { it.id == id } ?: Default
    }
}

/**
 * Single reactive color controller for the entire app.
 *
 * Every `MediaNestColors.*` property reads from [activePalette], so updating
 * [activePalette] (or selecting a theme in [MediaNestTheme]) recomposes the
 * whole UI immediately.
 */
object MediaNestColors {
    var activePalette: MediaNestPalette by mutableStateOf(MediaNestThemeOption.Default.palette)

    val Background: Color get() = activePalette.background
    val NavigationBar: Color get() = activePalette.navigationBar
    val Card: Color get() = activePalette.card
    val Raised: Color get() = activePalette.raised
    val ThumbnailPlaceholder: Color get() = activePalette.thumbnailPlaceholder
    val Border: Color get() = activePalette.border
    val TextPrimary: Color get() = activePalette.textPrimary
    val TextSecondary: Color get() = activePalette.textSecondary
    val Accent: Color get() = activePalette.accent
    val AccentDeep: Color get() = activePalette.accentDeep
    val NavigationActive: Color get() = activePalette.navigationActive
    val Success: Color get() = activePalette.success
    val Destructive: Color get() = activePalette.destructive
    val YouTubeRed: Color get() = activePalette.youTubeRed
    val ProgressTrack: Color get() = activePalette.progressTrack
    val ProgressVideo: Color get() = activePalette.progressVideo
    val ProgressAudio: Color get() = activePalette.progressAudio
    val ProgressMerge: Color get() = activePalette.progressMerge
    val PlayerSurface: Color get() = activePalette.playerSurface
    val OnAccent: Color get() = activePalette.onAccent
    val AudioDownload: Color get() = activePalette.progressAudio

    val Glass: Color get() = activePalette.glass
    val GlassStrong: Color get() = activePalette.glassStrong
    val GlassBorder: Color get() = activePalette.glassBorder
    val Scrim: Color get() = activePalette.scrim
    val Overlay: Color get() = activePalette.overlay

    val NoteBoxBgWarning: Color get() = activePalette.noteBoxBgWarning
    val NoteBoxBgSuccess: Color get() = activePalette.noteBoxBgSuccess
    val NoteBoxBgStandard: Color get() = activePalette.noteBoxBgStandard
    val NoteBoxBorderWarning: Color get() = activePalette.noteBoxBorderWarning
    val NoteBoxBorderSuccess: Color get() = activePalette.noteBoxBorderSuccess
    val NoteBoxTextWarning: Color get() = activePalette.noteBoxTextWarning
    val NoteBoxTextSuccess: Color get() = activePalette.noteBoxTextSuccess
}

object MediaNestSemanticColors {
    val Surface: Color get() = MediaNestColors.Card
    val ElevatedSurface: Color get() = MediaNestColors.Raised
    val PrimaryAction: Color get() = MediaNestColors.Accent
    val Selected: Color get() = MediaNestColors.AccentDeep
    val ActiveNavigation: Color get() = MediaNestColors.NavigationActive
    val Error: Color get() = MediaNestColors.Destructive
    val Completed: Color get() = MediaNestColors.Success
    val Track: Color get() = MediaNestColors.ProgressTrack
}

val LocalMediaNestColors = staticCompositionLocalOf { MediaNestColors }
val LocalMediaNestTheme = staticCompositionLocalOf { MediaNestThemeOption.Default }
