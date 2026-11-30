package dev.nishi.editor

import kotlin.math.pow

object ThemeContrast {
    const val TEXT = 4.5
    const val INDICATOR = 3.0

    fun ratio(first: Int, second: Int): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** Preserve the theme color when it meets the threshold on the actual surface. */
    fun readable(preferred: Int, background: Int, minimum: Double = TEXT): Int {
        if (ratio(preferred, background) >= minimum) return preferred
        return if (ratio(0xFFFFFF, background) >= ratio(0x000000, background)) 0xFFFFFF else 0x000000
    }

    private fun luminance(rgb: Int): Double {
        fun linear(shift: Int): Double {
            val channel = ((rgb shr shift) and 0xFF) / 255.0
            return if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
    }
}
