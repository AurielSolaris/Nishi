package dev.nishi.editor

import java.util.concurrent.CopyOnWriteArrayList

/** Registry and change notifications are independent of UI toolkit and persistence. */
class ThemeRegistry(themes: Collection<NishiTheme> = listOf(DefaultThemes.dark)) {
    private val themesById = themes.associateBy { it.id }.toMutableMap()
    private val listeners = CopyOnWriteArrayList<(NishiTheme) -> Unit>()

    init {
        require(themes.isNotEmpty())
        require(themesById.size == themes.size) { "Theme IDs must be unique." }
    }

    @Volatile
    var current: NishiTheme = themes.first()
        private set

    @Synchronized
    fun register(theme: NishiTheme) {
        require(theme.id !in themesById) { "Theme ID already exists: ${theme.id}" }
        themesById[theme.id] = theme
    }

    @Synchronized
    fun available(): List<NishiTheme> = themesById.values.toList()

    @Synchronized
    fun select(id: String) {
        val next = requireNotNull(themesById[id]) { "Unknown theme: $id" }
        if (next == current) return
        current = next
        listeners.forEach { it(next) }
    }

    fun addListener(listener: (NishiTheme) -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }
}
