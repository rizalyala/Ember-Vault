package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Reactive color palette for EmberVault's Calm Focus botanical editorial system.
 * Follows the 85 / 10 / 5 visual restraint ratio:
 *  - 85% quiet paper / deep charcoal-pine canvas
 *  - 10% tonal alabaster / moss slate structure
 *  - 5% restrained semantic accents (Forest Sage, Warm Clay, Muted Brick, Ochre)
 */
@Immutable
data class EmberPalette(
    val isDark: Boolean,
    // Surfaces
    val canvas: Color,
    val sidebar: Color,
    val card: Color,
    val elevated: Color,
    val hairline: Color,
    val outlineStrong: Color,
    // Primary Focus Accent (Forest Sage / Luminous Mist Sage)
    val primary: Color,
    val primaryInk: Color,
    val primaryContainer: Color,
    val onPrimary: Color,
    // Secondary Organizational Accent (Warm Clay / Soft Sand Clay)
    val secondary: Color,
    val secondaryContainer: Color,
    // Ink Hierarchy
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    // Semantic Status Hues
    val error: Color,
    val errorContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    // Graph Cluster Harmony
    val graphRoot: Color,
    val graphGuides: Color,
    val graphNotes: Color,
    val graphDaily: Color,
    val graphExtra: Color,
    val graphEdgeHighlight: Color,
    val graphEdgeSubtle: Color
) {
    fun toCssVariables(): MutableMap<String, String> = mutableMapOf(
        "--bg-primary" to canvas.toHexString(),
        "--bg-surface" to sidebar.toHexString(),
        "--bg-elevated" to card.toHexString(),
        "--border-subtle" to hairline.toHexString(),
        "--text-primary" to inkPrimary.toHexString(),
        "--text-secondary" to inkSecondary.toHexString(),
        "--text-muted" to inkMuted.toHexString(),
        "--accent-amber" to primary.toHexString(),
        "--accent-copper" to secondary.toHexString(),
        "--accent-sage" to success.toHexString(),
        "--accent-terracotta" to error.toHexString(),
        "--line-height" to "1.65",
        "--font-serif" to "serif",
        "--font-sans" to "sans",
        "--font-mono" to "mono"
    )
}

private fun Color.toHexString(): String {
    val rgb = toArgb() and 0x00FFFFFF
    return String.format("#%06X", rgb)
}

/** Light Mode — Calm Focus: Parchment & Forest Sage */
val LightEmberPalette = EmberPalette(
    isDark = false,
    canvas = Color(0xFFF7F4EE),             // Warm low-blue paper canvas
    sidebar = Color(0xFFEFEAE0),            // Stone alabaster drawer & subtle panels
    card = Color(0xFFE8E1D4),               // Warm linen tonal fill
    elevated = Color(0xFFFCFBF7),           // Soft ivory sheets, dialogs & floating pills
    hairline = Color(0xFFDCD4C6),           // Whisper-thin warm stone divider
    outlineStrong = Color(0xFFBEB3A0),      // Sandstone control outline
    primary = Color(0xFF2F6349),            // Forest sage primary focus (~7.0:1 w/ ivory)
    primaryInk = Color(0xFF1F4733),         // Deep sage high-contrast active text (~8.8:1)
    primaryContainer = Color(0xFFDFECE4),   // Pale sage wash
    onPrimary = Color(0xFFFAF9F5),          // Soft ivory on forest sage
    secondary = Color(0xFF9C5A3C),          // Warm clay for tags & gentle warmth
    secondaryContainer = Color(0xFFF2E5DC), // Soft clay wash
    inkPrimary = Color(0xFF1F241F),         // Deep moss charcoal (~14.5:1)
    inkSecondary = Color(0xFF4F564E),       // Slate bark secondary ink (~7.1:1)
    inkMuted = Color(0xFF686E65),           // Deep lichen metadata ink (~4.8:1)
    error = Color(0xFFA83E3B),              // Muted brick terracotta (~5.6:1)
    errorContainer = Color(0xFFF5E1DF),     // Soft blush wash
    success = Color(0xFF2F6349),            // Grounded forest sage connected/done
    successContainer = Color(0xFFDFECE4),   // Soft sage wash
    warning = Color(0xFF94621A),            // Warm ochre caution (~4.7:1)
    warningContainer = Color(0xFFF4E9D6),   // Soft honey wash
    graphRoot = Color(0xFF2F6349),          // Forest sage
    graphGuides = Color(0xFF9C5A3C),        // Warm clay
    graphNotes = Color(0xFF3F6B73),         // Calm teal-slate
    graphDaily = Color(0xFF7A6A58),         // Warm umber
    graphExtra = Color(0xFF8E5260),         // Muted rosewood
    graphEdgeHighlight = Color(0xFF7C8F82),
    graphEdgeSubtle = Color(0xFFD1C9B9)
)

