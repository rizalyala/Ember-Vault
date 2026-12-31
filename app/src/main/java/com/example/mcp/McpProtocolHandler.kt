package com.example.mcp

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

data class McpDispatchResponse(
    val statusCode: Int,
    val jsonBody: String?,
    val assignSessionHeader: Boolean = false
)

/**
 * Stateless Streamable HTTP JSON-RPC 2.0 handler implementing the core MCP protocol lifecycle.
 */
class McpProtocolHandler(
    private val toolExecutor: McpToolExecutor,
    private val serverVersion: String = "1.0",
    private val onActivity: (toolName: String, statusLabel: String, isError: Boolean) -> Unit = { _, _, _ -> }
) {

    suspend fun handleJsonRpcPayload(rawBody: String): McpDispatchResponse {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) {
            return McpDispatchResponse(400, jsonRpcError(null, -32700, "Empty request body").toString())
        }

        return try {
            if (trimmed.startsWith("[")) {
                val batch = JSONArray(trimmed)
                if (batch.length() == 0) {
                    return McpDispatchResponse(400, jsonRpcError(null, -32600, "Empty JSON-RPC batch").toString())
                }
                val responses = JSONArray()
                var assignSession = false
                for (i in 0 until batch.length()) {
                    val item = batch.optJSONObject(i)
                    if (item == null) {
                        responses.put(jsonRpcError(null, -32600, "Invalid request object"))
                        continue
                    }
                    val (respObj, isInit) = dispatchSingle(item)
                    if (isInit) assignSession = true
                    if (respObj != null) responses.put(respObj)
                }
                if (responses.length() == 0) {
                    McpDispatchResponse(202, null)
                } else {
                    McpDispatchResponse(200, responses.toString(), assignSessionHeader = assignSession)
                }
            } else {
                val request = JSONObject(trimmed)
                val (respObj, isInit) = dispatchSingle(request)
                if (respObj == null) {
                    McpDispatchResponse(202, null)
                } else {
                    McpDispatchResponse(200, respObj.toString(), assignSessionHeader = isInit)
                }
            }
        } catch (_: Exception) {
            McpDispatchResponse(400, jsonRpcError(null, -32700, "Parse error: invalid JSON").toString())
        }
    }

    private suspend fun dispatchSingle(request: JSONObject): Pair<JSONObject?, Boolean> {
        val hasId = request.has("id") && !request.isNull("id")
        val id: Any? = if (hasId) request.get("id") else null
        val jsonrpc = request.optString("jsonrpc", "")
        val method = request.optString("method", "")

        if (jsonrpc != "2.0" || method.isEmpty()) {
            return if (hasId) {
                jsonRpcError(id, -32600, "Invalid JSON-RPC 2.0 request") to false
            } else {
                null to false
            }
        }

        // Notifications do not return a JSON-RPC response body
        if (!hasId) {
            if (method == "notifications/initialized") {
                onActivity("initialized", "Connected", false)
            }
            return null to false
        }

        return when (method) {
            "initialize" -> {
                val params = request.optJSONObject("params")
                val requestedVersion = params?.optString("protocolVersion", "").orEmpty()
                val chosenVersion = if (SUPPORTED_VERSIONS.contains(requestedVersion)) {
                    requestedVersion
                } else {
                    LATEST_PROTOCOL_VERSION
                }
                val result = JSONObject()
                    .put("protocolVersion", chosenVersion)
                    .put("capabilities", JSONObject().put("tools", JSONObject().put("listChanged", false)))
                    .put(
                        "serverInfo",
                        JSONObject()
                            .put("name", "uteku-vault-mcp")
                            .put("version", serverVersion)
                    )
                    .put(
                        "instructions",
                        "Access notes in the active Uteku vault. Allowed actions: list, search, read, tags, backlinks, create, and append."
                    )
                onActivity("initialize", "OK", false)
                jsonRpcResult(id, result) to true
            }

            "ping" -> jsonRpcResult(id, JSONObject()) to false

            "tools/list" -> {
                val result = JSONObject().put("tools", toolExecutor.toolsListJson())
                onActivity("tools/list", "OK", false)
                jsonRpcResult(id, result) to false
            }

            "tools/call" -> {
                val params = request.optJSONObject("params")
                    ?: return jsonRpcError(id, -32602, "Missing params object") to false
                val toolName = params.optString("name", "").trim()
                if (toolName.isEmpty()) {
                    return jsonRpcError(id, -32602, "Missing tool name") to false
                }
                val toolArgs = params.optJSONObject("arguments") ?: JSONObject()
                val callResult = toolExecutor.callTool(toolName, toolArgs)
                val content = JSONArray().put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", callResult.text)
                )
                val resultObj = JSONObject()
                    .put("content", content)
                    .put("isError", callResult.isError)
                onActivity(toolName, if (callResult.isError) "Rejected" else "OK", callResult.isError)
                jsonRpcResult(id, resultObj) to false
            }

            else -> jsonRpcError(id, -32601, "Method not found: $method") to false
        }
    }

    private fun jsonRpcResult(id: Any?, result: JSONObject): JSONObject {
        return JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id ?: JSONObject.NULL)
            .put("result", result)
    }

    private fun jsonRpcError(id: Any?, code: Int, message: String): JSONObject {
        return JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id ?: JSONObject.NULL)
            .put("error", JSONObject().put("code", code).put("message", message))
    }

    companion object {
        const val LATEST_PROTOCOL_VERSION = "2025-03-26"
        private val SUPPORTED_VERSIONS = setOf("2025-03-26", "2024-11-05")

        /**
         * Constant-time Bearer token check preventing timing side channels.
         */
        fun validateBearerToken(authorizationHeader: String?, expectedToken: String): Boolean {
            if (expectedToken.isBlank() || authorizationHeader.isNullOrBlank()) return false
            val prefix = "Bearer "
            if (!authorizationHeader.regionMatches(0, prefix, 0, prefix.length, ignoreCase = true)) {
                return false
            }
            val provided = authorizationHeader.substring(prefix.length).trim()
            if (provided.isEmpty()) return false
            val a = provided.toByteArray(Charsets.UTF_8)
            val b = expectedToken.toByteArray(Charsets.UTF_8)
            return MessageDigest.isEqual(a, b)
        }

        /**
         * Allows native/desktop MCP clients (no Origin header) and same-host/loopback origins,
         * while rejecting cross-origin browser requests to guard against DNS rebinding attacks.
         */
        fun isAllowedOrigin(originHeader: String?, hostHeader: String?): Boolean {
            if (originHeader.isNullOrBlank()) return true
            val originHost = runCatching { URI(originHeader.trim()).host }
                .getOrNull()
                ?.removePrefix("[")
                ?.removeSuffix("]")
                ?.lowercase(Locale.ROOT)
                ?: return false
            if (originHost == "localhost" || originHost == "127.0.0.1" || originHost == "::1") {
                return true
            }
            val rawHost = hostHeader?.trim().orEmpty()
            val expectedHost = when {
                rawHost.startsWith("[") -> rawHost.substringAfter('[').substringBefore(']')
                else -> rawHost.substringBefore(':')
            }.lowercase(Locale.ROOT)
            return expectedHost.isNotEmpty() && originHost == expectedHost
        }
    }
}
