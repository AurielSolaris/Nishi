package dev.nishi.workspace

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

internal object LspFraming {
    private const val MAX_MESSAGE = 32 * 1024 * 1024

    fun read(input: InputStream): String? {
        var length: Int? = null
        while (true) {
            val line = StringBuilder()
            while (true) {
                val byte = input.read()
                if (byte < 0) {
                    if (line.isEmpty() && length == null) return null
                    throw EOFException("Incomplete LSP header")
                }
                if (byte == 13) {
                    require(input.read() == 10) { "Invalid LSP header line ending" }
                    break
                }
                require(byte in 32..126 && line.length < 8192) { "Invalid LSP header" }
                line.append(byte.toChar())
            }
            if (line.isEmpty()) break
            if (line.toString().substringBefore(':').equals("Content-Length", ignoreCase = true)) {
                require(length == null) { "Duplicate LSP Content-Length" }
                length = line.toString().substringAfter(':', "").trim().toIntOrNull()
                require(length != null && length in 1..MAX_MESSAGE) { "Invalid LSP Content-Length" }
            }
        }
        val size = requireNotNull(length) { "Missing LSP Content-Length" }
        val body = input.readNBytes(size)
        if (body.size != size) throw EOFException("Incomplete LSP message")
        return body.toString(Charsets.UTF_8)
    }

    fun write(output: OutputStream, message: String) {
        val bytes = message.toByteArray(Charsets.UTF_8)
        require(bytes.size in 1..MAX_MESSAGE) { "Invalid LSP message size" }
        output.write("Content-Length: ${bytes.size}\r\n\r\n".toByteArray(Charsets.US_ASCII))
        output.write(bytes)
        output.flush()
    }
}
