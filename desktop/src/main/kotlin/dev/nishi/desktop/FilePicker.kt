package dev.nishi.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nishi.editor.ThemeContrast
import java.awt.Component
import java.awt.Dialog
import java.awt.event.KeyEvent
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import javax.swing.AbstractAction
import javax.swing.JComponent
import javax.swing.JDialog
import javax.swing.KeyStroke
import javax.swing.SwingUtilities
import javax.swing.WindowConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class FilePickerMode(val title: String, val action: String) {
    OPEN("Open File", "Open"),
    FOLDER("Open Folder", "Open Folder"),
    SAVE("Save to New File", "Save"),
}

internal fun interface FilePicker {
    fun choose(owner: Component, mode: FilePickerMode, directory: Path?, suggestedName: String?): Path?
}

internal val desktopFilePicker = FilePicker { owner, mode, directory, suggestedName ->
    var selected: Path? = null
    val window = SwingUtilities.getWindowAncestor(owner) ?: owner as? java.awt.Window
    val dialog = JDialog(window, mode.title, Dialog.ModalityType.DOCUMENT_MODAL)
    fun finish(path: Path?) {
        // Dispose after the active Compose/Skiko callback has returned.
        SwingUtilities.invokeLater {
            if (dialog.isDisplayable) {
                selected = path
                dialog.dispose()
            }
        }
    }
    dialog.defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
    dialog.rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel-picker")
    dialog.rootPane.actionMap.put("cancel-picker", object : AbstractAction() {
        override fun actionPerformed(event: java.awt.event.ActionEvent) = finish(null)
    })
    dialog.contentPane = nishiComposePanel {
        NishiComposeTheme(Night.currentTheme) {
            FilePickerPage(mode, directory ?: Path.of(System.getProperty("user.home")), suggestedName, ::finish)
        }
    }
    val monitor = owner.graphicsConfiguration ?: dialog.graphicsConfiguration
    val insets = dialog.toolkit.getScreenInsets(monitor)
    dialog.setSize(
        minOf(650, monitor.bounds.width - insets.left - insets.right),
        minOf(520, monitor.bounds.height - insets.top - insets.bottom),
    )
    dialog.setLocationRelativeTo(owner)
    dialog.isVisible = true
    selected
}

private data class PickerEntry(val path: Path, val folder: Boolean)

@Composable
private fun FilePickerPage(mode: FilePickerMode, initial: Path, suggested: String?, finish: (Path?) -> Unit) {
    var directory by remember { mutableStateOf(initial) }
    var location by remember { mutableStateOf(initial.toString()) }
    var name by remember { mutableStateOf(suggested.orEmpty()) }
    var entries by remember { mutableStateOf<List<PickerEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun navigate(path: Path) {
        directory = path
        location = path.toString()
        if (mode != FilePickerMode.SAVE) name = ""
        error = null
    }

    fun go() {
        try {
            navigate(directory.resolve(Path.of(location)).normalize())
        } catch (failure: InvalidPathException) {
            error = failure.reason
        }
    }

    fun accept() {
        if (loading || checking || (mode != FilePickerMode.FOLDER && name.isBlank())) return
        val folder = directory
        val filename = name
        checking = true
        error = null
        scope.launch {
            try {
                val path = withContext(Dispatchers.IO) {
                    if (mode == FilePickerMode.FOLDER) {
                        require(Files.isDirectory(folder)) { "Choose an accessible folder." }
                        folder
                    } else {
                        val leaf = Path.of(filename)
                        require(!leaf.isAbsolute && leaf.nameCount == 1 && filename !in setOf(".", "..")) {
                            "Enter a file name. Use the folder field to change folders."
                        }
                        val file = folder.resolve(leaf)
                        if (mode == FilePickerMode.OPEN) require(Files.isRegularFile(file)) { "Choose an existing file." }
                        else require(Files.isDirectory(folder) && Files.notExists(file)) { "Choose a new file in an existing folder." }
                        file
                    }
                }
                finish(path)
            } catch (failure: IllegalArgumentException) {
                error = failure.message
            } catch (failure: SecurityException) {
                error = failure.message
            } finally {
                checking = false
            }
        }
    }

    LaunchedEffect(directory) {
        loading = true
        entries = emptyList()
        try {
            entries = withContext(Dispatchers.IO) {
                Files.newDirectoryStream(directory).use { children ->
                    children.mapNotNull { child ->
                        val isFolder = Files.isDirectory(child)
                        PickerEntry(child, isFolder).takeIf { isFolder || mode != FilePickerMode.FOLDER }
                    }.sortedWith(compareByDescending<PickerEntry> { it.folder }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.path.fileName.toString() })
                }
            }
        } catch (failure: IOException) {
            error = failure.message ?: "Could not read this folder."
        } catch (failure: SecurityException) {
            error = failure.message ?: "Could not access this folder."
        } finally {
            loading = false
        }
    }

    val theme = Night.currentTheme
    val fields = accessibleFieldColors(theme)
    val textButtons = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colors.onBackground)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colors.background) {
        Column(
            Modifier.fillMaxSize().onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                    finish(null)
                    true
                } else false
            }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ directory.parent?.let(::navigate) }, enabled = directory.parent != null && !checking, colors = textButtons) {
                    Text("Up")
                }
                OutlinedTextField(
                    location, { location = it }, Modifier.weight(1f).enterAction(::go),
                    label = { Text("Folder") }, singleLine = true, enabled = !checking, colors = fields,
                )
                TextButton(::go, enabled = location.isNotBlank() && !checking, colors = textButtons) { Text("Go") }
            }
            Divider()
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                if (loading) item { Text("Loading…", Modifier.padding(8.dp)) }
                if (!loading && entries.isEmpty()) item { Text("No items to show", Modifier.padding(8.dp)) }
                items(entries, key = { it.path.toString() }) { entry ->
                    val filename = entry.path.fileName.toString()
                    val selected = !entry.folder && name == filename
                    val surface = if (selected) theme.colors.selection else theme.colors.primaryBackground
                    Surface(color = rgb(surface)) {
                        Text(
                            if (entry.folder) "$filename/" else filename,
                            Modifier.fillMaxWidth().heightIn(min = 36.dp).clickable(enabled = !checking) {
                                if (entry.folder) navigate(entry.path) else name = filename
                            }.padding(horizontal = 10.dp, vertical = 8.dp),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = rgb(ThemeContrast.readable(theme.colors.foreground, surface)),
                        )
                    }
                }
            }
            if (mode != FilePickerMode.FOLDER) OutlinedTextField(
                name, { name = it }, Modifier.fillMaxWidth().enterAction(::accept),
                label = { Text("File name") }, singleLine = true, enabled = !checking, colors = fields,
            )
            error?.let { Text(it, color = MaterialTheme.colors.error, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton({ finish(null) }, colors = textButtons) { Text("Cancel") }
                Button(::accept, enabled = !loading && !checking && (mode == FilePickerMode.FOLDER || name.isNotBlank())) {
                    Text(mode.action)
                }
            }
        }
    }
}

private fun Modifier.enterAction(action: () -> Unit) = onPreviewKeyEvent {
    if (it.key == Key.Enter && it.type == KeyEventType.KeyDown) {
        action()
        true
    } else false
}
