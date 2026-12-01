package dev.nishi.desktop

import dev.nishi.workspace.LanguageServerCommands
import dev.nishi.workspace.LanguageServerDetector
import java.nio.file.Path
import dev.nishi.workspace.LanguageServerSession
import dev.nishi.workspace.LspLocation
import dev.nishi.workspace.LspNavigation
import dev.nishi.workspace.LspPosition
import javax.swing.JOptionPane
import javax.swing.SwingUtilities
import javax.swing.SwingWorker

internal class EditorLanguageServers(
    private val active: () -> EditorTab?,
    private val refresh: () -> Unit,
    private val message: (String) -> Unit,
    private val open: (LspLocation) -> Unit,
) : AutoCloseable {
    private class Connection {
        var session: LanguageServerSession? = null
        var status: Pair<String, String?> = "LSP connecting…" to null
    }

    private val connections = mutableMapOf<EditorTab, Connection>()
    private data class Launch(val command: List<String>, val root: Path, val workspaceFile: Path?)

    private val detector = LanguageServerDetector()
    private val commands = LanguageServerCommands()

    fun status(tab: EditorTab?) = connections[tab]?.status

    fun toggle(tab: EditorTab) {
        if (tab in connections) {
            disconnect(tab)
            return
        }
        val binding = tab.binding ?: return message("Save the document before connecting a language server.")
        val language = tab.language
        val connection = Connection()
        connections[tab] = connection
        refresh()
        object : SwingWorker<Launch, Unit>() {
            override fun doInBackground(): Launch {
                val detection = detector.detect(language, binding.workspace, binding.file)
                val root = detection?.projectRoot ?: binding.workspace.root
                val configured = commands.find(binding.workspace.root, language)
                val command = configured?.arguments ?: detection?.launchCommand()
                    ?: error(if (detection == null) "No server is known for ${language.label}."
                        else "${detection.command} was not found on PATH.")
                return Launch(command, root, configured?.workspaceFile)
            }

            override fun done() {
                if (connections[tab] !== connection) return
                try {
                    val launch = get()
                    if (launch.workspaceFile != null && !confirmLaunch(tab, launch)) {
                        disconnect(tab)
                        return
                    }
                    if (connections[tab] !== connection) return
                    val snapshot = tab.state.snapshot()
                    connection.session = LanguageServerSession(
                        launch.command, launch.root, binding.file.root.resolve(binding.file.relativePath),
                        when (language.name) {
                            "JSX" -> "javascriptreact"
                            "TSX" -> "typescriptreact"
                            "BASH" -> "shellscript"
                            else -> language.name.lowercase()
                        },
                        snapshot.content.text, snapshot.revision,
                        status = { text, detail ->
                            SwingUtilities.invokeLater {
                                if (connections[tab] === connection) {
                                    connection.status = text to detail
                                    if (text == "LSP failed") tab.showDiagnostics(emptyList())
                                    if (active() === tab) refresh()
                                }
                            }
                        },
                        diagnostics = { revision, entries ->
                            SwingUtilities.invokeLater {
                                if (connections[tab] === connection && tab.state.snapshot().revision == revision) {
                                    tab.showDiagnostics(entries)
                                    if (active() === tab) refresh()
                                }
                            }
                        },
                    )
                } catch (error: Exception) {
                    connections.remove(tab)
                    if (active() === tab) {
                        refresh()
                        message(error.cause?.message ?: error.message ?: "LSP launch failed.")
                    }
                }
            }
        }.execute()
    }

    private fun confirmLaunch(tab: EditorTab, launch: Launch): Boolean {
        val details = javax.swing.JTextArea(
            "Run the language server specified by this workspace?\n\n" +
                launch.workspaceFile + "\n\n" + launch.command.joinToString("\n"), 10, 55,
        ).apply {
            isEditable = false
            lineWrap = true
            caretPosition = 0
            applyTheme(Night.text, Night.panel)
        }
        return JOptionPane.showConfirmDialog(tab, javax.swing.JScrollPane(details), "Workspace language server",
            JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION
    }

    fun changed(tab: EditorTab) {
        val session = connections[tab]?.session ?: return
        tab.showDiagnostics(emptyList())
        val snapshot = tab.state.snapshot()
        session.change(snapshot.content.text, snapshot.revision)
        if (active() === tab) refresh()
    }

    fun saved(tab: EditorTab) {
        connections[tab]?.session?.saved()
    }

    fun hover(tab: EditorTab) {
        val session = connections[tab]?.session ?: return message("Connect a language server first.")
        val area = tab.activeArea
        val offset = area.caretPosition
        val line = area.getLineOfOffset(offset)
        val revision = tab.state.snapshot().revision
        session.hover(LspPosition(line, offset - area.getLineStartOffset(line))) { text, error ->
            SwingUtilities.invokeLater {
                if (active() !== tab || tab.state.snapshot().revision != revision ||
                    connections[tab]?.session !== session || tab.activeArea !== area || area.caretPosition != offset
                ) return@invokeLater
                if (text.isNullOrBlank()) message(error ?: "No documentation at the caret.")
                else {
                    val contents = javax.swing.JTextArea(text, 12, 55).apply {
                        lineWrap = true
                        wrapStyleWord = true
                        isEditable = false
                        caretPosition = 0
                        applyTheme(Night.text, Night.panel)
                    }
                    JOptionPane.showMessageDialog(tab, javax.swing.JScrollPane(contents), "Hover", JOptionPane.PLAIN_MESSAGE)
                }
            }
        }
    }

    fun navigate(tab: EditorTab, kind: LspNavigation) {
        val session = connections[tab]?.session ?: return message("Connect a language server first.")
        val area = tab.activeArea
        val caret = area.caretPosition
        val line = area.getLineOfOffset(caret)
        val revision = tab.state.snapshot().revision
        session.navigate(kind, LspPosition(line, caret - area.getLineStartOffset(line))) { locations, error ->
            SwingUtilities.invokeLater {
                if (active() !== tab || tab.state.snapshot().revision != revision ||
                    connections[tab]?.session !== session || tab.activeArea !== area || area.caretPosition != caret
                ) return@invokeLater
                when {
                    locations.isEmpty() -> message(error ?: "No local locations found.")
                    locations.size == 1 && kind != LspNavigation.REFERENCES -> open(locations.single())
                    else -> chooseLocation(tab, locations)
                }
            }
        }
    }

    private fun chooseLocation(tab: EditorTab, locations: List<LspLocation>) {
        val list = javax.swing.JList(locations.map {
            "${it.path}  ·  ${it.position.line + 1}:${it.position.character + 1}"
        }.toTypedArray()).apply {
            selectionMode = javax.swing.ListSelectionModel.SINGLE_SELECTION
            selectedIndex = 0
            visibleRowCount = minOf(12, locations.size)
            font = Night.mono(Night.smallText)
        }
        val view = javax.swing.JScrollPane(list).apply { preferredSize = java.awt.Dimension(535, 250) }
        if (JOptionPane.showConfirmDialog(tab, view, "Language server locations",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION
        ) locations.getOrNull(list.selectedIndex)?.let(open)
    }

    private fun javax.swing.JTextArea.applyTheme(color: java.awt.Color, surface: java.awt.Color) {
        foreground = color
        background = surface
        font = Night.ui()
    }

    fun disconnect(tab: EditorTab) {
        val connection = connections.remove(tab) ?: return
        connection.session?.close()
        tab.showDiagnostics(emptyList())
        if (active() === tab) refresh()
    }

    override fun close() {
        connections.values.forEach { it.session?.close() }
        connections.clear()
    }
}
