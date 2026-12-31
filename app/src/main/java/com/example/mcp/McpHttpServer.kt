package com.example.mcp

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, zero-dependency HTTP/1.1 Streamable HTTP server for MCP.
 * Enforces Bearer token auth, Origin checks, strict body/header limits, socket timeouts,
 * and bounded concurrency with zero wildcard CORS headers.
 */
class McpHttpServer(
    private val port: Int,
    private val bindAddress: InetAddress? = null,
    private val protocolHandler: McpProtocolHandler,
    private val apiTokenProvider: () -> String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionSemaphore = Semaphore(MAX_CONCURRENT_CONNECTIONS)
    private val activeSessions = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    val boundPort: Int
        get() = serverSocket?.localPort ?: port

    val isRunning: Boolean
        get() = serverSocket != null && serverSocket?.isClosed == false

    fun start() {
        check(serverSocket == null) { "MCP server already started" }
        val socket = ServerSocket(port, 32, bindAddress)
        serverSocket = socket
        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: SocketException) {
                    break
                } catch (_: Exception) {
                    continue
                }
                launch {
                    connectionSemaphore.withPermit {
                        handleClient(client)
                    }
                }
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        activeSessions.clear()
        scope.cancel()
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                client.soTimeout = SOCKET_TIMEOUT_MS
                val input = BufferedInputStream(client.getInputStream())
                val output = client.getOutputStream()

                val req = readHttpRequest(input) ?: run {
                    writeJsonResponse(output, 400, errorJson("Malformed or oversized HTTP request"))
                    return
                }

                val path = req.target.substringBefore('?')
                val host = req.headers["host"]
                val origin = req.headers["origin"]

                when {
                    path == "/health" && req.method == "GET" -> {
                        val health = JSONObject()
                            .put("ok", true)
                            .put("app", "Uteku")
                            .toString()
                        writeJsonResponse(output, 200, health)
                    }

                    path == "/mcp" -> {
                        if (!McpProtocolHandler.isAllowedOrigin(origin, host)) {
                            writeJsonResponse(output, 403, errorJson("Cross-origin request denied"))
                            return
                        }
                        if (!McpProtocolHandler.validateBearerToken(req.headers["authorization"], apiTokenProvider())) {
                            writeJsonResponse(
                                output = output,
                                statusCode = 401,
                                jsonBody = errorJson("Unauthorized: missing or invalid Bearer token"),
                                extraHeaders = mapOf("WWW-Authenticate" to "Bearer realm=\"Uteku MCP\"")
                            )
                            return
                        }

                        when (req.method) {
                            "POST" -> {
                                val dispatch = protocolHandler.handleJsonRpcPayload(req.body)
                                val extra = mutableMapOf<String, String>()
                                if (dispatch.assignSessionHeader) {
                                    val sessionId = UUID.randomUUID().toString()
                                    activeSessions.add(sessionId)
                                    extra["Mcp-Session-Id"] = sessionId
                                } else {
                                    val existing = req.headers["mcp-session-id"]
                                    if (!existing.isNullOrBlank() && activeSessions.contains(existing)) {
                                        extra["Mcp-Session-Id"] = existing
                                    }
                                }
                                if (dispatch.jsonBody == null) {
                                    writeEmptyResponse(output, dispatch.statusCode, extra)
                                } else {
                                    writeJsonResponse(output, dispatch.statusCode, dispatch.jsonBody, extra)
                                }
                            }

                            "DELETE" -> {
                                req.headers["mcp-session-id"]?.let { activeSessions.remove(it) }
                                writeEmptyResponse(output, 204)
                            }

                            "GET" -> {
                                writeJsonResponse(
                                    output = output,
                                    statusCode = 405,
                                    jsonBody = errorJson("Use POST /mcp for Streamable HTTP requests"),
                                    extraHeaders = mapOf("Allow" to "POST, DELETE")
                                )
                            }

                            else -> {
                                writeJsonResponse(
                                    output = output,
                                    statusCode = 405,
                                    jsonBody = errorJson("Method not allowed"),
                                    extraHeaders = mapOf("Allow" to "POST, DELETE")
                                )
                            }
                        }
                    }

                    else -> {
                        writeJsonResponse(output, 404, errorJson("Not found"))
                    }
                }
            }
        }
    }

    private data class ParsedHttpRequest(
        val method: String,
        val target: String,
        val headers: Map<String, String>,
        val body: String
    )

    private fun readHttpRequest(input: BufferedInputStream): ParsedHttpRequest? {
        val headerBytes = ByteArrayOutputStream()
        var prev1 = -1
        var prev2 = -1
        var prev3 = -1
        while (headerBytes.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) return null
            headerBytes.write(b)
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                break
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        if (headerBytes.size() >= MAX_HEADER_BYTES) return null

        val headerText = headerBytes.toString(Charsets.ISO_8859_1.name())
        val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val requestParts = lines.first().split(' ')
        if (requestParts.size < 2) return null
        val method = requestParts[0].uppercase(Locale.ROOT)
        val target = requestParts[1]

        val headers = mutableMapOf<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim().lowercase(Locale.ROOT)
                val value = line.substring(idx + 1).trim()
                headers[key] = value
            }
        }

        val transferEncoding = headers["transfer-encoding"]?.lowercase(Locale.ROOT)
        if (transferEncoding != null && transferEncoding.contains("chunked")) {
            val bodyBytes = readChunkedBody(input) ?: return null
            return ParsedHttpRequest(method, target, headers, bodyBytes.toString(Charsets.UTF_8))
        }

        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        if (contentLength < 0 || contentLength > MAX_BODY_BYTES) return null
        val body = if (contentLength > 0) {
            val buffer = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val read = input.read(buffer, offset, contentLength - offset)
                if (read == -1) return null
                offset += read
            }
            String(buffer, Charsets.UTF_8)
        } else {
            ""
        }
        return ParsedHttpRequest(method, target, headers, body)
    }

    private fun readChunkedBody(input: BufferedInputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readAsciiLine(input) ?: return null
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: return null
            if (chunkSize < 0) return null
            if (chunkSize == 0) {
                readAsciiLine(input)
                return out.toByteArray()
            }
            if (out.size() + chunkSize > MAX_BODY_BYTES) return null
            var remaining = chunkSize
            val buf = ByteArray(minOf(remaining, 8192))
            while (remaining > 0) {
                val n = input.read(buf, 0, minOf(remaining, buf.size))
                if (n == -1) return null
                out.write(buf, 0, n)
                remaining -= n
            }
            readAsciiLine(input)
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val line = ByteArrayOutputStream()
        while (line.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) return null
            if (b == '\n'.code) {
                val bytes = line.toByteArray()
                val len = if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.ISO_8859_1)
            }
            line.write(b)
        }
        return null
    }

    private fun writeJsonResponse(
        output: OutputStream,
        statusCode: Int,
        jsonBody: String,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(reasonPhrase(statusCode)).append("\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            extraHeaders.forEach { (k, v) ->
                append(k).append(": ").append(v).append("\r\n")
            }
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(Charsets.ISO_8859_1))
        output.write(bodyBytes)
        output.flush()
    }

    private fun writeEmptyResponse(
        output: OutputStream,
        statusCode: Int,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val headers = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(reasonPhrase(statusCode)).append("\r\n")
            append("Content-Length: 0\r\n")
            append("Cache-Control: no-store\r\n")
            extraHeaders.forEach { (k, v) ->
                append(k).append(": ").append(v).append("\r\n")
            }
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(Charsets.ISO_8859_1))
        output.flush()
    }

    private fun errorJson(message: String): String =
        JSONObject().put("error", message).toString()

    private fun reasonPhrase(code: Int): String = when (code) {
        200 -> "OK"
        202 -> "Accepted"
        204 -> "No Content"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        else -> "Error"
    }

    companion object {
        private const val SOCKET_TIMEOUT_MS = 10_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_BODY_BYTES = 1024 * 1024
        private const val MAX_CONCURRENT_CONNECTIONS = 8
    }
}
