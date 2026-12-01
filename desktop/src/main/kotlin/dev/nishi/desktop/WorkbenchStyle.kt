package dev.nishi.desktop

import com.github.weisj.jsvg.SVGDocument
import com.github.weisj.jsvg.parser.SVGLoader
import com.github.weisj.jsvg.view.ViewBox
import dev.nishi.editor.DefaultThemes
import dev.nishi.editor.NishiTheme
import dev.nishi.editor.SyntaxKind
import dev.nishi.editor.ThemeContrast
import java.awt.Color
import java.awt.Component
import java.awt.Cursor
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import javax.swing.AbstractButton
import javax.swing.Icon
import javax.swing.JButton
import javax.swing.JLabel
import javax.swing.JScrollPane
import javax.swing.UIManager
import javax.swing.border.EmptyBorder
import javax.swing.plaf.UIResource
import javax.swing.plaf.FontUIResource
import javax.swing.plaf.basic.BasicScrollBarUI

internal fun Graphics2D.smoothText() {
    setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
}

internal object Night {
    private var theme = DefaultThemes.dark
    val currentTheme: NishiTheme get() = theme

    private fun token(resolve: (NishiTheme) -> Int): Color = object : Color(resolve(theme)), UIResource {
        override fun getRGB(): Int = resolve(theme) or (0xFF shl 24)
    }
    val settingsButtonText = token { ThemeContrast.readable(it.colors.foreground, it.components.chrome) }
    val settingsFocus = token { ThemeContrast.readable(it.colors.focus, it.colors.secondaryBackground, ThemeContrast.INDICATOR) }
    val editor = token { it.colors.primaryBackground }
    val panel = token { it.colors.secondaryBackground }
    val chrome = token { it.components.chrome }
    val border = token { it.colors.border }
    val text = token { it.colors.foreground }
    val muted = token { it.colors.muted }
    val editorScrollThumb = token {
        ThemeContrast.readable(it.colors.muted, it.colors.primaryBackground, ThemeContrast.INDICATOR)
    }
    val bright = token { it.colors.foregroundSecondary }
    val accent = token { it.colors.primary }
    val editorAccentText = token { ThemeContrast.readable(it.colors.primary, it.colors.primaryBackground) }
    val focus = token { it.colors.focus }
    val hover = token { it.colors.hover }
    val currentLine = token { it.components.currentLine }
    val selection = token { it.colors.selection }
    val star = token { it.colors.warn }
    val success = token { it.colors.pass }
    val danger = token { it.colors.error }

    const val smallText = 14
    const val bodyText = 16
    const val headingText = 18
    const val welcomeTitle = 38
    const val editorText = 16

    const val smallIcon = 16
    const val controlIcon = 18
    const val railIcon = 24
    const val controlSize = 32
    const val railButton = 44
    const val titleHeight = 44
    const val tabHeight = 44
    const val statusHeight = 32
    const val railWidth = 56
    const val sidebarWidth = 280
    const val terminalToolbarHeight = 76
    const val terminalMinHeight = 220
    const val terminalHeight = 264

    private val fonts by lazy { GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet() }
    private fun family(requested: String, fallback: String): String =
        if (requested in fonts || requested in setOf("Dialog", "Serif", "SansSerif", "Monospaced")) requested
        else fallback

    private val uiFamily: String get() = if (theme.typography.ui == "SansSerif" && "Segoe UI" in fonts)
        "Segoe UI" else family(theme.typography.ui, Font.SANS_SERIF)

    private val monoFamily: String get() = if (theme.typography.mono == "Monospaced")
        listOf("Cascadia Code", "JetBrains Mono", "Consolas").firstOrNull { it in fonts } ?: Font.MONOSPACED
    else family(theme.typography.mono, Font.MONOSPACED)

    private class ThemeFont(family: String, style: Int, size: Int, val mono: Boolean) : Font(family, style, size)

