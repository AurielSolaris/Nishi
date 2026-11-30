package dev.nishi.workspace

import com.google.gson.Gson
import dev.nishi.editor.Language
import java.nio.file.Files
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LanguageServerCommandsTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun mergesWorkspaceAndUserCommandsByLanguage() {
        val workspace = temporary.newFolder("workspace").toPath()
        val userFile = temporary.root.toPath().resolve("user.json")
        val workspaceFile = Files.createDirectory(workspace.resolve(".nishi")).resolve("language-servers.json")
        val python = listOf(workspace.resolve("python server").toString(), "--stdio", "a value")
        val overridden = listOf(workspace.resolve("other server").toString(), "--stdio")
        val kotlin = listOf(workspace.resolve("kotlin server").toString())
        val gson = Gson()
        Files.writeString(userFile, gson.toJson(mapOf("python" to python, "kotlin" to kotlin)))
        val commands = LanguageServerCommands(userFile)
        assertEquals(LanguageServerCommands.Configured(python, null), commands.find(workspace, Language.PYTHON))
        Files.writeString(workspaceFile, gson.toJson(mapOf("python" to overridden)))
        assertEquals(LanguageServerCommands.Configured(overridden, workspaceFile), commands.find(workspace, Language.PYTHON))
        assertEquals(LanguageServerCommands.Configured(kotlin, null), commands.find(workspace, Language.KOTLIN))
        Files.writeString(workspaceFile, """{"python":["relative-launcher"]}""")
        assertFailsWith<IllegalArgumentException> { commands.find(workspace, Language.PYTHON) }
    }
}
