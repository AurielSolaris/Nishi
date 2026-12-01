package dev.nishi.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.Button
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.Typography
import androidx.compose.material.Colors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import dev.nishi.editor.NishiTheme
import dev.nishi.editor.ThemeRegistry
import dev.nishi.editor.ThemeContrast
import dev.nishi.workspace.ThemeFiles
import dev.nishi.workspace.ThemeValues
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Dialog
import javax.swing.JDialog
import javax.swing.WindowConstants

internal fun showThemes(owner: NishiWindow, registry: ThemeRegistry, files: ThemeFiles) {
    val dialog = JDialog(owner, "Themes", Dialog.ModalityType.DOCUMENT_MODAL)
    dialog.defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
    dialog.contentPane = nishiComposePanel {
        ThemePage(registry, files, { theme ->
            if (dialog.isDisplayable) owner.updateTheme(theme)
        }) { saving ->
            dialog.defaultCloseOperation = if (saving) WindowConstants.DO_NOTHING_ON_CLOSE
                else WindowConstants.DISPOSE_ON_CLOSE
        }
    }
    val display = owner.graphicsConfiguration
    val insets = owner.toolkit.getScreenInsets(display)
    dialog.setSize(minOf(560, display.bounds.width - insets.left - insets.right),
        minOf(740, display.bounds.height - insets.top - insets.bottom))
    dialog.setLocationRelativeTo(owner)
    try {
        dialog.isVisible = true
    } finally {
        owner.updateTheme(registry.current)
    }
}

