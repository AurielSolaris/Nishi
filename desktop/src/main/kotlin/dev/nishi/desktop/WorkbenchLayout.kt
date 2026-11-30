package dev.nishi.desktop

import java.awt.Dimension

internal enum class WorkbenchLayout(val sidebarWidth: Int) {
    COMPACT(180),
    MEDIUM(208),
    WIDE(Night.sidebarWidth);

    companion object {
        fun forWidth(width: Int) = when {
            width < 760 -> COMPACT
            width < 1080 -> MEDIUM
            else -> WIDE
        }

        fun startupSize(usableWidth: Int, usableHeight: Int) =
            Dimension(usableWidth.coerceIn(1, 1280), usableHeight.coerceIn(1, 820))
    }
}
