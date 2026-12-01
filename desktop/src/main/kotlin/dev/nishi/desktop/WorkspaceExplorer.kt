package dev.nishi.desktop

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nishi.editor.NishiTheme
import dev.nishi.editor.ThemeContrast
import dev.nishi.workspace.DirectoryEntry
import dev.nishi.workspace.Workspace
import dev.nishi.workspace.WorkspaceFile
import java.awt.BorderLayout
import java.util.concurrent.ExecutionException
import javax.swing.JPanel
import javax.swing.SwingWorker

internal class WorkspaceExplorer(
    private val openFile: (Workspace, WorkspaceFile) -> Unit,
    private val reportError: (Exception) -> Unit,
) : JPanel(BorderLayout()) {
    private data class RowEntry(val entry: DirectoryEntry, val depth: Int)

    private var workspace: Workspace? = null
    private var generation = 0
    private var children by mutableStateOf<Map<WorkspaceFile?, List<DirectoryEntry>>>(emptyMap())
    private var expanded by mutableStateOf<Set<WorkspaceFile>>(emptySet())
    private var pending by mutableStateOf<Set<WorkspaceFile>>(emptySet())
    private var selection by mutableStateOf<WorkspaceFile?>(null)
    private var theme by mutableStateOf(Night.currentTheme)

    val rootEntries: List<DirectoryEntry> get() = children[null].orEmpty()

    init {
        name = "workspace-explorer"
        add(nishiComposePanel {
            NishiComposeTheme(theme) { ExplorerContent() }
        }, BorderLayout.CENTER)
    }

    fun updateTheme(theme: NishiTheme) {
        this.theme = theme
    }

    fun mount(workspace: Workspace) {
        val entries = workspace.list()
        generation++
        this.workspace = workspace
        children = mapOf(null to entries)
        expanded = emptySet()
        pending = emptySet()
        selection = null
    }

    fun activate(entry: DirectoryEntry) {
        val mounted = workspace?.takeIf { it.root == entry.file.root } ?: return
        selection = entry.file
        if (entry.isDirectory) {
            if (entry.file in expanded) expanded -= entry.file
            else expand(mounted, entry.file)
        } else openFile(mounted, entry.file)
    }

    private fun expand(mounted: Workspace, directory: WorkspaceFile) {
        expanded += directory
        if (directory in children || directory in pending) return
        val requestedGeneration = generation
        pending += directory
        object : SwingWorker<List<DirectoryEntry>, Unit>() {
            override fun doInBackground() = mounted.list(directory)

            override fun done() {
                if (requestedGeneration != generation) return
                pending -= directory
                try {
                    children += directory to get()
                } catch (failure: ExecutionException) {
                    expanded -= directory
                    reportError(failure.cause as? Exception ?: failure)
                }
            }
        }.execute()
    }

    private fun rows(): List<RowEntry> = buildList {
        fun append(parent: WorkspaceFile?, depth: Int) {
            for (entry in children[parent].orEmpty()) {
                add(RowEntry(entry, depth))
                if (entry.file in expanded) append(entry.file, depth + 1)
            }
        }
        append(null, 0)
    }

    private fun move(rows: List<RowEntry>, key: Key): Boolean {
        if (rows.isEmpty()) return false
        val index = rows.indexOfFirst { it.entry.file == selection }
        val current = rows.getOrNull(index)
        when (key) {
            Key.DirectionUp -> selection = rows[(index - 1).coerceAtLeast(0)].entry.file
            Key.DirectionDown -> selection = rows[(index + 1).coerceAtMost(rows.lastIndex)].entry.file
            Key.MoveHome -> selection = rows.first().entry.file
            Key.MoveEnd -> selection = rows.last().entry.file
            Key.DirectionLeft -> if (current != null) {
                if (current.entry.file in expanded) expanded -= current.entry.file
                else (index - 1 downTo 0).firstOrNull { rows[it].depth < current.depth }
                    ?.let { selection = rows[it].entry.file }
            }
            Key.DirectionRight -> if (current?.entry?.isDirectory == true) {
                val folder = current.entry.file
                if (folder !in expanded) workspace?.let { expand(it, folder) }
                else children[folder]?.firstOrNull()?.let { selection = it.file }
            }
            Key.Enter, Key.Spacebar -> current?.let { activate(it.entry) }
            else -> return false
        }
        return true
    }

    @Composable
    private fun ExplorerContent() {
        val rows = remember(children, expanded) { rows() }
        val listState = rememberLazyListState()
        val focus = remember { FocusRequester() }
        var hasFocus by remember { mutableStateOf(false) }
        LaunchedEffect(selection, rows) {
            val index = rows.indexOfFirst { it.entry.file == selection }
            if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
                listState.scrollToItem(index)
            }
        }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colors.surface)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(end = 9.dp).focusRequester(focus)
                    .onFocusChanged { state ->
                        hasFocus = state.hasFocus
                        if (state.hasFocus && selection == null) selection = rows.firstOrNull()?.entry?.file
                    }
                    .onPreviewKeyEvent { it.type == KeyEventType.KeyDown && move(rows, it.key) }
                    .focusable(),
                state = listState,
            ) {
                if (rows.isEmpty()) item { Text("No files to show", Modifier.padding(10.dp)) }
                items(rows, key = { it.entry.file.relativePath }) { row ->
                    val entry = row.entry
                    val isSelected = entry.file == selection
                    val isExpanded = entry.file in expanded
                    val surface = if (isSelected) theme.colors.selection else theme.colors.secondaryBackground
                    val label = if (entry.isDirectory) theme.components.folderForeground else theme.colors.foreground
                    val icon = rgb(ThemeContrast.readable(theme.colors.primary, surface, ThemeContrast.INDICATOR))
                    val focusBorder = if (isSelected && hasFocus) Modifier.border(
                        2.dp, rgb(ThemeContrast.readable(theme.colors.focus, surface, ThemeContrast.INDICATOR)),
                    ) else Modifier
                    Row(
                        Modifier.fillMaxWidth().height(Night.controlSize.dp)
                            .background(rgb(surface)).then(focusBorder)
                            .semantics { selected = isSelected }
                            .clickable {
                                focus.requestFocus()
                                activate(entry)
                            }.padding(start = (6 + minOf(row.depth, 6) * 13).dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (entry.isDirectory) {
                            ExplorerIcon(if (isExpanded) "chevron-down" else "chevron-right", Night.smallIcon, icon)
                            ExplorerIcon(if (isExpanded) "folder-open" else "folder", Night.controlIcon, icon)
                        } else {
                            Spacer(Modifier.size(Night.smallIcon.dp))
                            ExplorerIcon(WorkbenchIcons.file(entry.file.name), Night.controlIcon,
                                rgb(ThemeContrast.readable(label, surface, ThemeContrast.INDICATOR)))
                        }
                        Text(
                            entry.file.name + if (entry.file in pending) "…" else "",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.body2,
                            color = rgb(ThemeContrast.readable(label, surface)),
                        )
                    }
                }
            }
            VerticalScrollbar(
                rememberScrollbarAdapter(listState),
                Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun ExplorerIcon(name: String, size: Int, tint: Color = MaterialTheme.colors.onSurface) {
    Icon(painterResource("dev/nishi/desktop/icons/$name.svg"), contentDescription = null,
        modifier = Modifier.size(size.dp), tint = tint)
}
