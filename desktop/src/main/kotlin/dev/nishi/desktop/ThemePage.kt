package dev.nishi.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.Typography
import androidx.compose.material.darkColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontFamily
import dev.nishi.editor.NishiTheme
import dev.nishi.editor.ThemeRegistry
import dev.nishi.workspace.ThemeFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Dialog
import javax.swing.JDialog
import javax.swing.JFrame
import javax.swing.WindowConstants

internal fun showThemes(owner: JFrame, registry: ThemeRegistry, files: ThemeFiles) {
    val dialog = JDialog(owner, "Themes", Dialog.ModalityType.DOCUMENT_MODAL)
    dialog.defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
    dialog.contentPane = nishiComposePanel {
        ThemePage(registry, files) { saving ->
            dialog.defaultCloseOperation = if (saving) WindowConstants.DO_NOTHING_ON_CLOSE
                else WindowConstants.DISPOSE_ON_CLOSE
        }
    }
    dialog.setSize(440, 440)
    dialog.setLocationRelativeTo(owner)
    dialog.isVisible = true
}

@Composable
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun ThemePage(registry: ThemeRegistry, files: ThemeFiles, onSaving: (Boolean) -> Unit) {
    var current by remember { mutableStateOf(registry.current) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DisposableEffect(registry) {
        val listener = registry.addListener { current = it }
        onDispose { listener.close() }
    }
    val colors = current.colors
    fun rgb(value: Int) = Color(value or (0xFF shl 24))
    NishiComposeTheme(current) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colors.background) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("Color theme", style = MaterialTheme.typography.h5)
                Spacer(Modifier.height(12.dp))
                registry.available().forEach { theme ->
                    val selected = theme.id == current.id
                    OutlinedButton(
                        onClick = {
                            saving = true
                            onSaving(true)
                            error = null
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { files.saveSelection(theme.id) }
                                    registry.select(theme.id)
                                } catch (failure: java.io.IOException) {
                                    error = failure.message ?: "Could not save theme selection."
                                } finally {
                                    saving = false
                                    onSaving(false)
                                }
                            }
                        },
                        enabled = !saving && !selected,
                        colors = ButtonDefaults.outlinedButtonColors(
                            disabledContentColor = rgb(colors.muted),
                            backgroundColor = rgb(if (selected) colors.active else colors.secondaryBackground),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (selected) "${theme.name} (current)" else theme.name)
                        Spacer(Modifier.width(12.dp))
                        listOf(theme.colors.primaryBackground, theme.colors.secondaryBackground, theme.colors.primary)
                            .forEach { color ->
                                Box(Modifier.padding(2.dp).size(14.dp).background(rgb(color)))
                            }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Font preview", style = MaterialTheme.typography.subtitle1)
                Text("Serif · ${current.typography.serif}", fontFamily = FontFamily(current.typography.serif))
                Text("Mono · ${current.typography.mono}", fontFamily = FontFamily(current.typography.mono))
                Text("Emoji · ${current.typography.emoji} 🌙", fontFamily = FontFamily(current.typography.emoji))
                error?.let { Text(it, color = MaterialTheme.colors.error) }
                Spacer(Modifier.height(12.dp))
                Text("Custom themes", style = MaterialTheme.typography.subtitle1)
                Text(files.themesDirectory.toString(), color = rgb(colors.foregroundSecondary))
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
internal fun NishiComposeTheme(theme: NishiTheme, content: @Composable () -> Unit) {
    val colors = theme.colors
    fun rgb(value: Int) = Color(value or (0xFF shl 24))
    MaterialTheme(typography = Typography(defaultFontFamily = FontFamily(theme.typography.ui)), colors = darkColors(
        primary = rgb(colors.primary),
        secondary = rgb(colors.secondary),
        background = rgb(colors.primaryBackground),
        surface = rgb(colors.secondaryBackground),
        onBackground = rgb(colors.foreground),
        onSurface = rgb(colors.foreground),
        error = rgb(colors.error),
    ), content = content)
}

internal fun nishiComposePanel(content: @Composable () -> Unit): ComposePanel {
    configureComposeRenderer()
    return ComposePanel().apply { setContent(content) }
}
