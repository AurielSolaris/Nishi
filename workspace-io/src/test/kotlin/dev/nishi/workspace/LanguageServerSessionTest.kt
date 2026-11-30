package dev.nishi.workspace

import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull

class LanguageServerSessionTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun framesCountUtf8BytesAndKeepMessagesSeparate() {
        val output = ByteArrayOutputStream()
        LspFraming.write(output, "é😀")
        LspFraming.write(output, "{}")
        val input = ByteArrayInputStream(output.toByteArray())
        assertEquals("é😀", LspFraming.read(input))
        assertEquals("{}", LspFraming.read(input))
        assertEquals(null, LspFraming.read(input))
        assertFails { LspFraming.read("Content-Length: 5\r\n\r\n{}".byteInputStream()) }
    }

    @Test
    fun negotiatesSynchronizationHoverAndShutdown() {
        val root = temporary.root.toPath()
        val statuses = LinkedBlockingQueue<Pair<String, String?>>()
        val reports = LinkedBlockingQueue<Pair<Long, List<LspDiagnostic>>>()
        val output = LinkedBlockingQueue<String>()
        val locations = LinkedBlockingQueue<Pair<List<LspLocation>, String?>>()
        val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val classpath = listOf(MockLanguageServer::class.java, LspFraming::class.java, Unit::class.java, Gson::class.java)
            .map { Path.of(it.protectionDomain.codeSource.location.toURI()).toString() }
            .distinct().joinToString(File.pathSeparator)
        LanguageServerSession(
            listOf(java, "-cp", classpath, MockLanguageServer::class.java.name),
            root, root.resolve("a file.kt"), "kotlin", "😀\ninitial", 8,
            { text, detail -> statuses.add(text to detail) },
            { revision, entries -> reports.add(revision to entries) },
        ).use { session ->
            assertEquals("LSP connecting…", statuses.poll(10, TimeUnit.SECONDS)?.first)
            val connected = assertNotNull(statuses.poll(10, TimeUnit.SECONDS))
            assertEquals("LSP connected", connected.first, connected.second)
            session.change("changed", 9)
            session.saved()
            session.hover(LspPosition(0, 3)) { value, error -> output.add(value ?: error.orEmpty()) }
            assertEquals("some docs", output.poll(10, TimeUnit.SECONDS))
            val caret = LspPosition(0, 3)
            session.navigate(LspNavigation.DECLARATION, caret) { entries, error -> locations.add(entries to error) }
            val unsupported = assertNotNull(locations.poll(10, TimeUnit.SECONDS))
            assertEquals(emptyList(), unsupported.first)
            assertNotNull(unsupported.second)
            session.navigate(LspNavigation.DEFINITION, caret) { entries, error -> locations.add(entries to error) }
            assertEquals(listOf(LspLocation(root.resolve("a file.kt"), LspPosition(0, 2))) to null,
                locations.poll(10, TimeUnit.SECONDS))
            session.navigate(LspNavigation.REFERENCES, caret) { entries, error -> locations.add(entries to error) }
            assertEquals(emptyList<LspLocation>() to null, locations.poll(10, TimeUnit.SECONDS))
            val (revision, entries) = assertNotNull(reports.poll(10, TimeUnit.SECONDS))
            assertEquals(9L, revision)
            assertEquals("mock warning", entries.single().message)
        }
        val shutdown = root.resolve("shutdown.txt")
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!Files.exists(shutdown) && System.nanoTime() < deadline) Thread.sleep(20)
        assertEquals("closed", Files.readString(shutdown))
    }

    @Test
    fun launchFailureIsReported() {
        val root = temporary.root.toPath()
        val statuses = LinkedBlockingQueue<Pair<String, String?>>()
        LanguageServerSession(
            listOf(root.resolve("missing-program").toString()), root, root.resolve("sample.kt"), "kotlin", "", 0,
            { text, detail -> statuses.add(text to detail) }, { _, _ -> },
        ).use {
            assertEquals("LSP connecting…", statuses.poll(10, TimeUnit.SECONDS)?.first)
            val failure = assertNotNull(statuses.poll(10, TimeUnit.SECONDS))
            assertEquals("LSP failed", failure.first)
            assertNotNull(failure.second)
        }
    }
}

object MockLanguageServer {
    @JvmStatic
    fun main(args: Array<String>) {
        val input = System.`in`.buffered()
        fun read(method: String) = JsonParser.parseString(checkNotNull(LspFraming.read(input))).asJsonObject.also {
            check(it.get("method").asString == method) { it.toString() }
        }
        fun send(message: String) = LspFraming.write(System.out, message)
        val init = read("initialize")
        check(init.getAsJsonObject("params").has("rootUri"))
        send("""{"jsonrpc":"2.0","id":${init.get("id")},"result":{"capabilities":{"textDocumentSync":{"openClose":true,"change":2,"save":{"includeText":true}},"hoverProvider":true,"definitionProvider":true,"referencesProvider":true}}}""")
        read("initialized")
        val document = read("textDocument/didOpen").getAsJsonObject("params").getAsJsonObject("textDocument")
        check(document.get("languageId").asString == "kotlin" && document.get("version").asInt == 0)
        val uri = document.get("uri")
        val change = read("textDocument/didChange").getAsJsonObject("params")
        val revised = change.getAsJsonArray("contentChanges").single().asJsonObject
        check(revised.get("text").asString == "changed")
        check(revised.getAsJsonObject("range").getAsJsonObject("end").get("character").asInt == 7)
        check(read("textDocument/didSave").getAsJsonObject("params").get("text").asString == "changed")
        send("""{"jsonrpc":"2.0","method":"textDocument/publishDiagnostics","params":{"uri":$uri,"version":0,"diagnostics":[]}}""")
        send("""{"jsonrpc":"2.0","method":"textDocument/publishDiagnostics","params":{"uri":$uri,"version":1,"diagnostics":[{"severity":2,"message":"mock warning","range":{"start":{"line":0,"character":0},"end":{"line":0,"character":1}}}]}}""")
        val hover = read("textDocument/hover")
        send("""{"jsonrpc":"2.0","id":${hover.get("id")},"result":{"contents":{"kind":"plaintext","value":"some docs"}}}""")
        val definition = read("textDocument/definition")
        send("""{"jsonrpc":"2.0","id":${definition.get("id")},"result":[{"targetUri":$uri,"targetSelectionRange":{"start":{"line":0,"character":2},"end":{"line":0,"character":4}}}]}""")
        val references = read("textDocument/references")
        check(references.getAsJsonObject("params").getAsJsonObject("context").get("includeDeclaration").asBoolean)
        send("""{"jsonrpc":"2.0","id":${references.get("id")},"result":[]}""")
        read("textDocument/didClose")
        val shutdown = read("shutdown")
        send("""{"jsonrpc":"2.0","id":${shutdown.get("id")},"result":null}""")
        read("exit")
        Files.writeString(Path.of("shutdown.txt"), "closed")
    }
}
