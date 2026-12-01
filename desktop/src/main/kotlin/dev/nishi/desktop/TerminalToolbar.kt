package dev.nishi.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Surface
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nishi.editor.NishiTheme
import dev.nishi.editor.ThemeContrast

internal data class TerminalToolbarColors(val background: Int, val text: Int, val status: Int, val focus: Int) {
    companion object {
        fun from(theme: NishiTheme): TerminalToolbarColors {
            val surface = theme.colors.primaryBackground
            return TerminalToolbarColors(
                surface,
                ThemeContrast.readable(theme.colors.foreground, surface),
                ThemeContrast.readable(theme.colors.muted, surface),
                ThemeContrast.readable(theme.colors.focus, surface, ThemeContrast.INDICATOR),
            )
        }
    }
}

@Composable
internal fun TerminalToolbar(
    theme: NishiTheme,
    profiles: List<TerminalShell>,
    selected: TerminalShell?,
    active: Boolean,
    status: String,
    focusRequest: Int,
    select: (TerminalShell) -> Unit,
    runOrStop: () -> Unit,
    hide: () -> Unit,
    focusGrid: () -> Boolean,
) {
    var expanded by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val colors = TerminalToolbarColors.from(theme)
    val shellEnabled = !active && profiles.isNotEmpty()
    val canRun = active || selected != null
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) focus.requestFocus()
    }
    LaunchedEffect(shellEnabled) {
        if (!shellEnabled) expanded = false
    }
    Surface(
        Modifier.fillMaxSize().onPreviewKeyEvent {
            it.type == KeyEventType.KeyDown && it.key == Key.F6 && focusGrid()
        },
        color = rgb(colors.background),
        contentColor = rgb(colors.text),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Terminal", Modifier.semantics { heading() }, style = MaterialTheme.typography.subtitle2)
                Box(Modifier.weight(1f)) {
                    TerminalControl(
                        selected?.let { "Shell: ${it.name}" } ?: "Shell profile",
                        { expanded = true }, colors,
                        modifier = Modifier.fillMaxWidth(), enabled = shellEnabled,
                    )
                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                        val surface = theme.colors.secondaryBackground
                        val menuFocus = rgb(ThemeContrast.readable(theme.colors.focus, surface, ThemeContrast.INDICATOR))
                        for (shell in profiles) {
                            DropdownMenuItem(
                                onClick = {
                                    select(shell)
                                    expanded = false
                                },
                                modifier = Modifier.terminalFocusRing(menuFocus),
                            ) {
                                Text(
                                    shell.name,
                                    color = rgb(ThemeContrast.readable(theme.colors.foreground, surface)),
                                    style = MaterialTheme.typography.body2,
                                )
                            }
                        }
                    }
                }
                TerminalControl(
                    if (active) "Stop" else "Start",
                    runOrStop, colors, modifier = if (canRun) Modifier.focusRequester(focus) else Modifier,
                    enabled = canRun,
                )
                TerminalControl("Hide terminal", hide, colors, modifier = if (!canRun) {
                    Modifier.focusRequester(focus)
                } else Modifier)
            }
            Text(
                status, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                color = rgb(colors.status), style = MaterialTheme.typography.caption,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TerminalControl(
    label: String,
    action: () -> Unit,
    colors: TerminalToolbarColors,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(6.dp)
    OutlinedButton(
        onClick = action,
        modifier = modifier.heightIn(min = Night.railButton.dp).terminalFocusRing(rgb(colors.focus)),
        enabled = enabled,
        shape = shape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        border = BorderStroke(1.dp, rgb(colors.status)),
        colors = ButtonDefaults.outlinedButtonColors(
            backgroundColor = rgb(colors.background),
            contentColor = rgb(colors.text),
            disabledContentColor = rgb(colors.status),
        ),
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Modifier.terminalFocusRing(color: Color): Modifier {
    var focused by remember { mutableStateOf(false) }
    return onFocusChanged { focused = it.isFocused }
        .border(2.dp, if (focused) color else Color.Transparent, RoundedCornerShape(6.dp))
}
