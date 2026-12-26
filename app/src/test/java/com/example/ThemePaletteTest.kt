package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.local.CssSnippetEntity
import com.example.data.parser.CssStyleParser
import com.example.data.storage.AppPreferences
import com.example.data.storage.AppThemeMode
import com.example.ui.theme.DarkEmberPalette
import com.example.ui.theme.LightEmberPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class ThemePaletteTest {

    private fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        val lighter = max(la, lb)
        val darker = min(la, lb)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    @Test
    fun appThemeMode_defaultsToSystemAndIncludesAllThreeOptions() {
        assertEquals(AppThemeMode.SYSTEM, AppPreferences().themeMode)
        assertEquals(listOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT, AppThemeMode.DARK), AppThemeMode.entries)
    }

    @Test
    fun lightPalette_meetsWcagContrastForTextAndPrimaryActions() {
        val p = LightEmberPalette
        assertTrue("Primary ink contrast >= 12:1", contrastRatio(p.inkPrimary, p.canvas) >= 12f)
        assertTrue("Secondary ink contrast >= 4.5:1", contrastRatio(p.inkSecondary, p.canvas) >= 4.5f)
        assertTrue("Muted metadata contrast >= 4.5:1", contrastRatio(p.inkMuted, p.canvas) >= 4.5f)
        assertTrue("On-primary contrast >= 4.5:1", contrastRatio(p.onPrimary, p.primary) >= 4.5f)
        assertTrue("Primary container ink contrast >= 4.5:1", contrastRatio(p.primaryInk, p.primaryContainer) >= 4.5f)
        assertTrue("Error ink contrast >= 4.5:1", contrastRatio(p.error, p.canvas) >= 4.5f)
    }

    @Test
    fun darkPalette_meetsWcagContrastForTextAndPrimaryActions() {
        val p = DarkEmberPalette
        assertTrue("Primary ink contrast >= 12:1", contrastRatio(p.inkPrimary, p.canvas) >= 12f)
        assertTrue("Secondary ink contrast >= 4.5:1", contrastRatio(p.inkSecondary, p.canvas) >= 4.5f)
        assertTrue("Muted metadata contrast >= 4.5:1", contrastRatio(p.inkMuted, p.canvas) >= 4.5f)
        assertTrue("On-primary contrast >= 4.5:1", contrastRatio(p.onPrimary, p.primary) >= 4.5f)
        assertTrue("Primary container ink contrast >= 4.5:1", contrastRatio(p.primaryInk, p.primaryContainer) >= 4.5f)
        assertTrue("Error ink contrast >= 4.5:1", contrastRatio(p.error, p.canvas) >= 4.5f)
    }

    @Test
    fun cssStyleParser_respectsActiveLightAndDarkBasePalettes() {
        val lightResolved = CssStyleParser.resolve(emptyList(), LightEmberPalette)
        assertEquals(LightEmberPalette.canvas, lightResolved.bgPrimary)
        assertEquals(LightEmberPalette.inkPrimary, lightResolved.textPrimary)
        assertEquals(LightEmberPalette.primary, lightResolved.accentAmber)

        val darkResolved = CssStyleParser.resolve(emptyList(), DarkEmberPalette)
        assertEquals(DarkEmberPalette.canvas, darkResolved.bgPrimary)
        assertEquals(DarkEmberPalette.inkPrimary, darkResolved.textPrimary)
        assertEquals(DarkEmberPalette.primary, darkResolved.accentAmber)
    }

    @Test
    fun cssStyleParser_allowsSnippetOverrideOnTopOfDarkPalette() {
        val customSnippet = CssSnippetEntity(
            id = "test_snippet_1",
            name = "Custom Quote",
            fileName = "custom_quote.css",
            description = "Override accent",
            cssContent = ":root { --accent-amber: #55AA88; }",
            isEnabled = true,
            sortOrder = 0,
            updatedAt = 0L
        )
        val resolved = CssStyleParser.resolve(listOf(customSnippet), DarkEmberPalette)
        assertEquals(DarkEmberPalette.canvas, resolved.bgPrimary)
        assertEquals(Color(0xFF55AA88), resolved.accentAmber)
    }
}
