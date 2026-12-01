package dev.nishi.workspace

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class GitRepository private constructor(val root: Path) {
    data class Change(val path: String, val index: Char, val worktree: Char) {
        val conflicted get() = "$index$worktree" in setOf("DD", "AU", "UD", "UA", "DU", "AA", "UU")
        val staged get() = !conflicted && index != ' ' && index != '?'
        val unstaged get() = conflicted || worktree != ' '
    }

    data class Status(val branch: String, val changes: List<Change>)

    fun status(): Status {
        val records = git(root, "status", "--porcelain=v1", "-z", "--branch", "--no-renames", "--untracked-files=all")
            .output.split('\u0000')
        return Status(
            records.first().removePrefix("## ").substringBefore("...").removePrefix("No commits yet on "),
            records.drop(1).filter { it.isNotEmpty() }.map { Change(it.substring(3), it[0], it[1]) },
        )
    }

    fun stage(path: String) {
        git(root, "--literal-pathspecs", "add", "--", path)
    }

    fun unstage(path: String) {
        val hasHead = git(root, "rev-parse", "--verify", "HEAD", check = false).code == 0
        if (hasHead) git(root, "--literal-pathspecs", "restore", "--staged", "--", path)
        else git(root, "--literal-pathspecs", "rm", "--cached", "--force", "--", path)
    }

    fun commit(message: String): String {
        require(message.isNotBlank()) { "Enter a commit message." }
        return git(root, "commit", "-m", message).output.lineSequence().first()
    }

    fun diff(change: Change, staged: Boolean): String {
        val args = if (change.index == '?') {
            listOf("diff", "--no-index", "--no-ext-diff", "--no-textconv", "--", if (isWindows) "NUL" else "/dev/null", change.path)
        } else {
            listOf("--literal-pathspecs", "diff", "--no-ext-diff", "--no-textconv") +
                (if (staged) listOf("--cached") else emptyList()) + listOf("--", change.path)
        }
        val result = git(root, *args.toTypedArray(), check = change.index != '?', maxBytes = 128 * 1024)
        if (result.code > 1) throw IOException(result.error.trim().ifBlank { result.output.trim() })
        return result.output.ifBlank { "No text diff available." }
    }

    companion object {
        private val isWindows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)

        fun find(directory: Path): GitRepository? {
            val result = git(directory, "rev-parse", "--show-toplevel", check = false)
            if (result.code != 0) {
                if (result.error.contains("not a git repository")) return null
                throw IOException(result.error.trim().ifBlank { result.output.trim() })
            }
            return GitRepository(Path.of(result.output.trimEnd('\r', '\n')))
        }

        fun initialize(directory: Path) {
            git(directory, "init")
        }

        fun clone(source: String, destination: Path) {
            require(source.isNotBlank()) { "Enter a repository URL or path." }
            require(Files.isDirectory(destination) && Files.list(destination).use { !it.findAny().isPresent }) {
                "Choose an empty destination folder."
            }
            git(
                destination.parent ?: destination, "-c", "protocol.allow=never", "-c", "protocol.https.allow=always",
                "-c", "protocol.http.allow=always", "-c", "protocol.ssh.allow=always", "-c", "protocol.file.allow=always",
                "clone", "--no-local", "--", source, destination.toAbsolutePath().toString(),
            )
        }

        private data class Result(val code: Int, val output: String, val error: String)

        private fun git(
            directory: Path,
            vararg args: String,
            check: Boolean = true,
            maxBytes: Int = Int.MAX_VALUE,
        ): Result {
            val log = Files.createTempFile("nishi-git-", ".log")
            val errors = try {
                Files.createTempFile("nishi-git-", ".err")
            } catch (failure: IOException) {
                Files.deleteIfExists(log)
                throw failure
            }
            try {
                val builder = ProcessBuilder(listOf("git", "-c", "color.ui=false") + args)
                    .directory(directory.toFile()).redirectOutput(log.toFile()).redirectError(errors.toFile())
                builder.environment().apply {
                    put("LC_ALL", "C")
                    put("GIT_TERMINAL_PROMPT", "0")
                }
                val process = try {
                    builder.start()
                } catch (error: IOException) {
                    throw IOException("Could not start Git. Make sure Git is installed and on PATH.", error)
                }
                try {
                    process.outputStream.close()
                    if (!process.waitFor(120, TimeUnit.SECONDS)) throw IOException("Git command timed out.")
                    val output = Files.newInputStream(log).use {
                        if (maxBytes == Int.MAX_VALUE) it.readBytes() else it.readNBytes(maxBytes)
                    }.toString(Charsets.UTF_8)
                    val stderr = Files.newInputStream(errors).use { it.readNBytes(16 * 1024) }.toString(Charsets.UTF_8)
                    val result = Result(
                        process.exitValue(), output + if (Files.size(log) > maxBytes) "\n… Diff truncated." else "", stderr,
                    )
                    if (check && result.code != 0) {
                        throw IOException(stderr.trim().ifBlank { output.trim().ifBlank { "Git exited with code ${result.code}." } })
                    }
                    return result
                } finally {
                    if (process.isAlive) {
                        process.descendants().forEach { it.destroyForcibly() }
                        process.destroyForcibly()
                    }
                }
            } finally {
                Files.deleteIfExists(errors)
                Files.deleteIfExists(log)
            }
        }
    }
}
