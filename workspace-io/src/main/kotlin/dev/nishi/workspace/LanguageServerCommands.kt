package dev.nishi.workspace

import com.google.gson.JsonParser
import dev.nishi.editor.Language
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

class LanguageServerCommands(
    private val userFile: Path = Path.of(System.getProperty("user.home"), ".nishi", "language-servers.json"),
) {
    data class Configured(val arguments: List<String>, val workspaceFile: Path?)

    fun find(root: Path, language: Language): Configured? {
        val workspaceFile = root.resolve(".nishi").resolve("language-servers.json")
        read(workspaceFile, language)?.let { return Configured(it, workspaceFile) }
        return read(userFile, language)?.let { Configured(it, null) }
    }

    private fun read(path: Path, language: Language): List<String>? {
        val json = try {
            Files.readString(path)
        } catch (_: NoSuchFileException) {
            return null
        }
        try {
            val config = JsonParser.parseString(json).asJsonObject
            val value = config.get(language.name.lowercase()) ?: return null
            val arguments = value.asJsonArray.map { argument ->
                require(argument.isJsonPrimitive && argument.asJsonPrimitive.isString) { "Use an array of strings" }
                argument.asString
            }
            require(arguments.isNotEmpty()) { "Provide an executable and optional arguments" }
            val executable = Path.of(arguments.first())
            require(executable.isAbsolute) { "Use an absolute executable path" }
            requireNativeServerLauncher(executable)
            return arguments
        } catch (error: RuntimeException) {
            throw IllegalArgumentException("Invalid language server configuration in $path: ${error.message}", error)
        }
    }
}

internal fun requireNativeServerLauncher(path: Path) {
    val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
    val extension = path.fileName.toString().substringAfterLast('.').lowercase()
    require(!windows || extension !in setOf("cmd", "bat")) {
        "Use a native language server executable. Windows batch launchers are unsupported."
    }
}