@Composable
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun ThemePage(
    registry: ThemeRegistry,
    files: ThemeFiles,
    preview: (NishiTheme) -> Unit,
    onSaving: (Boolean) -> Unit,
) {
    var current by remember { mutableStateOf(registry.current) }
    var available by remember { mutableStateOf(registry.available()) }
    var values by remember { mutableStateOf(ThemeValues.encode(current)) }
    var name by remember { mutableStateOf("${current.name} Custom") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val candidate = remember(values) { runCatching { ThemeValues.decode(values) } }
    LaunchedEffect(candidate) {
        candidate.getOrNull()?.let(preview)
    }

    fun reset(theme: NishiTheme) {
        current = theme
        values = ThemeValues.encode(theme)
        name = "${theme.name} Custom"
    }

    fun persist(theme: NishiTheme, newTheme: Boolean) {
        saving = true
        onSaving(true)
        error = null
        scope.launch {
            try {
                if (newTheme) {
                    withContext(Dispatchers.IO) { files.saveTheme(theme) }
                    registry.register(theme)
                    available = registry.available()
                }
                withContext(Dispatchers.IO) { files.saveSelection(theme.id) }
                registry.select(theme.id)
                reset(theme)
            } catch (failure: java.io.IOException) {
                error = failure.message ?: "Could not save the theme."
            } finally {
                saving = false
                onSaving(false)
            }
        }
    }

    val colors = current.colors
    val background = colors.primaryBackground
    val textColor = rgb(ThemeContrast.readable(colors.foreground, background))
    val fields = accessibleFieldColors(current)
    NishiComposeTheme(current) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colors.background) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Color theme", style = MaterialTheme.typography.h5)
                available.forEach { theme ->
                    val selected = theme.id == current.id
                    val surface = if (selected) colors.active else colors.secondaryBackground
                    val label = rgb(ThemeContrast.readable(colors.foreground, surface))
                    OutlinedButton(
                        onClick = { persist(theme, newTheme = false) },
                        enabled = !saving && !selected,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = label,
                            disabledContentColor = label,
                            backgroundColor = rgb(surface),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (selected) "${theme.name} (current)" else theme.name, color = label)
                        Spacer(Modifier.width(12.dp))
                        listOf(theme.colors.primaryBackground, theme.colors.secondaryBackground, theme.colors.primary)
                            .forEach { color -> Box(Modifier.padding(2.dp).size(14.dp).background(rgb(color))) }
                    }
                }
                Text("Customize", style = MaterialTheme.typography.h6)
                Text("Valid changes preview in the workbench. Save a copy to keep them.")
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
                    label = { Text("Custom theme name") }, singleLine = true, enabled = !saving, colors = fields)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !saving && name.isNotBlank() && candidate.isSuccess,
                        onClick = {
                            val id = "custom-${UUID.randomUUID()}"
                            persist(candidate.getOrThrow().copy(id = id, name = name.trim()), newTheme = true)
                        },
                    ) {
                        Text("Save as New Theme", color = if (!saving && name.isNotBlank() && candidate.isSuccess)
                            MaterialTheme.colors.onPrimary else Color.Unspecified)
                    }
                    OutlinedButton({ reset(current) }, enabled = !saving,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = textColor)) { Text("Reset Preview") }
                }
                error?.let { Text(it, color = MaterialTheme.colors.error) }
                candidate.exceptionOrNull()?.let {
                    Text(it.message ?: "Enter a valid theme value.", color = MaterialTheme.colors.error)
                }
                values.filterKeys { it != "id" && it != "name" }.forEach { (key, value) ->
                    OutlinedTextField(
                        value, { values = values + (key to it) }, Modifier.fillMaxWidth(),
                        label = { Text(key) }, singleLine = true, enabled = !saving, colors = fields,
                        trailingIcon = if (key.startsWith("font-")) null else {
                            {
                                value.takeIf { it.startsWith("#") && it.length == 7 }
                                    ?.drop(1)?.toIntOrNull(16)?.takeIf { it in 0..0xFFFFFF }
                                    ?.let { Box(Modifier.size(18.dp).background(rgb(it))) }
                            }
                        },
                    )
                }
                val fonts = candidate.getOrNull()?.typography ?: current.typography
                Text("Font preview", style = MaterialTheme.typography.subtitle1)
                Text("Serif · ${fonts.serif}", fontFamily = FontFamily(fonts.serif))
                Text("Mono · ${fonts.mono}", fontFamily = FontFamily(fonts.mono))
                Text("Emoji · ${fonts.emoji} 🌙", fontFamily = FontFamily(fonts.emoji))
                Text(files.themesDirectory.toString(), color = rgb(ThemeContrast.readable(colors.foregroundSecondary, background)))
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
internal fun NishiComposeTheme(theme: NishiTheme, content: @Composable () -> Unit) {
    val colors = theme.colors
    val typography = Typography(defaultFontFamily = FontFamily(theme.typography.ui))
    MaterialTheme(typography = typography.copy(
        body1 = typography.body1.copy(fontSize = Night.bodyText.sp),
        body2 = typography.body2.copy(fontSize = Night.bodyText.sp),
        subtitle1 = typography.subtitle1.copy(fontSize = Night.headingText.sp),
        subtitle2 = typography.subtitle2.copy(fontSize = Night.bodyText.sp),
        caption = typography.caption.copy(fontSize = Night.smallText.sp),
        button = typography.button.copy(fontSize = Night.bodyText.sp, letterSpacing = 0.sp),
    ), colors = Colors(
        isLight = ThemeContrast.ratio(0x000000, colors.primaryBackground) >
            ThemeContrast.ratio(0xFFFFFF, colors.primaryBackground),
        primary = rgb(colors.primary),
        primaryVariant = rgb(colors.primary),
        secondary = rgb(colors.secondary),
        secondaryVariant = rgb(colors.secondary),
        background = rgb(colors.primaryBackground),
        surface = rgb(colors.secondaryBackground),
        onPrimary = rgb(ThemeContrast.readable(colors.foreground, colors.primary)),
        onSecondary = rgb(ThemeContrast.readable(colors.foreground, colors.secondary)),
        onBackground = rgb(ThemeContrast.readable(colors.foreground, colors.primaryBackground)),
        onSurface = rgb(ThemeContrast.readable(colors.foreground, colors.secondaryBackground)),
        error = rgb(ThemeContrast.readable(colors.error, colors.primaryBackground)),
        onError = rgb(ThemeContrast.readable(colors.foreground, colors.error)),
    ), content = content)
}

internal fun nishiComposePanel(content: @Composable () -> Unit): ComposePanel {
    configureComposeRenderer()
    return ComposePanel().apply { setContent(content) }
}

internal fun rgb(value: Int) = Color(value or (0xFF shl 24))

@Composable
internal fun accessibleFieldColors(theme: NishiTheme): androidx.compose.material.TextFieldColors {
    val colors = theme.colors
    val background = colors.primaryBackground
    val focus = rgb(ThemeContrast.readable(colors.focus, background))
    val text = rgb(ThemeContrast.readable(colors.foreground, background))
    val border = rgb(ThemeContrast.readable(colors.border, background, ThemeContrast.INDICATOR))
    return TextFieldDefaults.outlinedTextFieldColors(
        textColor = text, cursorColor = focus,
        focusedLabelColor = focus, unfocusedLabelColor = text,
        focusedBorderColor = focus, unfocusedBorderColor = border,
    )
}
