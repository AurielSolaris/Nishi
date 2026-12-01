package dev.nishi.desktop

import java.awt.Dimension

internal enum class WorkbenchLayout(val sidebarWidth: Int) {
    COMPACT(216),
    MEDIUM(248),
    WIDE(Night.sidebarWidth),
    EXTRA_WIDE(320);

    companion object {
        fun forWidth(width: Int) = when {
            width < 760 -> COMPACT
            width < 1080 -> MEDIUM
            width < 1600 -> WIDE
            else -> EXTRA_WIDE
        }

        fun startupSize(usableWidth: Int, usableHeight: Int) =
            if (usableWidth >= 1600 && usableHeight >= 950) Dimension(1600, 1000.coerceAtMost(usableHeight))
            else Dimension(usableWidth.coerceIn(1, 1280), usableHeight.coerceIn(1, 820))
    }
}
