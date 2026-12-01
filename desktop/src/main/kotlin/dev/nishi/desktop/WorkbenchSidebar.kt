package dev.nishi.desktop

import androidx.compose.runtime.mutableStateOf
import dev.nishi.editor.NishiTheme
import java.nio.file.Path
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.Component
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GridLayout
import java.awt.RenderingHints
import java.util.Locale
import javax.swing.BorderFactory
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.Icon
import javax.swing.JPanel
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel
import javax.swing.plaf.basic.BasicSpinnerUI

internal class WorkbenchSidebar(
    explorer: WorkspaceExplorer,
    chooseFile: () -> Unit,
    private val chooseFolder: () -> Unit,
    newBuffer: () -> Unit,
    refresh: () -> Unit,
    find: () -> Unit,
    toggleTerminal: () -> Unit,
    applyAppearance: (EditorAppearance) -> Unit,
    private val chooseCloneDestination: ((Path) -> Unit) -> Unit,
    private val openClonedFolder: (Path) -> Unit,
    private val openThemes: (() -> Unit)? = null,
) : JPanel(BorderLayout()) {
    private val cards = CardLayout()
    private val sidebar = JPanel(cards).apply {
        preferredSize = Dimension(Night.sidebarWidth, 0)
        border = BorderFactory.createMatteBorder(0, 0, 0, 1, Night.border)
        background = Night.panel
    }
    private val rootName = Night.label("EXPLORER", Night.smallText)
    private val explorerCards = CardLayout()
    private val explorerBody = JPanel(explorerCards).apply { background = Night.panel }
    private val explorerButton = IconButton("folder-tree", "Explorer", Night.railButton, size = Night.railIcon) { toggle("explorer") }
    private val sourceButton = IconButton("git-branch", "Source Control", Night.railButton, size = Night.railIcon) { toggleSourceControl() }
    private val terminalButton = IconButton("terminal", "Open Terminal", Night.railButton, size = Night.railIcon,
        action = toggleTerminal)
    private val sourceDirectory = mutableStateOf<Path?>(null)
    private val sourceTheme = mutableStateOf(Night.currentTheme)
    private val sourceRefresh = mutableStateOf(0)
    private val settingsButton = IconButton("settings", "Editor settings", Night.railButton, size = Night.railIcon) { toggle("settings") }
    private var visiblePanel = "explorer"
    private var workbenchLayout = WorkbenchLayout.WIDE
    private var regularPanelVisible = true
    private var compactPanelVisible = false

    init {
        val rail = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            preferredSize = Dimension(Night.railWidth, 0)
            background = Night.chrome
            border = BorderFactory.createMatteBorder(0, 0, 0, 1, Night.border)
            fun button(button: IconButton) {
                button.alignmentX = CENTER_ALIGNMENT
                add(button)
            }
            add(Box.createVerticalStrut(8))
            button(explorerButton)
            add(Box.createVerticalStrut(4))
            button(IconButton("search", "Find in file", Night.railButton, size = Night.railIcon, action = find))
            add(Box.createVerticalStrut(4))
            button(sourceButton)
            add(Box.createVerticalStrut(4))
            button(terminalButton)
            add(Box.createVerticalGlue())
            button(settingsButton)
            add(Box.createVerticalStrut(8))
        }
        val hint = JPanel(FlowLayout(FlowLayout.LEFT, 14, 10)).apply {
            background = Night.panel
            for ((label, action) in listOf("Open a file…" to chooseFile, "Open a folder…" to chooseFolder)) {
                add(JButton(label).apply {
                    font = Night.ui()
                    foreground = Night.accent
                    isContentAreaFilled = false
                    border = BorderFactory.createEmptyBorder(3, 0, 3, 0)
                    addActionListener { action() }
                })
            }
        }
        explorerBody.add(hint, "hint")
        explorerBody.add(explorer, "tree")
        val explorerPanel = JPanel(BorderLayout()).apply {
            background = Night.panel
            add(header(rootName, listOf(
                IconButton("file-plus", "New buffer", Night.controlSize, size = Night.smallIcon, action = newBuffer),
                IconButton("refresh-cw", "Refresh explorer", Night.controlSize, size = Night.smallIcon, action = refresh),
                IconButton("ellipsis", "Open folder", Night.controlSize, size = Night.smallIcon, action = chooseFolder),
            )), BorderLayout.NORTH)
            add(explorerBody, BorderLayout.CENTER)
            add(JPanel(FlowLayout(FlowLayout.LEFT, 6, 6)).apply {
                background = Night.panel
                border = BorderFactory.createMatteBorder(1, 0, 0, 0, Night.border)
                add(Night.label("●", 10, Night.success))
                add(Night.label("Kotlin/JVM · ${System.getProperty("os.name")}", Night.smallText))
            }, BorderLayout.SOUTH)
        }
        sidebar.add(explorerPanel, "explorer")
        sidebar.add(settingsPanel(applyAppearance), "settings")
        explorerButton.isSelected = true
        add(rail, BorderLayout.WEST)
        add(sidebar, BorderLayout.CENTER)
    }

    fun workspaceSelected(name: String, directory: Path) {
        sourceDirectory.value = directory
        refreshSourceControl()
        rootName.text = name.uppercase(Locale.ROOT)
        rootName.toolTipText = name
        explorerCards.show(explorerBody, "tree")
    }

    fun updateSourceTheme(theme: NishiTheme) { sourceTheme.value = theme }

    fun refreshSourceControl() { sourceRefresh.value++ }

    fun toggleSourceControl() {
        if (sidebar.components.none { it.name == "source-control" }) {
            sidebar.add(nishiComposePanel {
                NishiComposeTheme(sourceTheme.value) {
                    SourceControlPanel(
                        sourceDirectory.value, sourceRefresh.value,
                        { javax.swing.SwingUtilities.invokeLater(chooseFolder) },
                        chooseCloneDestination, openClonedFolder,
                    )
                }
            }.apply { name = "source-control" }, "source-control")
        }
        refreshSourceControl()
        toggle("source-control")
    }

    fun terminalVisibilityChanged(visible: Boolean) {
        terminalButton.isSelected = visible
        val label = if (visible) "Hide Terminal" else "Open Terminal"
        terminalButton.toolTipText = label
        terminalButton.accessibleContext.accessibleName = label
    }

    fun focusTerminalButton() = terminalButton.requestFocusInWindow()

    fun toggleExplorer() = toggle("explorer")
    fun toggleSettings() = toggle("settings")

    fun arrange(layout: WorkbenchLayout) {
        if (workbenchLayout == layout) return
        workbenchLayout = layout
        sidebar.preferredSize = Dimension(layout.sidebarWidth, 0)
        updatePanel()
    }

    private fun toggle(panel: String) {
        val open = !(sidebar.isVisible && panel == visiblePanel)
        if (workbenchLayout == WorkbenchLayout.COMPACT) compactPanelVisible = open
        else regularPanelVisible = open
        visiblePanel = panel
        updatePanel()
    }

    private fun updatePanel() {
        sidebar.isVisible = if (workbenchLayout == WorkbenchLayout.COMPACT) compactPanelVisible else regularPanelVisible
        cards.show(sidebar, visiblePanel)
        explorerButton.isSelected = sidebar.isVisible && visiblePanel == "explorer"
        sourceButton.isSelected = sidebar.isVisible && visiblePanel == "source-control"
        settingsButton.isSelected = sidebar.isVisible && visiblePanel == "settings"
        revalidate()
        repaint()
    }

    private fun header(title: javax.swing.JLabel, actions: List<IconButton> = emptyList()) =
        JPanel(BorderLayout(3, 0)).apply {
            background = Night.panel
            preferredSize = Dimension(0, Night.tabHeight)
            border = BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Night.border),
                BorderFactory.createEmptyBorder(0, 14, 0, 8),
            )
            add(title, BorderLayout.CENTER)
            add(JPanel(FlowLayout(FlowLayout.RIGHT, 1, 5)).apply {
                isOpaque = false
                actions.forEach(::add)
            }, BorderLayout.EAST)
        }

    private fun settingsPanel(applyAppearance: (EditorAppearance) -> Unit): JPanel {
        val defaults = EditorAppearance()
        val fontSize = JSpinner(SpinnerNumberModel(defaults.fontSize, 8, 32, 1))
        val tabSize = JSpinner(SpinnerNumberModel(defaults.tabSize, 1, 8, 1))
        val wrap = JCheckBox().apply { isSelected = defaults.wordWrap }
        val numbers = JCheckBox().apply { isSelected = defaults.lineNumbers }
        val highlight = JCheckBox().apply { isSelected = defaults.highlightCurrentLine }
        fun apply() = applyAppearance(
            EditorAppearance(fontSize.value as Int, tabSize.value as Int, numbers.isSelected, highlight.isSelected, wrap.isSelected),
        )
        for (spinner in listOf(fontSize, tabSize)) {
            spinner.setUI(object : BasicSpinnerUI() {
                override fun createNextButton() =
                    IconButton("arrow-up", "Increase", 15, 11, 9) {}.also(::installNextButtonListeners)

                override fun createPreviousButton() =
                    IconButton("arrow-down", "Decrease", 15, 11, 9) {}.also(::installPreviousButtonListeners)
            })
            spinner.addChangeListener { apply() }
            spinner.background = Night.chrome
            spinner.border = BorderFactory.createLineBorder(Night.border)
            (spinner.editor as JSpinner.DefaultEditor).textField.apply {
                background = Night.chrome
                foreground = Night.text
                caretColor = Night.bright
                border = BorderFactory.createEmptyBorder(0, 6, 0, 5)
            }
            spinner.preferredSize = Dimension(72, Night.controlSize)
        }
        for (checkbox in listOf(wrap, numbers, highlight)) {
            checkbox.isOpaque = false
            checkbox.icon = checkIcon(false)
            checkbox.selectedIcon = checkIcon(true)
            checkbox.addActionListener { apply() }
        }
        val controls = JPanel(GridLayout(0, 1)).apply {
            background = Night.panel
            border = BorderFactory.createEmptyBorder(12, 14, 0, 14)
            openThemes?.let { open ->
                add(JButton("Theme…").apply {
                    horizontalAlignment = javax.swing.SwingConstants.LEADING
                    font = Night.ui()
                    foreground = Night.settingsButtonText
                    background = Night.chrome
                    isOpaque = true
                    isContentAreaFilled = false
                    isFocusPainted = false
                    border = BorderFactory.createEmptyBorder(4, 8, 4, 8)
                    addFocusListener(object : java.awt.event.FocusAdapter() {
                        private fun update() {
                            border = BorderFactory.createCompoundBorder(
                                BorderFactory.createLineBorder(if (hasFocus()) Night.settingsFocus else Night.chrome, 2),
                                BorderFactory.createEmptyBorder(2, 6, 2, 6),
                            )
                        }
                        override fun focusGained(event: java.awt.event.FocusEvent) = update()
                        override fun focusLost(event: java.awt.event.FocusEvent) = update()
                    })
                    addActionListener { open() }
                })
            }
            add(Night.label("EDITOR", Night.smallText, Night.accent, bold = true))
            for ((label, control) in listOf(
                "Font size" to fontSize, "Tab size" to tabSize, "Word wrap" to wrap,
                "Line numbers" to numbers, "Highlight current line" to highlight,
            )) {
                control.accessibleContext.accessibleName = label
                add(JPanel(BorderLayout(6, 0)).apply {
                    isOpaque = false
                    border = BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Night.border),
                        BorderFactory.createEmptyBorder(7, 0, 7, 0),
                    )
                    add(Night.label(label, Night.bodyText, Night.text), BorderLayout.CENTER)
                    add(control, BorderLayout.EAST)
                })
            }
        }
        return JPanel(BorderLayout()).apply {
            background = Night.panel
            add(header(Night.label("SETTINGS", Night.smallText)), BorderLayout.NORTH)
            add(JPanel(BorderLayout()).apply {
                background = Night.panel
                add(controls, BorderLayout.NORTH)
            }, BorderLayout.CENTER)
        }
    }

    private fun checkIcon(selected: Boolean): Icon = object : Icon {
        override fun getIconHeight() = 16
        override fun getIconWidth() = 16
        override fun paintIcon(component: Component, graphics: Graphics, x: Int, y: Int) {
            val g = graphics.create() as Graphics2D
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.color = if (selected) Night.accent else Night.chrome
            g.fillRoundRect(x, y, 14, 14, 3, 3)
            g.color = if (component.hasFocus()) Night.bright else Night.border
            g.drawRoundRect(x, y, 14, 14, 3, 3)
            if (selected) {
                g.color = Night.chrome
                g.stroke = java.awt.BasicStroke(1.5f)
                g.drawPolyline(intArrayOf(x + 3, x + 6, x + 11), intArrayOf(y + 7, y + 10, y + 4), 3)
            }
            g.dispose()
        }
    }
}
