package dev.nishi.desktop

import com.jediterm.core.Color
import com.jediterm.core.util.TermSize
import com.jediterm.terminal.ProcessTtyConnector
import com.jediterm.terminal.TerminalColor
import com.jediterm.terminal.TextStyle
import com.jediterm.terminal.model.StyleState
import com.jediterm.terminal.model.TerminalTextBuffer
import com.jediterm.terminal.ui.JediTermWidget
import com.jediterm.terminal.ui.TerminalPanel
import com.jediterm.terminal.ui.settings.DefaultSettingsProvider
import com.jediterm.terminal.ui.settings.SettingsProvider
import com.pty4j.PtyProcess
import com.pty4j.WinSize
import dev.nishi.editor.ThemeContrast
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.font.FontRenderContext
import java.nio.file.Path
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.SwingWorker

internal class IntegratedTerminal(
    private val directory: () -> Path,
    hide: () -> Unit,
    private val detectShells: () -> List<TerminalShell> = { TerminalShell.detect() },
) : JPanel(BorderLayout()), AutoCloseable {
    private val heading = Night.label("Terminal", Night.smallText, Night.text)
    private val status = Night.label("", Night.smallText)
    private val profiles = JComboBox<TerminalShell>().apply {
        font = Night.ui(Night.smallText)
        accessibleContext.accessibleName = "Terminal shell"
    }
    private val start = JButton("Start").apply {
        font = Night.ui(Night.smallText)
        addActionListener { startSession() }
    }
    private val stop = JButton("Stop").apply {
        font = Night.ui(Night.smallText)
        addActionListener { stopSession("Session stopped.") }
    }
    private val settings = TerminalSettings()
    private var widget: ThemedTerminalWidget? = null
    private var launching = false
    private var generation = 0
    private var closed = false

    init {
        background = Night.editor
        border = BorderFactory.createMatteBorder(1, 0, 0, 0, Night.border)
        add(JPanel(BorderLayout(12, 0)).apply {
            background = Night.chrome
            border = BorderFactory.createEmptyBorder(0, 10, 0, 5)
            add(heading, BorderLayout.WEST)
            add(status, BorderLayout.CENTER)
            add(JPanel(FlowLayout(FlowLayout.RIGHT, 4, 3)).apply {
                isOpaque = false
                add(profiles)
                add(start)
                add(stop)
                add(IconButton("x", "Hide terminal", action = hide))
            }, BorderLayout.EAST)
        }, BorderLayout.NORTH)
        updateControls(false)
    }

    override fun getMinimumSize() = Dimension(0, Night.terminalMinHeight)
    override fun getPreferredSize() = Dimension(0, Night.terminalHeight)

    fun showTerminal() {
        if (profiles.itemCount == 0) {
            detectShells().forEach(profiles::addItem)
            if (profiles.itemCount == 0) status.text = "No supported shell found."
            updateControls(false)
            if (profiles.itemCount > 0) startSession()
        } else {
            widget?.requestFocusInWindow()
        }
    }

    private fun startSession() {
        if (closed || launching || widget?.isSessionRunning == true) return
        val profile = profiles.selectedItem as? TerminalShell ?: return
        val cwd = directory()
        stopSession("")
        val session = ++generation
        launching = true
        status.text = "Starting ${profile.name}…"
        updateControls(true)
        val next = ThemedTerminalWidget(settings)
        widget = next
        add(next, BorderLayout.CENTER)
        revalidate()
        repaint()
        SwingUtilities.invokeLater {
            if (session != generation) return@invokeLater
            // Lay out the grid before starting so the shell sees the real initial rows and columns.
            validate()
            val size = next.terminalPanel.terminalSizeFromComponent ?: TermSize(80, 10)
            object : SwingWorker<PtyProcess, Unit>() {
                override fun doInBackground(): PtyProcess = profile.start(cwd, size.columns, size.rows)

                override fun done() {
                    val result = runCatching { get() }
                    if (session != generation) {
                        result.getOrNull()?.destroyForcibly()
                        return
                    }
                    launching = false
                    result.onSuccess { process ->
                        next.ttyConnector = ShellConnector(process, profile)
                        next.addListener {
                            SwingUtilities.invokeLater {
                                if (widget === next && session == generation) {
                                    val exit = runCatching { process.exitValue() }.getOrNull()
                                    status.text = exit?.let { "Exited with code $it." } ?: "Session ended."
                                    updateControls(false)
                                }
                            }
                        }
                        next.start()
                        status.text = cwd.toString()
                        status.toolTipText = status.text
                        if (isShowing) next.requestFocusInWindow()
                    }.onFailure { error ->
                        val detail = error.cause?.message ?: error.message
                        stopSession("Could not start ${profile.name}. ${detail.orEmpty()}")
                    }
                }
            }.execute()
        }
    }

    private fun updateControls(active: Boolean) {
        profiles.isEnabled = !active && profiles.itemCount > 0
        start.isEnabled = profiles.isEnabled
        stop.isEnabled = active
        status.toolTipText = status.text
    }

    private fun stopSession(message: String) {
        generation++
        launching = false
        widget?.let {
            widget = null
            remove(it)
            it.close()
        }
        status.text = message
        updateControls(false)
        revalidate()
        repaint()
    }

    fun refreshAppearance(fontSize: Int) {
        settings.fontSize = fontSize
        widget?.refreshAppearance()
    }

    override fun close() {
        closed = true
        stopSession("")
    }
}

