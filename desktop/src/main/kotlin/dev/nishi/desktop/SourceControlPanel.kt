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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.nishi.workspace.GitRepository
import java.nio.file.Path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SourceControlPanel(
    directory: Path?,
    refresh: Int,
    chooseFolder: () -> Unit,
    chooseCloneDestination: ((Path) -> Unit) -> Unit,
    openClonedFolder: (Path) -> Unit,
) {
    var repository by remember(directory) { mutableStateOf<GitRepository?>(null) }
    var status by remember(directory) { mutableStateOf<GitRepository.Status?>(null) }
    var message by remember(directory) { mutableStateOf("") }
    var error by remember(directory) { mutableStateOf<String?>(null) }
    var statusError by remember(directory) { mutableStateOf<String?>(null) }
    var notice by remember(directory) { mutableStateOf<String?>(null) }
    var preview by remember(directory) { mutableStateOf<Pair<String, String>?>(null) }
    var loading by remember(directory) { mutableStateOf(directory != null) }
    var busy by remember { mutableStateOf(false) }
    var manualRefresh by remember { mutableStateOf(0) }
    var cloning by remember(directory) { mutableStateOf(false) }
    var source by remember(directory) { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun runGit(action: suspend () -> Unit) {
        if (busy || loading) return
        busy = true
        error = null
        notice = null
        scope.launch {
            try {
                action()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                error = failure.message ?: "Git command failed."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(directory, refresh, manualRefresh, busy) {
        if (busy || directory == null) return@LaunchedEffect
        loading = true
        try {
            val (repo, snapshot) = withContext(Dispatchers.IO) {
                val repo = GitRepository.find(directory)
                repo to repo?.status()
            }
            repository = repo
            status = snapshot
            statusError = null
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            repository = null
            status = null
            statusError = failure.message ?: "Could not read Git status."
        } finally {
            loading = false
        }
    }
    val ready = !loading && !busy
    val primaryAction = Modifier.fillMaxWidth().heightIn(min = Night.railButton.dp)
    val repo = repository
    val snapshot = status
    val shownDiff = preview
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colors.surface) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Source Control", Modifier.weight(1f), style = MaterialTheme.typography.subtitle1)
                if (directory != null) {
                    TextButton({
                        error = null
                        manualRefresh++
                    }, enabled = ready) { Text("Refresh") }
                }
            }
            Divider()
            (error ?: statusError.takeUnless { cloning })?.let { Text(it, color = MaterialTheme.colors.error, maxLines = 4) }
            notice?.let { Text(it, maxLines = 2) }
            when {
                cloning -> Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        source, { source = it }, Modifier.fillMaxWidth(), enabled = ready,
                        label = { Text("Repository URL or path") }, singleLine = true,
                        colors = accessibleFieldColors(Night.currentTheme),
                    )
                    Text("Choose an empty folder for the clone.", Modifier.padding(vertical = 8.dp))
                    Button({
                        chooseCloneDestination { destination ->
                            runGit {
                                val remote = source.trim()
                                withContext(Dispatchers.IO) { GitRepository.clone(remote, destination) }
                                cloning = false
                                openClonedFolder(destination)
                            }
                        }
                    }, primaryAction, enabled = ready && source.isNotBlank()) { Text("Choose Folder…") }
                    TextButton({ cloning = false }, enabled = ready) { Text("Cancel") }
                }
                loading && snapshot == null -> Text("Checking Git status…")
                shownDiff != null -> {
                    TextButton({ preview = null }) { Text("Back to Changes") }
                    Text(shownDiff.first, style = MaterialTheme.typography.subtitle2)
                    SelectionContainer(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Text(
                            shownDiff.second,
                            fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.caption,
                        )
                    }
                }
                repo == null || snapshot == null -> Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(if (directory == null) {
                        "Open a folder to view Git changes, or clone a repository."
                    } else if (statusError != null) {
                        "Git status is unavailable for this folder."
                    } else {
                        "Initialize a Git repository here, or open an existing repository."
                    })
                    Button(chooseFolder, primaryAction, enabled = ready) { Text("Open Folder") }
                    Button({ error = null; cloning = true }, primaryAction, enabled = ready) { Text("Clone Repository") }
                    if (directory != null && statusError == null) {
                        TextButton({
                            runGit { withContext(Dispatchers.IO) { GitRepository.initialize(directory) } }
                        }, Modifier.fillMaxWidth(), enabled = ready) { Text("Initialize Repository") }
                    }
                }
                else -> {
                    Text(snapshot.branch, style = MaterialTheme.typography.subtitle2)
                    OutlinedTextField(
                        message, { message = it }, Modifier.fillMaxWidth(), enabled = ready,
                        label = { Text("Commit message") }, maxLines = 3,
                        colors = accessibleFieldColors(Night.currentTheme),
                    )
                    Button({
                        runGit {
                            notice = withContext(Dispatchers.IO) { repo.commit(message) }
                            message = ""
                        }
                    }, primaryAction, enabled = ready && message.isNotBlank() &&
                        snapshot.changes.any { it.staged } && snapshot.changes.none { it.conflicted }) { Text("Commit") }
                    val staged = snapshot.changes.filter { it.staged }
                    val unstaged = snapshot.changes.filter { it.unstaged }
                    LazyColumn(Modifier.weight(1f)) {
                        if (staged.isEmpty() && unstaged.isEmpty()) item { Text("Working tree clean") }
                        for ((isStaged, changes) in listOf(true to staged, false to unstaged)) {
                            if (changes.isEmpty()) continue
                            item { Text(if (isStaged) "Staged Changes" else "Changes", Modifier.padding(vertical = 8.dp)) }
                            items(changes, key = { "$isStaged:${it.path}" }) { change ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    val code = if (change.conflicted) "U" else if (isStaged) change.index else change.worktree
                                    Text(
                                        "$code  ${change.path}",
                                        Modifier.weight(1f).clickable(enabled = ready) {
                                            runGit {
                                                preview = change.path to withContext(Dispatchers.IO) { repo.diff(change, isStaged) }
                                            }
                                        }.padding(vertical = 6.dp),
                                        style = MaterialTheme.typography.body2,
                                    )
                                    TextButton({
                                        runGit {
                                            withContext(Dispatchers.IO) {
                                                if (isStaged) repo.unstage(change.path) else repo.stage(change.path)
                                            }
                                        }
                                    }, enabled = ready) { Text(if (isStaged) "Unstage" else "Stage") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
