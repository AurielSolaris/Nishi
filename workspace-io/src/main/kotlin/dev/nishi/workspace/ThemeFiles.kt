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
            val ids = DefaultThemes.all.mapTo(mutableSetOf()) { it.id }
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

    fun saveTheme(theme: NishiTheme) {
        require(Regex("[a-z0-9][a-z0-9-]*").matches(theme.id) && DefaultThemes.all.none { it.id == theme.id })
        Files.createDirectories(themesDirectory)
        val temporary = Files.createTempFile(themesDirectory, ".theme-", ".tmp")
        try {
            val properties = Properties()
            properties.putAll(ThemeValues.encode(theme))
            Files.newBufferedWriter(temporary).use { properties.store(it, null) }
            Files.move(temporary, themesDirectory.resolve("${theme.id}.properties"))
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun load(path: Path): NishiTheme {
        val values = Properties()
        Files.newBufferedReader(path).use { values.load(it) }
        return ThemeValues.decode(values.stringPropertyNames().associateWith(values::getProperty))
    }
}

object ThemeValues {
    fun encode(theme: NishiTheme): Map<String, String> = with(theme) {
        fun hex(color: Int) = "#" + color.toString(16).padStart(6, '0').uppercase()
        linkedMapOf("id" to id, "name" to name) + with(colors) {
            linkedMapOf(
                "primary" to primary, "secondary" to secondary, "primary-bg" to primaryBackground,
                "secondary-bg" to secondaryBackground, "warn" to warn, "error" to error, "pass" to pass,
                "foreground" to foreground, "foreground-secondary" to foregroundSecondary, "muted" to muted,
                "border" to border, "selection" to selection, "focus" to focus, "hover" to hover, "active" to active,
                "chrome" to components.chrome, "current-line" to components.currentLine,
                "folder-foreground" to components.folderForeground,
            ).mapValues { hex(it.value) }
        } + linkedMapOf("font-ui" to typography.ui, "font-serif" to typography.serif,
            "font-mono" to typography.mono, "font-emoji" to typography.emoji) +
            syntax.mapKeys { "syntax.${it.key.name.lowercase()}" }.mapValues { hex(it.value) }
    }

    fun decode(values: Map<String, String>): NishiTheme {
        val base = DefaultThemes.dark
        fun rgb(key: String, fallback: Int): Int {
            val value = values[key]?.trim() ?: return fallback
            require(Regex("#[0-9a-fA-F]{6}").matches(value)) { "$key must be #RRGGBB." }
            return value.substring(1).toInt(16)
        }
        val id = requireNotNull(values["id"]) { "Missing id." }.trim()
        require(Regex("[a-z0-9][a-z0-9-]*").matches(id)) { "Invalid theme ID." }
        return base.copy(
            id = id,
            name = requireNotNull(values["name"]) { "Missing name." }.trim(),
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
                ui = (values["font-ui"] ?: base.typography.ui).trim(),
                serif = (values["font-serif"] ?: base.typography.serif).trim(),
                mono = (values["font-mono"] ?: base.typography.mono).trim(),
                emoji = (values["font-emoji"] ?: base.typography.emoji).trim(),
            ),
            components = base.components.copy(
                folderForeground = rgb("folder-foreground", base.components.folderForeground),
                chrome = rgb("chrome", base.components.chrome),
                currentLine = rgb("current-line", base.components.currentLine),
            ),
            syntax = base.syntax.mapValues { (kind, fallback) ->
                rgb("syntax.${kind.name.lowercase()}", fallback)
            },
        )
    }
}
