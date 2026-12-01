package dev.nishi.workspace

import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

class GitRepositoryTest {
    @Test
    fun stagesUnstagesCommitsAndClonesFilesWithLiteralPaths() {
        assumeTrue(runCatching {
            ProcessBuilder("git", "--version").start().waitFor() == 0
        }.getOrDefault(false))
        val root = createTempDirectory("nishi-git-test-")
        try {
            assertNull(GitRepository.find(root))
            GitRepository.initialize(root)
            val git = assertNotNull(GitRepository.find(root))
            for ((key, value) in listOf("user.name" to "Nishi Test", "user.email" to "nishi@example.invalid")) {
                assertEquals(0, ProcessBuilder("git", "config", key, value).directory(root.toFile()).start().waitFor())
            }
            val name = "[notes] draft.txt"
            val file = root.resolve(name)
            Files.writeString(file, "first\n")
            val untracked = git.status().changes.single()
            assertEquals(name, untracked.path)
            assertContains(git.diff(untracked, false), "+first")
            git.stage(name)
            assertTrue(git.status().changes.single().staged)
            git.unstage(name)
            assertFalse(git.status().changes.single().staged)
            git.stage(name)
            Files.writeString(file, "second\n")
            val change = git.status().changes.single()
            assertTrue(change.staged && change.unstaged)
            assertContains(git.diff(change, true), "+first")
            assertContains(git.diff(change, false), "+second")
            git.commit("Add draft")
            assertFalse(git.status().changes.single().staged)
            val clone = Files.createDirectory(root.resolve("clone"))
            GitRepository.clone(root.toString(), clone)
            assertEquals("first\n", Files.readString(clone.resolve(name)))
            assertTrue(assertNotNull(GitRepository.find(clone)).status().changes.isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
