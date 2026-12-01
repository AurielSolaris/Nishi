package dev.nishi.desktop

import com.jediterm.core.Color
import com.jediterm.terminal.TerminalColor
import com.jediterm.terminal.TextStyle
import com.jediterm.terminal.emulator.ColorPalette
import com.jediterm.terminal.ui.settings.DefaultSettingsProvider
import dev.nishi.editor.NishiTheme
import dev.nishi.editor.SyntaxKind
import dev.nishi.editor.ThemeContrast
import java.awt.Font
import java.awt.font.FontRenderContext
import kotlin.math.abs

internal class TerminalSettings(initialTheme: NishiTheme = Night.currentTheme) : DefaultSettingsProvider() {
    @Volatile
    private var palette = TerminalPalette(initialTheme)
    var fontSize = Night.editorText

    // JediTerm caches these styles. Resolve token colors at paint time so existing output follows theme changes.
    private val foreground = TerminalColor { palette.foreground }
    private val background = TerminalColor { palette.background }
    private val defaultColors = TextStyle(foreground, background)
    private val selection = TextStyle(TerminalColor { palette.selectionText }, TerminalColor { palette.selection })
    private val searchMatch = TextStyle(TerminalColor { palette.matchText }, TerminalColor { palette.match })
    private val link = TextStyle(TerminalColor { palette.link }, null)
    private val ansi = object : ColorPalette() {
        override fun getForegroundByColorIndex(index: Int): Color = palette.ansi[index]
        override fun getBackgroundByColorIndex(index: Int): Color = palette.ansi[index]
    }

    fun applyTheme(theme: NishiTheme) {
        palette = TerminalPalette(theme)
    }

    override fun getTerminalFont() = terminalFont(fontSize)
    override fun getTerminalFontSize() = fontSize.toFloat()
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getDefaultStyle() = defaultColors

    override fun getDefaultForeground() = foreground
    override fun getDefaultBackground() = background
    override fun getSelectionColor() = selection
    override fun getFoundPatternColor() = searchMatch
    override fun getHyperlinkColor() = link
    override fun getTerminalColorPalette() = ansi
    override fun useAntialiasing() = true
    override fun useInverseSelectionColor() = false
}

private class TerminalPalette(theme: NishiTheme) {
    private val colors = theme.colors
    private val neutral = listOf(colors.primaryBackground, colors.foreground, colors.foregroundSecondary, colors.muted)
        .sortedBy { ThemeContrast.ratio(it, 0xFFFFFF) }
    private fun text(preferred: Int, surface: Int) = Color(ThemeContrast.readable(preferred, surface))

    val background = Color(colors.primaryBackground)
    val foreground = text(colors.foreground, colors.primaryBackground)
    val selection = Color(colors.selection)
    val selectionText = text(colors.foreground, colors.selection)
    val match = Color(colors.primary)
    val matchText = text(colors.foreground, colors.primary)
    val link = text(colors.primary, colors.primaryBackground)
    // Map the standard and bright ANSI slots to their closest semantic or syntax tokens.
    val ansi = listOf(
        neutral.last(), colors.error, colors.pass, colors.warn, colors.primary,
        theme.syntax.getValue(SyntaxKind.KEYWORD), theme.syntax.getValue(SyntaxKind.TYPE), colors.foreground,
        colors.muted, theme.syntax.getValue(SyntaxKind.INVALID), theme.syntax.getValue(SyntaxKind.STRING),
        theme.syntax.getValue(SyntaxKind.PROPERTY), theme.syntax.getValue(SyntaxKind.HEADING),
        theme.syntax.getValue(SyntaxKind.OPERATOR), theme.syntax.getValue(SyntaxKind.VARIABLE), neutral.first(),
    ).map(::Color)
}

internal fun terminalFont(size: Int, preferred: Font = Night.mono(size)): Font {
    val context = FontRenderContext(null, true, true)
    val narrow = preferred.getStringBounds("iiii", context).width
    val wide = preferred.getStringBounds("WWWW", context).width
    return if (abs(narrow - wide) < 0.01) preferred else Font(Font.MONOSPACED, Font.PLAIN, size)
}
