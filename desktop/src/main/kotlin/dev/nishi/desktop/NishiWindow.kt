package dev.nishi.desktop

import dev.nishi.editor.EditorDocument
import dev.nishi.editor.NishiTheme
import dev.nishi.workspace.DraftJournal
import dev.nishi.workspace.LspLocation
import dev.nishi.workspace.LspNavigation
import dev.nishi.workspace.SaveConflict
import dev.nishi.workspace.Workspace
import dev.nishi.workspace.WorkspaceFile
import java.awt.BorderLayout
import java.awt.Container
import java.awt.Dimension
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.awt.Toolkit
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.BorderFactory
import javax.swing.AbstractAction
import javax.swing.JComponent
import javax.swing.JFrame
import javax.swing.JMenuItem
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JPopupMenu
import javax.swing.KeyStroke
import javax.swing.SwingConstants
import javax.swing.Timer

internal class NishiWindow(
    private val journal: DraftJournal,
    private val filePicker: FilePicker = desktopFilePicker,
    private val openThemes: ((NishiWindow) -> Unit)? = null,
) : JFrame("Nishi") {
    private val tabs: EditorTabs = EditorTabs(::updateActiveTab, ::closeTab)
    private val status = Night.label("Ready", Night.smallText)
    private val cursorStatus = Night.label("", Night.smallText).apply { horizontalAlignment = SwingConstants.RIGHT }
    private val languageStatus = LanguageStatus(::chooseLanguage)
    private val servers: EditorLanguageServers = EditorLanguageServers({ activeTab }, {
        val tab = activeTab
        val connection = serversStatus(tab)
        if (connection == null) languageStatus.update(tab)
        else languageStatus.setConnection(tab, connection)
    }, { status.text = it }, ::openLocation)

    private fun serversStatus(tab: EditorTab?): Pair<String, String?>? = servers.status(tab)

    private val languagePicker = LanguagePicker(
        onChoose = { language ->
            activeTab?.let { tab ->
                servers.disconnect(tab)
                tab.languageOverride = language
                languageStatus.update(tab)
            }
        },
        onDismiss = { activeTab?.activeArea?.requestFocusInWindow() },
    )
    private val explorer = WorkspaceExplorer(::openFile, ::showError)
    private val find = FindBar { activeTab }
    private val sidebar = WorkbenchSidebar(
        explorer, ::chooseFile, ::chooseFolder, ::newBuffer, ::refreshExplorer, { find.open() }, ::toggleTerminal, ::changeAppearance,
        ::chooseCloneDestination, ::openFolder, openThemes?.let { open -> { open(this) } },
    )
    private val terminal = IntegratedTerminal(
        { workspace?.root ?: Path.of(System.getProperty("user.home")) },
        ::toggleTerminal,
    ).apply { isVisible = false }
    private val chrome = WindowChrome(this, commands())
    private val draftTimer = Timer(600) { flushDrafts() }.apply { isRepeats = false }
    private var workspace: Workspace? = null
    private var untitledCount = 0
    private var appearance = EditorAppearance()

    private val activeTab: EditorTab? get() = tabs.active
    private fun openTabs(): List<EditorTab> = tabs.documents

    init {
        defaultCloseOperation = DO_NOTHING_ON_CLOSE
        isUndecorated = true
        iconImage = WorkbenchIcons.brand
        val display = graphicsConfiguration
        val insets = toolkit.getScreenInsets(display)
        val startup = WorkbenchLayout.startupSize(
            display.bounds.width - insets.left - insets.right,
            display.bounds.height - insets.top - insets.bottom,
        )
        minimumSize = Dimension(minOf(480, startup.width), minOf(420, startup.height))
        size = startup
        contentPane.layout = object : BorderLayout() {
            override fun layoutContainer(target: Container) {
                sidebar.arrange(WorkbenchLayout.forWidth(target.width))
                super.layoutContainer(target)
            }
        }
        setLocationByPlatform(true)
        add(chrome, BorderLayout.NORTH)
        add(sidebar, BorderLayout.WEST)
        val footer = JPanel(BorderLayout(16, 0)).apply {
            background = Night.chrome
            preferredSize = Dimension(0, Night.statusHeight)
            maximumSize = Dimension(Int.MAX_VALUE, Night.statusHeight)
            border = BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Night.border),
                BorderFactory.createEmptyBorder(0, 14, 0, 14),
            )
            add(status, BorderLayout.CENTER)
            add(JPanel(BorderLayout(4, 0)).apply {
                isOpaque = false
                add(cursorStatus, BorderLayout.CENTER)
                add(languageStatus, BorderLayout.EAST)
            }, BorderLayout.EAST)
        }
        add(JPanel(BorderLayout()).apply {
            background = Night.editor
            add(languagePicker.over(tabs), BorderLayout.CENTER)
            add(find, BorderLayout.SOUTH)
        }, BorderLayout.CENTER)
        add(JPanel(BorderLayout()).apply {
            add(terminal, BorderLayout.CENTER)
            add(footer, BorderLayout.SOUTH)
        }, BorderLayout.SOUTH)
        addWindowListener(object : WindowAdapter() {
            override fun windowClosing(event: WindowEvent) = closeWindow()
        })
    }

    private fun toggleTerminal() {
        terminal.isVisible = !terminal.isVisible
        sidebar.terminalVisibilityChanged(terminal.isVisible)
        contentPane.revalidate()
        if (terminal.isVisible) terminal.showTerminal()
        else if (activeTab?.activeArea?.requestFocusInWindow() != true) sidebar.focusTerminalButton()
    }

    fun updateTheme(theme: NishiTheme) {
        Night.apply(theme, this)
        explorer.updateTheme(theme)
        sidebar.updateSourceTheme(theme)
        terminal.refreshAppearance(appearance.fontSize)
    }

    fun openFolder(directory: Path): Unit = attempt {
        val next = Workspace.open(directory)
        explorer.mount(next)
        workspace = next
        sidebar.workspaceSelected(next.name, next.root)
        status.text = "Workspace  ·  ${next.name}"
    }

    fun recoverDrafts() = attempt {
        val drafts = journal.recover()
        if (drafts.isEmpty()) return@attempt
        val roots = mutableMapOf<Path, Workspace?>()
        var restoredCount = 0
        for (draft in drafts) {
            val home = draft.root?.let { root ->
                if (root !in roots) roots[root] = runCatching { Workspace.open(root) }.getOrNull()
                roots[root]
            }
            val file = draft.relativePath?.let { runCatching { home?.file(it) }.getOrNull() }
            val binding = if (home != null && file != null) FileBinding(home, file, draft.baseFingerprint) else null
            val disk = binding?.let { runCatching { it.workspace.read(it.file) }.getOrNull() }
            if (disk?.content == draft.content) {
                journal.drop(draft.id)
                continue
            }
            val tab = EditorTab(
                state = EditorDocument(draft.content, recovered = true),
                untitledName = draft.title,
                originalRoot = draft.root,
                homeWorkspace = home,
                binding = binding,
                originalPath = draft.relativePath,
                originalFingerprint = draft.baseFingerprint,
                id = draft.id,
                onEdit = ::edited,
                onCaretMove = ::updateCursor,
            )
            tab.hasDiskConflict = draft.relativePath != null &&
                (disk == null || disk.fingerprint != draft.baseFingerprint)
            addTab(tab)
            restoredCount++
        }
        if (restoredCount > 0) {
            val conflicts = openTabs().count { it.hasDiskConflict }
            status.text = if (conflicts == 0) "Recovered $restoredCount unsaved draft(s)."
            else "Recovered $restoredCount draft(s), $conflicts with disk conflicts."
        }
    }

    private fun chooseFolder() = attempt {
        filePicker.choose(this, FilePickerMode.FOLDER, workspace?.root, null)?.let(::openFolder)
    }

    private fun chooseCloneDestination(onChoose: (Path) -> Unit) {
        javax.swing.SwingUtilities.invokeLater {
            attempt {
                filePicker.choose(this, FilePickerMode.FOLDER, workspace?.root, null)?.let(onChoose)
            }
        }
    }

    private fun chooseFile() = attempt {
        val selected = filePicker.choose(this, FilePickerMode.OPEN, workspace?.root, null) ?: return@attempt
        val target = selectedFile(selected)
        openFile(target.workspace, target.file)
    }

    // Choosing one file gives the editor a binding for that file. The explorer's mount comes only from Open Folder.
    private fun selectedFile(path: Path, preferred: Workspace? = null): FileBinding {
        val selected = path.toAbsolutePath().normalize()
        val parent = requireNotNull(selected.parent) { "Choose a file." }
        val directory = Workspace.open(parent)
        val target = directory.root.resolve(selected.fileName)
        val mounted = sequenceOf(preferred, workspace).filterNotNull()
            .firstOrNull { target.startsWith(it.root) } ?: directory
        val file = mounted.file(mounted.root.relativize(target).joinToString("/"))
        return FileBinding(mounted, file, null)
    }

    private fun refreshExplorer(): Unit = attempt {
        workspace?.let(explorer::mount)
        sidebar.refreshSourceControl()
        languageStatus.update(activeTab, servers.status(activeTab))
    }

    private fun openFile(mounted: Workspace, file: WorkspaceFile) = attempt {
        val fullPath = file.root.resolve(file.relativePath)
        val existing = openTabs().find { tab ->
            tab.binding?.file?.let { it.root.resolve(it.relativePath) } == fullPath
        }
        if (existing != null) {
            tabs.select(existing)
            return@attempt
        }
        val loaded = mounted.read(file)
        addTab(
            EditorTab(
                state = EditorDocument(loaded.content),
                untitledName = file.name,
                originalRoot = mounted.root,
                homeWorkspace = mounted,
                binding = FileBinding(mounted, file, loaded.fingerprint),
                onEdit = ::edited,
                onCaretMove = ::updateCursor,
            ),
        )
    }

    private fun openLocation(location: LspLocation) = attempt {
        val binding = selectedFile(location.path, activeTab?.binding?.workspace)
        openFile(binding.workspace, binding.file)
        val tab = activeTab?.takeIf {
            it.binding?.file?.let { file -> file.root.resolve(file.relativePath) } ==
                binding.file.root.resolve(binding.file.relativePath)
        } ?: return@attempt
        val area = tab.activeArea
        val line = location.position.line.coerceIn(0, area.lineCount - 1)
        val start = area.getLineStartOffset(line)
        val end = area.getLineEndOffset(line) - if (line < area.lineCount - 1) 1 else 0
        area.caretPosition = start + location.position.character.coerceAtMost(end - start)
        area.requestFocusInWindow()
    }

    private fun newBuffer() {
        val home = workspace
        addTab(
            EditorTab(
                state = EditorDocument(),
                untitledName = "untitled-${++untitledCount}",
                originalRoot = home?.root,
                homeWorkspace = home,
                onEdit = ::edited,
                onCaretMove = ::updateCursor,
            ),
        )
    }

    private fun addTab(tab: EditorTab) {
        tab.applyAppearance(appearance)
        tabs.open(tab)
    }

    private fun edited(tab: EditorTab) {
        updateTabLabel(tab)
        servers.changed(tab)
        draftTimer.restart()
        find.refresh()
    }

    private fun updateTabLabel(tab: EditorTab) {
        tabs.refresh(tab)
        if (activeTab == tab) updateTitle(tab)
    }

    private fun updateActiveTab() {
        val tab = activeTab
        languagePicker.dismiss()
        updateTitle(tab)
        status.text = tab?.location ?: "Ready"
        if (tab == null) cursorStatus.text = "" else updateCursor(tab)
        languageStatus.update(tab, servers.status(tab))
        find.refresh()
    }

    private fun chooseLanguage() {
        val tab = activeTab ?: return
        languagePicker.open(tab.language, tab.languageOverride)
    }

    private fun updateTitle(tab: EditorTab?) {
        val label = if (tab == null) "Nishi" else "${if (tab.state.isDirty) "● " else ""}${tab.nameForTab} — Nishi"
        chrome.setCaption(label)
        title = label
    }

    private fun changeAppearance(settings: EditorAppearance) {
        appearance = settings
        terminal.refreshAppearance(settings.fontSize)
        openTabs().forEach { it.applyAppearance(settings) }
    }

    private fun updateCursor(tab: EditorTab) {
        if (activeTab != tab) return
        val area = tab.activeArea
        val caret = area.caretPosition.coerceAtMost(area.document.length)
        val line = area.getLineOfOffset(caret)
        val column = caret - area.getLineStartOffset(line) + 1
        val format = tab.state.snapshot().content.format.lineEnding
        val count = area.selectionEnd - area.selectionStart
        val selection = if (count > 0) "$count selected     " else ""
        cursorStatus.text = "${selection}Ln ${line + 1}, Col $column     $format"
    }

    private fun save(copy: Boolean = false) = attempt {
        val tab = activeTab ?: return@attempt
        val original = tab.binding
        val target = if (copy || original == null) {
            val home = original?.workspace ?: tab.homeWorkspace ?: workspace
            val directory = original?.file?.let { it.root.resolve(it.relativePath).parent } ?: home?.root
            val proposed = if (original == null) "${tab.nameForTab}.txt" else "copy-${original.file.name}"
            val selected = filePicker.choose(this, FilePickerMode.SAVE, directory, proposed) ?: return@attempt
            if (Files.exists(selected)) throw IllegalArgumentException("That file already exists. Choose a new filename.")
            selectedFile(selected, home)
        } else {
            original
        }

        val snapshot = tab.state.snapshot()
        val fingerprint = try {
            target.workspace.save(target.file, snapshot.content, target.fingerprint)
        } catch (conflict: SaveConflict) {
            if (target === original) {
                tab.hasDiskConflict = true
                updateTabLabel(tab)
            }
            throw conflict
        }
        if (original?.file != target.file) servers.disconnect(tab)
        tab.binding = target.copy(fingerprint = fingerprint)
        tab.hasDiskConflict = false
        tab.state.markSaved(snapshot)
        servers.saved(tab)
        updateTabLabel(tab)
        if (original?.file != target.file) languageStatus.update(tab)
        journal.drop(tab.id)
        if (target.fingerprint == null && workspace?.root?.let {
                target.file.root.resolve(target.file.relativePath).startsWith(it)
            } == true) refreshExplorer()
        sidebar.refreshSourceControl()
        status.text = "Saved ${target.file.name}"
    }

    private fun flushDrafts(): Boolean {
        var firstError: Exception? = null
        for (tab in openTabs()) {
            if (!tab.state.isDirty || tab.state.isJournalled) continue
            val snapshot = tab.state.snapshot()
            try {
                journal.put(tab.draft(snapshot))
                tab.state.markJournalled(snapshot)
            } catch (error: Exception) {
                if (firstError == null) firstError = error
            }
        }
        if (firstError != null) status.text = "Could not store draft  ·  ${firstError.message}"
        return firstError == null
    }

    private fun closeTab(tab: EditorTab): Unit = attempt {
        if (tab.state.isDirty && JOptionPane.showConfirmDialog(
                this, "Discard unsaved edits in ${tab.nameForTab}?", "Close tab",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE,
            ) != JOptionPane.YES_OPTION
        ) return@attempt
        journal.drop(tab.id)
        servers.disconnect(tab)
        tabs.removeTab(tab)
    }

    override fun dispose() {
        terminal.close()
        servers.close()
        super.dispose()
    }

    private fun closeWindow() {
        draftTimer.stop()
        if (flushDrafts()) {
            dispose()
        } else {
            JOptionPane.showMessageDialog(this, status.text, "Could not close Nishi", JOptionPane.ERROR_MESSAGE)
        }
    }

    private fun commands(): JPopupMenu {
        val shortcut = Toolkit.getDefaultToolkit().menuShortcutKeyMaskEx
        val menu = JPopupMenu()
        fun item(label: String, id: String, key: Int, shift: Boolean = false, action: () -> Unit) {
            val modifiers = shortcut or if (shift) InputEvent.SHIFT_DOWN_MASK else 0
            val stroke = KeyStroke.getKeyStroke(key, modifiers)
            rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, id)
            rootPane.actionMap.put(id, object : AbstractAction() {
                override fun actionPerformed(event: ActionEvent) = action()
            })
            menu.add(JMenuItem(label).apply {
                accelerator = stroke
                addActionListener { action() }
            })
        }
        item("Open File…", "open-file", KeyEvent.VK_O, action = ::chooseFile)
        item("Open Folder…", "open-folder", KeyEvent.VK_O, shift = true, action = ::chooseFolder)
        item("New Buffer", "new-buffer", KeyEvent.VK_N, action = ::newBuffer)
        item("Save", "save", KeyEvent.VK_S) { save() }
        item("Save to New File…", "save-as", KeyEvent.VK_S, shift = true) { save(copy = true) }
        item("Close Tab", "close-tab", KeyEvent.VK_W) { activeTab?.let(::closeTab) }
        menu.addSeparator()
        item("Undo", "undo", KeyEvent.VK_Z) { activeTab?.undo() }
        item("Redo", "redo", KeyEvent.VK_Y) { activeTab?.redo() }
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
            .put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, shortcut or InputEvent.SHIFT_DOWN_MASK), "redo")
        item("Find…", "find", KeyEvent.VK_F) { find.open() }
        item("Replace…", "replace", KeyEvent.VK_H) { find.open(withReplace = true) }
        item("Change Language Mode…", "language-mode", KeyEvent.VK_L, shift = true, action = ::chooseLanguage)
        item("Connect or Disconnect Language Server", "lsp-toggle", KeyEvent.VK_K, shift = true) {
            activeTab?.let(servers::toggle)
        }
        item("Show Hover Documentation", "lsp-hover", KeyEvent.VK_I, shift = true) {
            activeTab?.let(servers::hover)
        }
        item("Go to Definition", "lsp-definition", KeyEvent.VK_D, shift = true) {
            activeTab?.let { servers.navigate(it, LspNavigation.DEFINITION) }
        }
        menu.add(JMenuItem("Go to Declaration").apply {
            addActionListener { activeTab?.let { servers.navigate(it, LspNavigation.DECLARATION) } }
        })
        item("Find References", "lsp-references", KeyEvent.VK_R, shift = true) {
            activeTab?.let { servers.navigate(it, LspNavigation.REFERENCES) }
        }
        menu.addSeparator()
        item("Split Editor", "split", KeyEvent.VK_BACK_SLASH) { activeTab?.split() }
        item("Toggle Terminal", "terminal", KeyEvent.VK_BACK_QUOTE, action = ::toggleTerminal)
        item("Toggle Explorer", "explorer", KeyEvent.VK_B, action = sidebar::toggleExplorer)
        menu.add(JMenuItem("Source Control").apply { addActionListener { sidebar.toggleSourceControl() } })
        openThemes?.let { open ->
            item("Color Theme…", "theme", KeyEvent.VK_T, shift = true) { open(this) }
        }
        item("Editor Settings", "settings", KeyEvent.VK_COMMA, action = sidebar::toggleSettings)
        return menu
    }

    private inline fun attempt(action: () -> Unit) {
        try {
            action()
        } catch (error: Exception) {
            showError(error)
        }
    }

    private fun showError(error: Exception) {
        JOptionPane.showMessageDialog(this, error.message ?: error.toString(), "Nishi", JOptionPane.ERROR_MESSAGE)
    }
}
