package dev.nishi.workspace

import dev.nishi.editor.DefaultThemes
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThemeFilesTest {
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