/** Dark Mode — Quiet Sanctuary: Deep Moss & Warm Charcoal */
val DarkEmberPalette = EmberPalette(
    isDark = true,
    canvas = Color(0xFF161A17),             // Deep pine charcoal (low-glare, non-OLED harsh)
    sidebar = Color(0xFF1D221E),            // Moss slate sidebar & subtle surfaces
    card = Color(0xFF252B26),               // Soft forest card tonal fill
    elevated = Color(0xFF2C332D),           // Lifted pine dialogs, sheets & floating pills
    hairline = Color(0xFF343D36),           // Muted pine divider
    outlineStrong = Color(0xFF4B564D),      // Slate moss control outline
    primary = Color(0xFF7BB395),            // Luminous mist sage (~7.2:1 w/ dark ink)
    primaryInk = Color(0xFFB8E0C9),         // Bright mist sage high-contrast container ink
    primaryContainer = Color(0xFF233A2E),   // Deep sage wash
    onPrimary = Color(0xFF122018),          // Deep pine ink on mist sage
    secondary = Color(0xFFD49A7A),          // Soft sand clay for tags & warm cues
    secondaryContainer = Color(0xFF3A2B23), // Warm dark clay wash
    inkPrimary = Color(0xFFEAE6DC),         // Soft warm ivory (~13.8:1)
    inkSecondary = Color(0xFFB8B8AC),       // Sage stone secondary ink (~8.6:1)
    inkMuted = Color(0xFF8D948A),           // Lichen mist metadata ink (~5.4:1)
    error = Color(0xFFE07A75),              // Soft coral brick (~5.8:1)
    errorContainer = Color(0xFF3E2424),     // Deep muted brick wash
    success = Color(0xFF7BB395),            // Mist sage connected/done
    successContainer = Color(0xFF233A2E),   // Deep sage wash
    warning = Color(0xFFD9A75B),            // Soft honey ochre (~7.8:1)
    warningContainer = Color(0xFF3A301F),   // Deep ochre wash
    graphRoot = Color(0xFF7BB395),          // Mist sage
    graphGuides = Color(0xFFD49A7A),        // Soft sand clay
    graphNotes = Color(0xFF78ABB4),         // Calm slate teal
    graphDaily = Color(0xFFAFA08E),         // Warm light umber
    graphExtra = Color(0xFFC98B99),         // Soft rosewood
    graphEdgeHighlight = Color(0xFF6B8A77),
    graphEdgeSubtle = Color(0xFF38423A)
)

val LocalEmberPalette = staticCompositionLocalOf { LightEmberPalette }

object EmberTheme {
    val palette: EmberPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalEmberPalette.current
}

// Reactive theme-aware accessors so every Compose screen switches cleanly between Light and Dark
val EspressoCanvas: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.canvas
val EspressoSidebar: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.sidebar
val EspressoCard: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.card
val EspressoElevated: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.elevated
val EspressoHairline: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.hairline
val EspressoOutlineStrong: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.outlineStrong

val AmberPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.primary
val AmberGlow: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.primaryInk
val AmberContainer: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.primaryContainer
val OnAmber: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.onPrimary
val CopperSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.secondary
val CopperContainer: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.secondaryContainer

val ParchmentPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.inkPrimary
val TaupeSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.inkSecondary
val UmberMuted: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.inkMuted

val TerracottaError: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.error
val TerracottaContainer: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.errorContainer
val SageSuccess: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.success
val SageContainer: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.successContainer
val OchreWarning: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.warning
val OchreContainer: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.warningContainer

val GraphNodeRoot: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.graphRoot
val GraphNodeGuides: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.graphGuides
val GraphNodeNotes: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.graphNotes
val GraphNodeDaily: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.graphDaily
val GraphNodeExtra: Color
    @Composable @ReadOnlyComposable get() = LocalEmberPalette.current.graphExtra
