package dev.nishi.editor

/** RGB values are stored independently of any UI toolkit. */
data class ThemeColors(
    val primary: Int, val secondary: Int, val primaryBackground: Int, val secondaryBackground: Int,
    val warn: Int, val error: Int, val pass: Int, val foreground: Int,
    val foregroundSecondary: Int, val muted: Int, val border: Int, val selection: Int,
    val focus: Int, val hover: Int, val active: Int,
)

data class ThemeTypography(val serif: String, val mono: String, val emoji: String, val ui: String = "SansSerif")

data class ThemeComponents(val chrome: Int, val currentLine: Int, val folderForeground: Int = 0xFFFFFF)

data class NishiTheme(
    val id: String,
    val name: String,
    val colors: ThemeColors,
    val typography: ThemeTypography,
    val components: ThemeComponents,
    val syntax: Map<SyntaxKind, Int> = nightSyntax,
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(listOf(typography.serif, typography.mono, typography.emoji, typography.ui).all(String::isNotBlank))
        val values = listOf(
            colors.primary, colors.secondary, colors.primaryBackground, colors.secondaryBackground,
            colors.warn, colors.error, colors.pass, colors.foreground, colors.foregroundSecondary,
            colors.muted, colors.border, colors.selection, colors.focus, colors.hover, colors.active,
            components.chrome, components.currentLine, components.folderForeground,
        )
        require(syntax.keys.containsAll(nightSyntax.keys)) { "Missing syntax colors." }
        require((values + syntax.values).all { it in 0..0xFFFFFF }) { "Theme colors must be RGB values." }
    }
}

object DefaultThemes {
    val dark = NishiTheme(
        id = "night", name = "Night",
        colors = ThemeColors(
            primary = 0x4C8DFF, secondary = 0xEAF0FB, primaryBackground = 0x0F1420,
            secondaryBackground = 0x161C2B, warn = 0xFFC93A, error = 0xFF5F57,
            pass = 0x3FB950, foreground = 0xC7D1E4, foregroundSecondary = 0xEAF0FB,
            muted = 0x7A879F, border = 0x242D42, selection = 0x23416A,
            focus = 0x4C8DFF, hover = 0x1E2C49, active = 0x131C30,
        ),
        typography = ThemeTypography("Serif", "Monospaced", "Dialog"),
        components = ThemeComponents(chrome = 0x0B0F19, currentLine = 0x131C30),
    )

    val light = NishiTheme(
        id = "day", name = "Day",
        colors = ThemeColors(
            primary = 0x2458B5, secondary = 0xDCE8FB, primaryBackground = 0xFFFFFF,
            secondaryBackground = 0xF1F4FA, warn = 0x7D5100, error = 0xA32235,
            pass = 0x166637, foreground = 0x26334C, foregroundSecondary = 0x17243C,
            muted = 0x4F5D74, border = 0xC2CCDD, selection = 0xCCE0FF,
            focus = 0x2458B5, hover = 0xE2EBFA, active = 0xDFE9F8,
        ),
        typography = dark.typography,
        components = ThemeComponents(chrome = 0xE8EDF6, currentLine = 0xEDF3FC, folderForeground = 0x253D68),
        syntax = mapOf(
            SyntaxKind.KEYWORD to 0x6331A0,
            SyntaxKind.STRING to 0x23653B,
            SyntaxKind.NUMBER to 0x914215,
            SyntaxKind.COMMENT to 0x546179,
            SyntaxKind.TYPE to 0x176276,
            SyntaxKind.PROPERTY to 0x775000,
            SyntaxKind.HEADING to 0x2458A4,
            SyntaxKind.TAG to 0x9A3050,
            SyntaxKind.FUNCTION to 0x344CAA,
            SyntaxKind.VARIABLE to 0x264B70,
            SyntaxKind.PARAMETER to 0x833460,
            SyntaxKind.CONSTANT to 0x834319,
            SyntaxKind.OPERATOR to 0x225378,
            SyntaxKind.PUNCTUATION to 0x4F5D74,
            SyntaxKind.ESCAPE to 0x764D04,
            SyntaxKind.MARKUP to 0x31568F,
            SyntaxKind.INVALID to 0xA32235,
        ),
    )

    val all = listOf(dark, light)
}

private val nightSyntax = mapOf(
    SyntaxKind.KEYWORD to 0xCDB5FF,
    SyntaxKind.STRING to 0xA7DBA0,
    SyntaxKind.NUMBER to 0xF4BE89,
    SyntaxKind.COMMENT to 0x95A6BE,
    SyntaxKind.TYPE to 0x8CDFF0,
    SyntaxKind.PROPERTY to 0xF3D490,
    SyntaxKind.HEADING to 0x9DC8FF,
    SyntaxKind.TAG to 0xFFAEBB,
    SyntaxKind.FUNCTION to 0xA9BEFF,
    SyntaxKind.VARIABLE to 0xB6D8F4,
    SyntaxKind.PARAMETER to 0xF3B8D0,
    SyntaxKind.CONSTANT to 0xF1C79F,
    SyntaxKind.OPERATOR to 0x99C5E9,
    SyntaxKind.PUNCTUATION to 0x9FAFC4,
    SyntaxKind.ESCAPE to 0xF1CF82,
    SyntaxKind.MARKUP to 0xBDD5F9,
    SyntaxKind.INVALID to 0xFFA3A3,
)
