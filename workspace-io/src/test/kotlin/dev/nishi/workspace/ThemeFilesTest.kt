package dev.nishi.workspace

import dev.nishi.editor.DefaultThemes
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ThemeFilesTest {
    @Test
    fun editedThemeRoundTripsAndCannotOverwriteAnExistingTheme() {
        val directory = Files.createTempDirectory("nishi-theme-editor")
        try {
            val files = ThemeFiles(directory)
            val values = ThemeValues.encode(DefaultThemes.dark) + mapOf(
                "id" to "custom", "name" to "Étoile", "foreground" to "#FAFAFA",
                "folder-foreground" to "#FFFFFF", "font-ui" to "SansSerif",
            )
            val theme = ThemeValues.decode(values)
            files.saveTheme(theme)
            files.saveSelection(theme.id)
            assertEquals(theme, files.loadThemes { error(it) }.single())
            assertEquals(theme.id, files.selectedId())
            assertFailsWith<java.nio.file.FileAlreadyExistsException> { files.saveTheme(theme) }
            assertFailsWith<IllegalArgumentException> { ThemeValues.decode(values + ("primary" to "#12")) }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun loadsOverridesAndPersistsSelection() {
        val directory = Files.createTempDirectory("nishi-themes")
        try {
            val files = ThemeFiles(directory)
            assertNull(files.selectedId())
            Files.createDirectories(files.themesDirectory)
            Files.writeString(files.themesDirectory.resolve("custom.properties"), """
                id=custom
                name=Custom
                primary=#123456
                font-mono=Dialog
                syntax.string=#ABCDEF
            """.trimIndent())
            Files.writeString(files.themesDirectory.resolve("invalid.properties"), """
                id=invalid
                name=Invalid
                primary=blue
            """.trimIndent())
            val errors = mutableListOf<String>()
            val theme = files.loadThemes { errors.add(it) }.single()
            assertEquals(0x123456, theme.colors.primary)
            assertEquals("Dialog", theme.typography.mono)
            assertEquals(0xABCDEF, theme.syntax.getValue(dev.nishi.editor.SyntaxKind.STRING))
            assertEquals(DefaultThemes.dark.colors.primaryBackground, theme.colors.primaryBackground)
            assertTrue(errors.single().contains("primary"))
            files.saveSelection(theme.id)
            files.saveSelection(DefaultThemes.dark.id)
            assertEquals("night", ThemeFiles(directory).selectedId())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