    fun ui(size: Int = bodyText, bold: Boolean = false): Font =
        ThemeFont(uiFamily, if (bold) Font.BOLD else Font.PLAIN, size, mono = false)

    fun mono(size: Int = editorText): Font = ThemeFont(monoFamily, Font.PLAIN, size, mono = true)
    fun syntax(kind: SyntaxKind): Color = Color(theme.syntax.getValue(kind))

    fun apply(theme: NishiTheme, root: Component? = null) {
        this.theme = theme
        install()
        if (root != null) {
            refreshFonts(root)
            root.invalidate()
            if (root is java.awt.Container) root.validate()
            root.repaint()
        }
    }

    private fun refreshFonts(component: Component) {
        val font = component.font as? ThemeFont
        if (font != null) {
            component.font = if (font.mono) mono(font.size) else ui(font.size, font.isBold)
        }
        if (component is java.awt.Container) component.components.forEach(::refreshFonts)
    }

    fun readableFont(text: String, size: Int): Font? =
        sequenceOf(uiFamily, theme.typography.emoji, "Nirmala UI", Font.SANS_SERIF).plus(fonts.asSequence())
            .map { Font(it, Font.PLAIN, size) }
            .firstOrNull { it.canDisplayUpTo(text) == -1 }

    fun install() {
        // Swing delegates read this default when their components install a UI.
        UIManager.put(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        val colorKeys = mapOf(
            "control" to panel, "info" to panel, "text" to text,
            "Panel.background" to panel, "Label.foreground" to text,
            "Button.background" to chrome, "Button.foreground" to text,
            "CheckBox.background" to panel, "CheckBox.foreground" to text,
            "TextField.background" to chrome, "TextField.foreground" to text,
            "TextField.caretForeground" to bright, "TextField.selectionBackground" to selection,
            "TextField.selectionForeground" to bright, "TextArea.background" to editor,
            "TextArea.foreground" to text, "OptionPane.background" to panel,
            "OptionPane.messageForeground" to text, "ToolTip.background" to chrome,
            "ToolTip.foreground" to text, "PopupMenu.background" to panel,
            "MenuItem.background" to panel, "MenuItem.foreground" to text,
            "MenuItem.selectionBackground" to hover, "MenuItem.selectionForeground" to bright,
            "List.background" to panel, "List.foreground" to text,
            "List.selectionBackground" to selection, "List.selectionForeground" to bright,
        )
        colorKeys.forEach { (key, color) -> UIManager.put(key, color) }
        listOf("Label", "Button", "CheckBox", "TextField", "Tree", "MenuItem", "ToolTip").forEach {
            UIManager.put("$it.font", FontUIResource(ui()))
        }
        UIManager.put("ScrollBar.width", 9)
    }

    fun label(text: String, size: Int = bodyText, color: Color = muted, bold: Boolean = false) =
        JLabel(text).apply {
            font = ui(size, bold)
            foreground = color
        }
}

internal object WorkbenchIcons {
    val brand: BufferedImage by lazy {
        ImageIO.read(requireNotNull(javaClass.getResource("nishi.png")))
    }
    private val svgs = mutableMapOf<String, SVGDocument>()

    fun brand(size: Int): Icon = icon(size) { _, graphics, x, y ->
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        graphics.drawImage(brand, x, y, size, size, null)
    }

    fun glyph(name: String, size: Int = 16, color: Color? = null): Icon {
        val svg = svgs.getOrPut(name) {
            val source = requireNotNull(javaClass.getResource("icons/$name.svg")) { "Missing Lucide icon $name" }
            requireNotNull(SVGLoader().load(source)) { "Could not read Lucide icon $name" }
        }
        return icon(size) { component, graphics, x, y ->
            val button = component as? AbstractButton
            graphics.color = color ?: when {
                button == null -> Night.muted
                !button.isEnabled -> Night.border
                button.isSelected -> Night.accent
                button.model.isRollover -> Night.bright
                else -> button.foreground
            }
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            svg.render(component, graphics, ViewBox(x.toFloat(), y.toFloat(), size.toFloat(), size.toFloat()))
        }
    }

