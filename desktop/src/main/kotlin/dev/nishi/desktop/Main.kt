package dev.nishi.desktop

import dev.nishi.workspace.DraftJournal
import dev.nishi.workspace.ThemeFiles
import dev.nishi.editor.DefaultThemes
import dev.nishi.editor.ThemeRegistry
import java.nio.file.Path
import javax.swing.SwingUtilities

internal fun configureComposeRenderer() {
    if (System.getProperty("os.name").equals("Linux", ignoreCase = true) &&
        System.getProperty("skiko.renderApi") == null && System.getenv("SKIKO_RENDER_API") == null
    ) {
        // Linux OpenGL can crash natively while the embedded Compose dialog is rendering.
        System.setProperty("skiko.renderApi", "SOFTWARE")
    }
}

fun main(args: Array<String>) {
    configureComposeRenderer()
    val directory = Path.of(System.getProperty("user.home"), ".nishi")
    val files = ThemeFiles(directory)
    val errors = mutableListOf<String>()
    val custom = try {
        files.loadThemes { errors.add(it) }
    } catch (error: java.io.IOException) {
        errors.add(error.message.orEmpty())
        emptyList()
    }
    val registry = ThemeRegistry(listOf(DefaultThemes.dark) + custom)
    try {
        files.selectedId()?.let { id ->
            if (registry.available().any { it.id == id }) registry.select(id)
        }
    } catch (error: java.io.IOException) {
        errors.add(error.message.orEmpty())
    }
    SwingUtilities.invokeLater {
        Night.apply(registry.current)
        val window = NishiWindow(DraftJournal(directory.resolve("kotlin-journal")), openThemes = { owner ->
            showThemes(owner, registry, files)
        })
        registry.addListener(window::updateTheme)
        window.isVisible = true
        args.firstOrNull()?.let { window.openFolder(Path.of(it)) }
        window.recoverDrafts()
        if (errors.isNotEmpty()) javax.swing.JOptionPane.showMessageDialog(window, errors.joinToString("\n"),
            "Theme loading", javax.swing.JOptionPane.WARNING_MESSAGE)
    }
}
