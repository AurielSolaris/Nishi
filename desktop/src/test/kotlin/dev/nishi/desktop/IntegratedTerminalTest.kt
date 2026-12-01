package dev.nishi.desktop

import com.jediterm.terminal.TerminalColor
import com.jediterm.terminal.emulator.ColorPalette
import com.jediterm.terminal.ui.JediTermWidget
import com.pty4j.WinSize
import dev.nishi.editor.DefaultThemes
import dev.nishi.editor.ThemeContrast
import java.awt.Component
import java.awt.Container
import java.awt.GraphicsEnvironment
import java.awt.Font
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import javax.swing.JFrame
import javax.swing.JScrollBar
import javax.swing.SwingUtilities
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertSame
import kotlin.test.assertNotNull
import org.junit.Assume.assumeTrue

class IntegratedTerminalTest {
    @Test
    fun prefersUsersShellAndIgnoresRelativePathEntries() {
        val root = createTempDirectory("nishi shell detection ")
        try {
            val zsh = executable(root, "zsh")
            val bash = executable(root, "bash")
            val found = TerminalShell.detect(
                mapOf("SHELL" to zsh.toString(), "PATH" to "relative${java.io.File.pathSeparator}$root"),
                windows = false,
            )
            assertEquals(listOf("Zsh", "Bash"), found.map { it.name })
            assertEquals(listOf(zsh.toString(), "-i"), found.first().command)
            assertEquals(listOf(bash.toString(), "-i"), found.last().command)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun resolvesWindowsProfilesWithCaseInsensitiveEnvironmentKeys() {
        val root = createTempDirectory("nishi windows shells ")
        try {
            val cmd = executable(root, "cmd.exe")
            val pwsh = executable(root, "pwsh.exe")
            val found = TerminalShell.detect(mapOf("Path" to root.toString(), "COMSPEC" to "\"$cmd\""), windows = true)
            assertEquals(listOf("PowerShell", "Command Prompt"), found.map { it.name })
            assertEquals(listOf(pwsh.toString(), "-NoLogo"), found.first().command)
            assertEquals(listOf(cmd.toString()), found.last().command)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun fallsBackFromProportionalFontsAndKeepsConfiguredSize() {
        val size = 21
        assertEquals(Font.MONOSPACED, terminalFont(size, Font(Font.SERIF, Font.PLAIN, size)).family)
        val mono = Font(Font.MONOSPACED, Font.BOLD, size)
        assertEquals(mono, terminalFont(size, mono))
        assertEquals(size, terminalFont(size).size)
    }

    @Test
    fun toolbarColorsMeetContrastWithBuiltInAndLowContrastThemes() {
        for (base in DefaultThemes.all) {
            val background = base.colors.primaryBackground
            val lowContrast = base.copy(colors = base.colors.copy(foreground = background, muted = background, focus = background))
            for (theme in listOf(base, lowContrast)) {
                val colors = TerminalToolbarColors.from(theme)
                assertEquals(background, colors.background)
                assertTrue(ThemeContrast.ratio(colors.text, colors.background) >= ThemeContrast.TEXT)
                assertTrue(ThemeContrast.ratio(colors.status, colors.background) >= ThemeContrast.TEXT)
                assertTrue(ThemeContrast.ratio(colors.focus, colors.background) >= ThemeContrast.INDICATOR)
            }
        }
    }

    @Test
    fun cachedTerminalStylesFollowThemeAndPreserveExplicitColors() {
        val settings = TerminalSettings(DefaultThemes.dark)
        @Suppress("DEPRECATION")
        val defaultStyle = settings.defaultStyle
        val selection = settings.selectionColor
        val match = settings.foundPatternColor
        val link = settings.hyperlinkColor
        val palette = settings.terminalColorPalette
        val rgb = TerminalColor.rgb(23, 105, 210)
        val extended = assertNotNull(ColorPalette.getIndexedTerminalColor(196))
        fun rgbValue(color: TerminalColor?) = assertNotNull(color).toColor().rgb and 0xFFFFFF
        for (theme in DefaultThemes.all) {
            settings.applyTheme(theme)
            val colors = theme.colors
            assertEquals(colors.primaryBackground, rgbValue(defaultStyle.background))
            assertEquals(colors.foreground, rgbValue(defaultStyle.foreground))
            assertEquals(colors.selection, rgbValue(selection.background))
            assertEquals(colors.primary, rgbValue(match.background))
            assertEquals(colors.primary, rgbValue(link.foreground))
            assertEquals(colors.error, palette.getForeground(TerminalColor.index(1)).rgb and 0xFFFFFF)
            assertEquals(colors.pass, palette.getBackground(TerminalColor.index(2)).rgb and 0xFFFFFF)
            assertEquals(rgb.toColor(), palette.getForeground(rgb))
            assertEquals(extended.toColor(), palette.getBackground(extended))
        }
    }

    @Test
    fun terminalReservesSpaceForGridBeforeSessionStarts() = SwingUtilities.invokeAndWait {
        val terminal = IntegratedTerminal({ Path.of(".") }, {})
        try {
            assertEquals(Night.terminalMinHeight, terminal.minimumSize.height)
            assertTrue(terminal.preferredSize.height >= terminal.minimumSize.height)
        } finally {
            terminal.close()
        }
    }

    @Test
    fun ptyRunsInWorkspaceWithUnicodeAndResizesWhileShellIsWaiting() {
        val sh = Path.of("/bin/sh")
        assumeTrue(Files.isExecutable(sh))
        val directory = createTempDirectory("nishi terminal workspace ")
        try {
            val shell = TerminalShell("sh", listOf(sh.toString(), "-c",
                "test -t 0 && test -t 1 || exit 3; pwd; printf 'こんにちは\\n'; read ready; stty size"))
            val process = shell.start(directory, 64, 12)
            try {
                assertEquals(WinSize(64, 12), process.winSize)
                process.winSize = WinSize(91, 19)
                process.outputStream.apply {
                    write("go\n".toByteArray())
                    flush()
                }
                assertTrue(process.waitFor(10, TimeUnit.SECONDS), "Shell did not exit after receiving input")
                assertEquals(0, process.exitValue())
                val output = process.inputStream.bufferedReader(Charsets.UTF_8).readText()
                assertContains(output, directory.toRealPath().toString())
                assertContains(output, "こんにちは")
                assertContains(output, "19 91")
            } finally {
                process.destroyForcibly()
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun hidingPanelKeepsTheLiveTerminalAndClosesItWithTheHost() {
        val sh = Path.of("/bin/sh")
        assumeTrue(!GraphicsEnvironment.isHeadless() && Files.isExecutable(sh))
        val shell = TerminalShell("Test shell", listOf(sh.toString(), "-c",
            """printf '\033[32mready\033[0m\n'; read ready"""))
        lateinit var frame: JFrame
        lateinit var panel: IntegratedTerminal
        lateinit var widget: JediTermWidget
        SwingUtilities.invokeAndWait {
            frame = JFrame()
            panel = IntegratedTerminal({ Path.of(".").toAbsolutePath() }, {}, { listOf(shell) })
            frame.add(panel)
            frame.setSize(520, Night.terminalHeight)
            frame.isVisible = true
            panel.showTerminal()
            widget = panel.components.filterIsInstance<JediTermWidget>().single()
        }
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            var rendered = false
            while (!rendered && System.nanoTime() < deadline) {
                SwingUtilities.invokeAndWait { rendered = "ready" in widget.terminalTextBuffer.getScreenLines() }
                if (!rendered) Thread.sleep(20)
            }
            assertTrue(rendered, "The emulator did not render the shell's ANSI output")
            SwingUtilities.invokeAndWait {
                panel.isVisible = false
                panel.isVisible = true
                panel.showTerminal()
                assertSame(widget, panel.components.filterIsInstance<JediTermWidget>().single())
                assertTrue(widget.isSessionRunning)
                val accessibility = widget.terminalPanel.accessibleContext
                assertEquals("Terminal session", accessibility.accessibleName)
                assertContains(accessibility.accessibleDescription, "F6")
                val originalTheme = Night.currentTheme
                try {
                    for (background in listOf(0x000000, 0xFFFFFF)) {
                        val theme = originalTheme.copy(colors = originalTheme.colors.copy(primaryBackground = background))
                        Night.apply(theme, frame)
                        panel.refreshAppearance(Night.editorText)
                        val scrollbar = descendants(widget).filterIsInstance<JScrollBar>().single()
                        assertEquals(background, scrollbar.background.rgb and 0xFFFFFF)
                        assertEquals(background, widget.terminalPanel.background.rgb and 0xFFFFFF)
                        assertEquals(background, TerminalToolbarColors.from(theme).background)
                        assertTrue(widget.isSessionRunning)
                    }
                } finally {
                    Night.apply(originalTheme, frame)
                    panel.refreshAppearance(Night.editorText)
                }
            }
        } finally {
            SwingUtilities.invokeAndWait {
                panel.close()
                frame.dispose()
            }
        }
    }

    private fun descendants(root: Component): Sequence<Component> = sequence {
        yield(root)
        if (root is Container) root.components.forEach { yieldAll(descendants(it)) }
    }

    private fun executable(root: Path, name: String): Path =
        Files.createFile(root.resolve(name)).also { it.toFile().setExecutable(true) }
}