    fun file(name: String): String = when (name.lowercase().substringAfterLast('.', "")) {
        "kt", "kts", "ts", "tsx", "js", "jsx", "py", "rs", "go", "c", "cpp", "h", "lua", "html" -> "file-code"
        "css", "scss", "sass" -> "palette"
        "json", "jsonc" -> "file-json"
        "toml", "yaml", "yml", "ini" -> "file-cog"
        "lock", "env" -> "file-lock"
        "md", "mdx" -> "book-open"
        "txt" -> "file-text"
        "svg", "png", "jpg", "jpeg", "gif", "webp", "ico" -> "file-image"
        "sh", "bat", "cmd", "ps1" -> "terminal"
        else -> "file"
    }

    private fun icon(size: Int, paint: (Component?, Graphics2D, Int, Int) -> Unit): Icon = object : Icon {
        override fun getIconWidth() = size
        override fun getIconHeight() = size
        override fun paintIcon(component: Component?, graphics: Graphics, x: Int, y: Int) {
            val g = graphics.create() as Graphics2D
            try {
                paint(component, g, x, y)
            } finally {
                g.dispose()
            }
        }
    }
}

internal class IconButton(
    name: String,
    label: String,
    width: Int = Night.controlSize,
    height: Int = width,
    size: Int = Night.controlIcon,
    private val hoverColor: Color = Night.hover,
    action: () -> Unit,
) : JButton(WorkbenchIcons.glyph(name, size)) {
    init {
        toolTipText = label
        getAccessibleContext().accessibleName = label
        preferredSize = Dimension(width, height)
        maximumSize = preferredSize
        minimumSize = preferredSize
        foreground = Night.muted
        border = EmptyBorder(0, 0, 0, 0)
        isContentAreaFilled = false
        isFocusPainted = false
        isRolloverEnabled = true
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        addActionListener { action() }
    }

    override fun paintComponent(graphics: Graphics) {
        val g = graphics.create() as Graphics2D
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        if (isEnabled && (model.isRollover || hasFocus() || isSelected)) {
            g.color = hoverColor
            g.fillRoundRect(0, 0, width, height, 6, 6)
        }
        if (hasFocus()) {
            val surface = parent?.background ?: background
            val focus = ThemeContrast.readable(Night.focus.rgb and 0xFFFFFF, surface.rgb and 0xFFFFFF,
                ThemeContrast.INDICATOR)
            g.color = Color(focus)
            g.stroke = java.awt.BasicStroke(2f)
            g.drawRoundRect(1, 1, width - 3, height - 3, 6, 6)
        }
        g.dispose()
        super.paintComponent(graphics)
    }
}

internal fun workbenchScroll(view: Component, color: Color = Night.editor) = JScrollPane(view).apply {
    border = null
    background = color
    viewport.background = color
    verticalScrollBar.applyWorkbenchStyle(color)
    horizontalScrollBar.applyWorkbenchStyle(color)
}

internal fun javax.swing.JScrollBar.applyWorkbenchStyle(
    surface: Color,
    thumb: Color = Night.border,
    hoverThumb: Color = Night.muted,
) {
    background = surface
    setUI(object : BasicScrollBarUI() {
        override fun configureScrollBarColors() {
            thumbColor = thumb
            trackColor = surface
        }

        override fun createDecreaseButton(orientation: Int) = emptyButton()
        override fun createIncreaseButton(orientation: Int) = emptyButton()

        private fun emptyButton() = JButton().apply {
            preferredSize = Dimension(0, 0)
            minimumSize = preferredSize
            maximumSize = preferredSize
        }

        override fun paintThumb(graphics: Graphics, component: javax.swing.JComponent, bounds: java.awt.Rectangle) {
            if (bounds.isEmpty || !component.isEnabled) return
            graphics.color = if (isThumbRollover) hoverThumb else thumbColor
            graphics.fillRoundRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 6, 6)
        }
    })
}
