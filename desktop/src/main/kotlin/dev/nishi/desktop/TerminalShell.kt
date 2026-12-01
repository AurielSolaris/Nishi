package dev.nishi.desktop

import com.pty4j.PtyProcess
import com.pty4j.PtyProcessBuilder
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

internal data class TerminalShell(val name: String, val command: List<String>) {
    override fun toString() = name

    fun start(directory: Path, columns: Int, rows: Int): PtyProcess {
        val environment = System.getenv().toMutableMap().apply {
            put("TERM", "xterm-256color")
            put("COLORTERM", "truecolor")
            put("TERM_PROGRAM", "Nishi")
        }
        return PtyProcessBuilder(command.toTypedArray())
            .setDirectory(directory.toString())
            .setEnvironment(environment)
            .setInitialColumns(columns.coerceAtLeast(2))
            .setInitialRows(rows.coerceAtLeast(2))
            .setUseWinConPty(true)
            .start()
    }

    companion object {
        fun detect(
            environment: Map<String, String> = System.getenv(),
            windows: Boolean = System.getProperty("os.name").startsWith("Windows", ignoreCase = true),
        ): List<TerminalShell> {
            fun env(key: String) = if (windows) {
                environment.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
            } else environment[key]
            fun path(value: String?) = value?.let { runCatching { Path.of(it.trim('"')) }.getOrNull() }
                ?.takeIf(Path::isAbsolute)
            fun executable(value: Path?) = value?.takeIf { Files.isRegularFile(it) && Files.isExecutable(it) }
            val directories = env("PATH").orEmpty().split(File.pathSeparatorChar).mapNotNull(::path)
            fun find(name: String) = directories.firstNotNullOfOrNull { executable(it.resolve(name)) }

            val systemShell = executable(path(env("SHELL"))).takeUnless { windows }
            fun unix(name: String, binary: String): TerminalShell? {
                val file = systemShell?.takeIf { it.fileName.toString() == binary } ?: find(
                    if (windows) "$binary.exe" else binary,
                ) ?: if (windows) {
                    path(env("ProgramFiles"))?.resolve("Git/bin/$binary.exe").let(::executable)
                        .takeIf { binary == "bash" }
                } else null
                return file?.let { TerminalShell(name, listOf(it.toString(), "-i")) }
            }

            val profiles = listOfNotNull(
                unix("Bash", "bash"),
                unix("Zsh", "zsh"),
                unix("Fish", "fish"),
                (find(if (windows) "pwsh.exe" else "pwsh") ?: if (windows) {
                    path(env("ProgramFiles"))?.resolve("PowerShell/7/pwsh.exe").let(::executable)
                } else null)?.let { TerminalShell("PowerShell", listOf(it.toString(), "-NoLogo")) },
                if (windows) {
                    (find("powershell.exe") ?: path(env("SystemRoot"))
                        ?.resolve("System32/WindowsPowerShell/v1.0/powershell.exe").let(::executable))
                        ?.let { TerminalShell("Windows PowerShell", listOf(it.toString(), "-NoLogo")) }
                } else null,
                if (windows) {
                    (executable(path(env("ComSpec"))) ?: path(env("SystemRoot"))
                        ?.resolve("System32/cmd.exe").let(::executable) ?: find("cmd.exe"))
                        ?.let { TerminalShell("Command Prompt", listOf(it.toString())) }
                } else null,
            )
            if (systemShell == null) return if (windows) profiles.sortedBy { if (it.name.endsWith("PowerShell")) 0 else 1 }
            else profiles.ifEmpty {
                listOfNotNull(executable(Path.of("/bin/sh"))?.let { TerminalShell("sh", listOf(it.toString(), "-i")) })
            }
            val preferred = profiles.firstOrNull { it.command.first() == systemShell.toString() }
                ?: TerminalShell(systemShell.fileName.toString(), listOf(systemShell.toString()))
            return listOf(preferred) + profiles.filterNot { it == preferred }
        }
    }
}
