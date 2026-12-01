package dev.nishi.desktop

import dev.nishi.editor.DefaultThemes
import dev.nishi.editor.SyntaxKind
import java.awt.image.BufferedImage
import javax.swing.JPanel
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkbenchThemeTest {
    @Test
    fun swingLabelsPaintAntialiasedText() = SwingUtilities.invokeAndWait {
        try {
            for (theme in DefaultThemes.all) {
                Night.apply(theme)
                val label = Night.label("Nishi workbench").apply {
                    isOpaque = true
                    background = Night.editor
                    size = preferredSize
                }
                val image = BufferedImage(label.width, label.height, BufferedImage.TYPE_INT_RGB)
                val graphics = image.createGraphics()
                try {
                    label.paint(graphics)
                } finally {
                    graphics.dispose()
                }
                val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
                assertTrue(pixels.any { it != label.background.rgb && it != label.foreground.rgb }, theme.name)
            }
        } finally {
            Night.apply(DefaultThemes.dark)
        }
    }

    @Test
    fun existingSwingComponentPaintsWithNewTokens() = SwingUtilities.invokeAndWait {
        val night = DefaultThemes.dark
        val panel = JPanel().apply {
            background = Night.editor
            font = Night.mono(14)
            setSize(10, 10)
        }
        val alternate = night.copy(
            colors = night.colors.copy(primaryBackground = 0x665544),
            typography = night.typography.copy(mono = "Serif"),
            syntax = night.syntax + (SyntaxKind.KEYWORD to 0x123456),
        )
        try {
            Night.apply(alternate, panel)
            val image = BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB)
            val graphics = image.createGraphics()
            try {
                panel.paint(graphics)
            } finally {
                graphics.dispose()
            }
            assertEquals(0x665544, image.getRGB(5, 5) and 0xFFFFFF)
            assertEquals("Serif", panel.font.family)
            assertEquals(14, panel.font.size)
            assertEquals(0x123456, Night.syntax(SyntaxKind.KEYWORD).rgb and 0xFFFFFF)
        } finally {
            Night.apply(night)
        }
    }
}
