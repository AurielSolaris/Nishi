package dev.nishi.workspace

import dev.nishi.editor.DefaultThemes
import dev.nishi.editor.NishiTheme
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties

class ThemeFiles(private val directory: Path) {
    private val selection = directory.resolve("theme")
    val themesDirectory: Path = directory.resolve("themes")

    fun loadThemes(onError: (String) -> Unit): List<NishiTheme> {
        if (Files.notExists(themesDirectory)) return emptyList()
        return Files.list(themesDirectory).use { paths ->
            val themes = mutableListOf<NishiTheme>()
            val ids = mutableSetOf(DefaultThemes.dark.id)
            paths.filter { it.fileName.toString().endsWith(".properties") }.sorted().forEach { path ->
                try {
                    val theme = load(path)
                    require(ids.add(theme.id)) { "Duplicate theme ID: ${theme.id}" }
                    themes.add(theme)
                } catch (error: IllegalArgumentException) {
                    onError("${path.fileName}: ${error.message}")
                } catch (error: java.io.IOException) {
                    onError("${path.fileName}: ${error.message}")
                }
            }
            themes
        }
    }

    fun selectedId(): String? = if (Files.notExists(selection)) null else Files.readString(selection).trim()

    fun saveSelection(id: String) {
        Files.createDirectories(directory)
        val temporary = Files.createTempFile(directory, ".theme-", ".tmp")
        try {
            Files.writeString(temporary, id)
            Files.move(temporary, selection, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun load(path: Path): NishiTheme {
        val values = Properties()
        Files.newBufferedReader(path).use { values.load(it) }
        val base = DefaultThemes.dark
        fun rgb(key: String, fallback: Int): Int {
            val value = values.getProperty(key)?.trim() ?: return fallback
            require(Regex("#[0-9a-fA-F]{6}").matches(value)) { "$key must be #RRGGBB." }
            return value.substring(1).toInt(16)
        }
        val id = requireNotNull(values.getProperty("id")) { "Missing id." }.trim()
        require(Regex("[a-z0-9][a-z0-9-]*").matches(id)) { "Invalid theme ID." }
        return base.copy(
            id = id,
            name = requireNotNull(values.getProperty("name")) { "Missing name." }.trim(),
            colors = base.colors.copy(
                primary = rgb("primary", base.colors.primary),
                secondary = rgb("secondary", base.colors.secondary),
                primaryBackground = rgb("primary-bg", base.colors.primaryBackground),
                secondaryBackground = rgb("secondary-bg", base.colors.secondaryBackground),
                warn = rgb("warn", base.colors.warn),
                error = rgb("error", base.colors.error),
                pass = rgb("pass", base.colors.pass),
                foreground = rgb("foreground", base.colors.foreground),
                foregroundSecondary = rgb("foreground-secondary", base.colors.foregroundSecondary),
                muted = rgb("muted", base.colors.muted),
                border = rgb("border", base.colors.border),
                selection = rgb("selection", base.colors.selection),
                focus = rgb("focus", base.colors.focus),
                hover = rgb("hover", base.colors.hover),
                active = rgb("active", base.colors.active),
            ),
            typography = base.typography.copy(
                ui = values.getProperty("font-ui", base.typography.ui).trim(),
                serif = values.getProperty("font-serif", base.typography.serif).trim(),
                mono = values.getProperty("font-mono", base.typography.mono).trim(),
                emoji = values.getProperty("font-emoji", base.typography.emoji).trim(),
            ),
            components = base.components.copy(
                chrome = rgb("chrome", base.components.chrome),
                currentLine = rgb("current-line", base.components.currentLine),
            ),
            syntax = base.syntax.mapValues { (kind, fallback) ->
                rgb("syntax.${kind.name.lowercase()}", fallback)
            },
        )
    }
}
