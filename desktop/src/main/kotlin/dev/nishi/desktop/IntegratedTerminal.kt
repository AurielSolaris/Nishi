package dev.nishi.desktop

import androidx.compose.runtime.mutableStateOf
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
import java.awt.event.KeyEvent
import java.awt.Font
import java.awt.font.FontRenderContext
import java.nio.file.Path
import javax.swing.BorderFactory
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.SwingWorker
import javax.accessibility.AccessibleContext
import javax.accessibility.AccessibleRole

internal class IntegratedTerminal(
    private val directory: () -> Path,
    hide: () -> Unit,
    private val detectShells: () -> List<TerminalShell> = { TerminalShell.detect() },
) : JPanel(BorderLayout()), AutoCloseable {
    private val theme = mutableStateOf(Night.currentTheme)
    private val profiles = mutableStateOf<List<TerminalShell>>(emptyList())
    private val selected = mutableStateOf<TerminalShell?>(null)
    private val active = mutableStateOf(false)
    private val status = mutableStateOf("")
    private val focusRequest = mutableStateOf(0)
    private val toolbar by lazy {
        nishiComposePanel {
            NishiComposeTheme(theme.value) {
                TerminalToolbar(
                    theme.value, profiles.value, selected.value, active.value, status.value, focusRequest.value,
                    { selected.value = it },
                    { if (active.value) stopSession("Session stopped.") else startSession() },
                    { SwingUtilities.invokeLater(hide) },
                    ::focusGrid,
                )
            }
        }.apply { preferredSize = Dimension(0, Night.terminalToolbarHeight) }
    }
    private val settings = TerminalSettings()
    private var widget: ThemedTerminalWidget? = null
    private var launching = false
    private var generation = 0
    private var closed = false

    init {
        background = Night.editor
        border = BorderFactory.createMatteBorder(1, 0, 0, 0, Night.border)
    }

    override fun getMinimumSize() = Dimension(0, Night.terminalMinHeight)
    override fun getPreferredSize() = Dimension(0, Night.terminalHeight)

    fun showTerminal() {
        if (toolbar.parent == null) add(toolbar, BorderLayout.NORTH)
        if (profiles.value.isEmpty()) {
            profiles.value = detectShells()
            selected.value = profiles.value.firstOrNull()
            if (selected.value == null) {
                status.value = "No supported shell found."
                focusControls()
            } else {
                startSession(focusOnReady = true)
            }
        } else if (!focusGrid()) {
            focusControls()
        }
    }

    private fun focusGrid(): Boolean = widget?.requestFocusInWindow() == true

    private fun focusControls() {
        toolbar.requestFocusInWindow()
        focusRequest.value++
    }

    private fun startSession(focusOnReady: Boolean = false) {
        if (closed || launching || widget?.isSessionRunning == true) return
        val profile = selected.value ?: return
        val cwd = directory()
        stopSession("")
        val session = ++generation
        launching = true
        status.value = "Starting ${profile.name}…"
        active.value = true
        val next = ThemedTerminalWidget(settings).apply {
            (terminalPanel as WorkbenchTerminalPanel).onFocusControls = ::focusControls
        }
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
                                    status.value = exit?.let { "Exited with code $it." } ?: "Session ended."
                                    active.value = false
                                }
                            }
                        }
                        next.start()
                        status.value = "F6 switches focus · $cwd"
                        if (focusOnReady && isShowing) focusGrid()
                    }.onFailure { error ->
                        val detail = error.cause?.message ?: error.message
                        stopSession("Could not start ${profile.name}. ${detail.orEmpty()}")
                    }
                }
            }.execute()
        }
    }

    private fun stopSession(message: String) {
        generation++
        launching = false
        widget?.let {
            widget = null
            remove(it)
            it.close()
        }
        status.value = message
        active.value = false
        revalidate()
        repaint()
    }

    fun refreshAppearance(fontSize: Int) {
        theme.value = Night.currentTheme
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
    var onFocusControls: (() -> Unit)? = null

    override fun processKeyEvent(event: KeyEvent) {
        if (event.keyCode == KeyEvent.VK_F6 && event.modifiersEx == 0 && event.id == KeyEvent.KEY_PRESSED) {
            event.consume()
            onFocusControls?.invoke()
        } else {
            super.processKeyEvent(event)
        }
    }

    override fun getAccessibleContext(): AccessibleContext {
        if (accessibleContext == null) {
            accessibleContext = object : AccessibleJComponent() {
                override fun getAccessibleRole() = AccessibleRole.PANEL
            }.apply {
                accessibleName = "Terminal session"
                accessibleDescription = "Interactive shell. Press F6 to return to terminal controls."
            }
        }
        return accessibleContext
    }

    fun refreshFont() = reinitFontAndResize()
}
