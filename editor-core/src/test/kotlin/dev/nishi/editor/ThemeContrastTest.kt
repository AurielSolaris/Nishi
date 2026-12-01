package dev.nishi.editor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemeContrastTest {
    @Test
    fun followsWcagContrastRatios() {
        assertEquals(21.0, ThemeContrast.ratio(0x000000, 0xFFFFFF))
        assertEquals(1.0, ThemeContrast.ratio(0x7A879F, 0x7A879F))
        assertTrue(ThemeContrast.ratio(0x777777, 0xFFFFFF) < ThemeContrast.TEXT)
        assertTrue(ThemeContrast.ratio(0x767676, 0xFFFFFF) >= ThemeContrast.TEXT)
    }

    @Test
    fun retainsNightFolderWhiteAndAdaptsToLightSurfaces() {
        val night = DefaultThemes.dark
        val folder = night.components.folderForeground
        assertEquals(0xFFFFFF, ThemeContrast.readable(folder, night.colors.secondaryBackground))
        assertEquals(0xFFFFFF, ThemeContrast.readable(folder, night.colors.selection))
        assertEquals(0x000000, ThemeContrast.readable(folder, 0xF1F3F8))
        assertEquals(0x000000, ThemeContrast.readable(night.colors.foreground, night.colors.primary))
    }

    @Test
    fun dayTextAndSyntaxMeetContrastAcrossWorkbenchSurfaces() {
        val day = DefaultThemes.light
        val colors = day.colors
        val surfaces = listOf(
            colors.primaryBackground, colors.secondaryBackground, day.components.chrome,
            colors.selection, colors.hover, day.components.currentLine,
        )
        val labels = listOf(colors.foreground, colors.foregroundSecondary, colors.muted, day.components.folderForeground)
        for (surface in surfaces) {
            for (text in labels + day.syntax.values) {
                assertTrue(ThemeContrast.ratio(text, surface) >= ThemeContrast.TEXT,
                    "#${text.toString(16)} on #${surface.toString(16)}")
            }
        }
    }

    @Test
    fun textFallbackClearsAAAcrossNeutralBackgrounds() {
        for (channel in 0..255) {
            val background = channel * 0x010101
            val text = ThemeContrast.readable(background, background)
            assertTrue(ThemeContrast.ratio(text, background) >= ThemeContrast.TEXT)
        }
    }
}