private class ShellConnector(private val pty: PtyProcess, private val profile: TerminalShell) :
    ProcessTtyConnector(pty, Charsets.UTF_8, profile.command) {
    override fun getName() = profile.name

    override fun resize(size: TermSize) {
        if (pty.isAlive && size.columns > 0 && size.rows > 0) {
            try {
                pty.winSize = WinSize(size.columns, size.rows)
            } catch (failure: java.io.IOException) {
                if (pty.isAlive) throw failure
            }
        }
    }
}

private class TerminalSettings : DefaultSettingsProvider() {
    var fontSize = Night.editorText

    override fun getTerminalFont() = terminalFont(fontSize)
    override fun getTerminalFontSize() = fontSize.toFloat()
    override fun useAntialiasing() = true
    override fun useInverseSelectionColor() = false
    override fun getSelectionColor() = TextStyle(
        TerminalColor { Color(ThemeContrast.readable(Night.currentTheme.colors.foreground, Night.currentTheme.colors.selection)) },
        TerminalColor { Color(Night.currentTheme.colors.selection) },
    )
}

internal fun terminalFont(size: Int, preferred: Font = Night.mono(size)): Font {
    val context = FontRenderContext(null, true, true)
    val narrow = preferred.getStringBounds("iiii", context).width
    val wide = preferred.getStringBounds("WWWW", context).width
    return if (kotlin.math.abs(narrow - wide) < 0.01) preferred else Font(Font.MONOSPACED, Font.PLAIN, size)
}

private class ThemedTerminalWidget(settings: TerminalSettings) : JediTermWidget(80, 10, settings) {
    override fun createDefaultStyle() = StyleState().apply {
        setDefaultStyle(TextStyle(
            TerminalColor { Color(Night.currentTheme.colors.foreground) },
            TerminalColor { Color(Night.currentTheme.colors.primaryBackground) },
        ))
    }

    override fun createTerminalPanel(settings: SettingsProvider, style: StyleState, buffer: TerminalTextBuffer) =
        WorkbenchTerminalPanel(settings, buffer, style)

    fun refreshAppearance() {
        (terminalPanel as WorkbenchTerminalPanel).refreshFont()
        repaint()
    }
}

private class WorkbenchTerminalPanel(settings: SettingsProvider, buffer: TerminalTextBuffer, style: StyleState) :
    TerminalPanel(settings, buffer, style) {
    fun refreshFont() = reinitFontAndResize()
}
