package dev.nishi.editor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ThemeRegistryTest {
    @Test
    fun defaultThemeAndSwitching() {
        val dark = DefaultThemes.dark
        val alternative = dark.copy(id = "alternative", name = "Alternative")
        val registry = ThemeRegistry(listOf(dark, alternative))
        val changes = mutableListOf<NishiTheme>()
        registry.addListener { changes.add(it) }
        assertEquals(0x0F1420, registry.current.colors.primaryBackground)
        registry.select("alternative")
        registry.select("alternative")
        assertEquals(listOf(alternative), changes)
        assertFailsWith<IllegalArgumentException> { registry.select("missing") }
    }

    @Test
    fun rejectsInvalidThemes() {
        val theme = DefaultThemes.dark
        assertFailsWith<IllegalArgumentException> { theme.copy(id = "") }
        assertFailsWith<IllegalArgumentException> { theme.copy(colors = theme.colors.copy(primary = -1)) }
        assertFailsWith<IllegalArgumentException> { ThemeRegistry(listOf(theme, theme)) }
    }
}
