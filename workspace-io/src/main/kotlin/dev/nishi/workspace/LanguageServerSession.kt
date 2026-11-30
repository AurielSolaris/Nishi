package dev.nishi.workspace

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.logging.Logger

data class LspPosition(val line: Int, val character: Int)
data class LspLocation(val path: Path, val position: LspPosition)

enum class LspNavigation(internal val method: String, internal val capability: String) {
    DEFINITION("textDocument/definition", "definitionProvider"),
    DECLARATION("textDocument/declaration", "declarationProvider"),
    REFERENCES("textDocument/references", "referencesProvider"),
}

data class LspDiagnostic(val start: LspPosition, val end: LspPosition, val message: String, val severity: Int)

/** A single explicitly connected editor document. Callbacks run on the session worker. */
class LanguageServerSession(
    private val command: List<String>,
    private val root: Path,
    path: Path,
    private val languageId: String,
    initialText: String,
    initialRevision: Long,
    private val status: (String, String?) -> Unit,
    private val diagnostics: (Long, List<LspDiagnostic>) -> Unit,
) : AutoCloseable {
    private val uri = path.toUri().toASCIIString()
    private val worker = Executors.newSingleThreadScheduledExecutor { Thread(it, "nishi-lsp").apply { isDaemon = true } }
    private var process: Process? = null
    private val pending = mutableMapOf<Int, (JsonElement?, String?) -> Unit>()
    private var nextId = 0
    private var hoverId: Int? = null
    private var content = initialText
    private var revision = initialRevision
    private var version = 0
    private var sync = 0
    private var openClose = false
    private var save = false
    private var includeText = false
    private var hover = false
    private var navigation = emptySet<LspNavigation>()
    private var ready = false
    private var closing = false

    init {
        submit {
            status("LSP connecting…", command.first())
            val server = ProcessBuilder(command).directory(root.toFile())
                .redirectError(ProcessBuilder.Redirect.INHERIT).start()
            process = server
            Thread({
                try {
                    server.inputStream.buffered().use { input ->
                        while (true) {
                            val message = LspFraming.read(input) ?: break
                            val objectMessage = JsonParser.parseString(message).asJsonObject
                            submit { receive(objectMessage) }
                        }
                    }
                    submit { stop("Server closed its output") }
                } catch (error: Exception) {
                    submit { stop(error.message ?: "Could not read server output") }
                }
            }, "nishi-lsp-reader").apply { isDaemon = true }.start()
            request("initialize", mapOf(
                "processId" to ProcessHandle.current().pid(),
                "rootUri" to root.toUri().toASCIIString(),
                "capabilities" to mapOf("textDocument" to mapOf(
                    "hover" to mapOf("contentFormat" to listOf("plaintext")),
                    "definition" to mapOf("linkSupport" to true),
                    "declaration" to mapOf("linkSupport" to true),
                    "publishDiagnostics" to mapOf("versionSupport" to true),
                )),
            )) { result, error ->
                if (error != null) return@request stop(error)
                val capabilities = result?.asJsonObject?.getAsJsonObject("capabilities")
                    ?: return@request stop("Server sent no capabilities")
                val synchronization = capabilities.get("textDocumentSync")
                when {
                    synchronization is JsonObject -> {
                        openClose = synchronization.get("openClose")?.asBoolean == true
                        sync = synchronization.get("change")?.asInt ?: 0
                        val saving = synchronization.get("save")
                        save = saving?.isJsonObject == true || saving?.asBoolean == true
                        includeText = saving?.takeIf { it.isJsonObject }?.asJsonObject
                            ?.get("includeText")?.asBoolean == true
                    }
                    synchronization?.isJsonPrimitive == true -> {
                        sync = synchronization.asInt
                        openClose = sync != 0
                    }
                }
                hover = capabilities.supports("hoverProvider")
                navigation = LspNavigation.entries.filter { capabilities.supports(it.capability) }.toSet()
                notify("initialized", emptyMap<String, Any>())
                ready = true
                if (openClose) notify("textDocument/didOpen", mapOf("textDocument" to mapOf(
                    "uri" to uri, "languageId" to languageId, "version" to version, "text" to content,
                )))
                status("LSP connected", command.first())
            }
        }
    }

    fun change(text: String, revision: Long) = submit {
        if (closing || revision <= this.revision) return@submit
        val previous = content
        content = text
        this.revision = revision
        if (!ready || sync !in 1..2) return@submit
        version++
        val change = mutableMapOf<String, Any>("text" to text)
        if (sync == 2) change["range"] = mapOf(
            "start" to LspPosition(0, 0),
            "end" to LspPosition(previous.count { it == '\n' }, previous.substringAfterLast('\n').length),
        )
        notify("textDocument/didChange", mapOf(
            "textDocument" to mapOf("uri" to uri, "version" to version), "contentChanges" to listOf(change),
        ))
    }

    fun saved() = submit {
        if (ready && !closing && save) {
            val params = mutableMapOf<String, Any>("textDocument" to mapOf("uri" to uri))
            if (includeText) params["text"] = content
            notify("textDocument/didSave", params)
        }
    }

    fun hover(position: LspPosition, result: (String?, String?) -> Unit) = submit {
        if (!ready || closing || !hover) {
            result(null, "Hover is unavailable for this document.")
            return@submit
        }
        hoverId?.let(::cancel)
        hoverId = request("textDocument/hover", mapOf(
            "textDocument" to mapOf("uri" to uri), "position" to position,
        )) { response, error ->
            hoverId = null
            result(response?.takeUnless { it.isJsonNull }?.asJsonObject?.get("contents")?.let(::hoverText), error)
        }
    }

    fun navigate(
        kind: LspNavigation, position: LspPosition, result: (List<LspLocation>, String?) -> Unit,
    ) = submit {
        if (!ready || closing || kind !in navigation) {
            result(emptyList(), "The language server does not support this navigation request.")
            return@submit
        }
        val params = mutableMapOf<String, Any>("textDocument" to mapOf("uri" to uri), "position" to position)
        if (kind == LspNavigation.REFERENCES) params["context"] = mapOf("includeDeclaration" to true)
        request(kind.method, params) { response, error ->
            val locations = when {
                response is JsonObject -> listOf(response)
                response?.isJsonArray == true -> response.asJsonArray.filterIsInstance<JsonObject>()
                else -> emptyList()
            }.mapNotNull(::location).distinct()
            result(locations, error)
        }
    }

    override fun close() = submit {
        if (closing) return@submit
        closing = true
        if (!ready) return@submit stop()
        hoverId?.let(::cancel)
        if (openClose) notify("textDocument/didClose", mapOf("textDocument" to mapOf("uri" to uri)))
        request("shutdown", null, timeoutSeconds = 2) { _, error ->
            if (error == null) notify("exit", null)
            worker.schedule({ stop() }, 500, TimeUnit.MILLISECONDS)
        }
    }

    private fun receive(message: JsonObject) {
        val method = message.get("method")?.asString
        val id = message.get("id")
        if (method == null) {
            if (id?.isJsonPrimitive == true && id.asJsonPrimitive.isNumber) {
                pending.remove(id.asInt)?.invoke(message.get("result"), message.getAsJsonObject("error")?.get("message")?.asString)
            }
            return
        }
        if (id != null) {
            send(mapOf("id" to id, "error" to mapOf("code" to -32601, "message" to "Unsupported client method: $method")))
            return
        }
        if (method != "textDocument/publishDiagnostics" || !ready || closing) return
        val params = message.getAsJsonObject("params") ?: return
        if (params.get("uri")?.asString != uri) return
        val diagnosticVersion = params.get("version")?.takeUnless { it.isJsonNull }?.asInt
        if (diagnosticVersion != null && diagnosticVersion != version) return
        val entries = params.getAsJsonArray("diagnostics")?.map { value ->
            val entry = value.asJsonObject
            val range = entry.getAsJsonObject("range")
            LspDiagnostic(
                gson.fromJson(range.get("start"), LspPosition::class.java),
                gson.fromJson(range.get("end"), LspPosition::class.java),
                entry.get("message").asString, entry.get("severity")?.asInt ?: 1,
            )
        }.orEmpty()
        diagnostics(revision, entries)
    }

    private fun JsonObject.supports(capability: String): Boolean {
        val value = get(capability)
        return value is JsonObject || (value?.isJsonPrimitive == true &&
            value.asJsonPrimitive.isBoolean && value.asBoolean)
    }

    private fun location(entry: JsonObject): LspLocation? {
        val uri = (entry.get("targetUri") ?: entry.get("uri"))?.takeIf { it.isJsonPrimitive }?.asString ?: return null
        val path = try {
            val source = URI.create(uri)
            if (!source.scheme.equals("file", ignoreCase = true) || !source.authority.isNullOrEmpty()) return null
            Path.of(source)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val range = entry.getAsJsonObject("targetSelectionRange") ?: entry.getAsJsonObject("range") ?: return null
        val position = gson.fromJson(range.get("start"), LspPosition::class.java) ?: return null
        if (position.line < 0 || position.character < 0) return null
        return LspLocation(path, position)
    }

    private fun hoverText(value: JsonElement): String = when {
        value.isJsonArray -> value.asJsonArray.joinToString("\n\n", transform = ::hoverText)
        value.isJsonObject -> value.asJsonObject.get("value")?.asString.orEmpty()
        value.isJsonPrimitive -> value.asString
        else -> ""
    }

    private fun request(
        method: String, params: Any?, timeoutSeconds: Long = 15, callback: (JsonElement?, String?) -> Unit,
    ): Int {
        val id = ++nextId
        pending[id] = callback
        send(mapOf("id" to id, "method" to method, "params" to params))
        worker.schedule({
            safely {
                val handler = pending.remove(id) ?: return@safely
                notify("\$/cancelRequest", mapOf("id" to id))
                handler(null, "Server timed out responding to $method")
            }
        }, timeoutSeconds, TimeUnit.SECONDS)
        return id
    }

    private fun cancel(id: Int) {
        if (pending.remove(id) != null) notify("\$/cancelRequest", mapOf("id" to id))
    }

    private fun notify(method: String, params: Any?) = send(mapOf("method" to method, "params" to params))

    private fun send(fields: Map<String, Any?>) {
        val message = JsonObject().apply {
            addProperty("jsonrpc", "2.0")
            fields.filterValues { it != null }.forEach { (key, value) -> add(key, gson.toJsonTree(value) ?: JsonNull.INSTANCE) }
        }
        LspFraming.write(requireNotNull(process).outputStream, gson.toJson(message))
    }

    private fun submit(action: () -> Unit) {
        try {
            worker.execute { safely(action) }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            // A closed session no longer accepts work.
        }
    }

    private fun safely(action: () -> Unit) {
        if (worker.isShutdown) return
        try {
            action()
        } catch (error: Exception) {
            stop(error.message ?: error.javaClass.simpleName)
        }
    }

    private fun stop(error: String? = null) {
        if (worker.isShutdown) return
        worker.shutdownNow()
        pending.clear()
        process?.let { if (it.isAlive) it.destroyForcibly() }
        if (error != null && !closing) {
            logger.warning(error)
            status("LSP failed", error)
        }
    }

    private companion object {
        val gson = Gson()
        val logger = Logger.getLogger(LanguageServerSession::class.java.name)
    }
}
