package com.example.mcp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

data class McpActivityEntry(
    val id: Long,
    val timestampMs: Long,
    val toolName: String,
    val statusLabel: String,
    val isError: Boolean
)

data class McpRuntimeState(
    val isRunning: Boolean = false,
    val bindUrl: String? = null,
    val localLoopbackUrl: String? = null,
    val activePort: Int = 8765,
    val activeVaultName: String? = null,
    val requestCount: Int = 0,
    val errorMessage: String? = null,
    val recentActivity: List<McpActivityEntry> = emptyList()
)

/**
 * In-memory runtime state shared between McpForegroundService and the Settings UI.
 * Never stores note bodies, query strings, or API tokens.
 */
object McpServerStateHolder {
    private const val MAX_ACTIVITY_ENTRIES = 10

    @Volatile
    private var nextEntryId: Long = 1L

    private val _state = MutableStateFlow(McpRuntimeState())
    val state: StateFlow<McpRuntimeState> = _state.asStateFlow()

    fun setRunning(
        bindUrl: String,
        loopbackUrl: String,
        port: Int,
        activeVaultName: String?
    ) {
        _state.update {
            it.copy(
                isRunning = true,
                bindUrl = bindUrl,
                localLoopbackUrl = loopbackUrl,
                activePort = port,
                activeVaultName = activeVaultName,
                errorMessage = null
            )
        }
    }

    fun setStopped(errorMessage: String? = null) {
        _state.update {
            it.copy(
                isRunning = false,
                bindUrl = null,
                localLoopbackUrl = null,
                errorMessage = errorMessage
            )
        }
    }

    fun updateActiveVaultName(vaultName: String?) {
        _state.update { it.copy(activeVaultName = vaultName) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun recordRequest(toolName: String, statusLabel: String, isError: Boolean) {
        val entry = McpActivityEntry(
            id = nextEntryId++,
            timestampMs = System.currentTimeMillis(),
            toolName = toolName,
            statusLabel = statusLabel,
            isError = isError
        )
        _state.update { current ->
            current.copy(
                requestCount = current.requestCount + 1,
                recentActivity = (listOf(entry) + current.recentActivity).take(MAX_ACTIVITY_ENTRIES)
            )
        }
    }
}

/**
 * Builds a standard `mcpServers` JSON configuration snippet ready to paste into MCP clients.
 */
fun buildMcpClientConfigJson(serverUrl: String, apiToken: String): String {
    val headers = JSONObject().put("Authorization", "Bearer $apiToken")
    val serverEntry = JSONObject()
        .put("url", serverUrl)
        .put("headers", headers)
    val servers = JSONObject().put("uteku", serverEntry)
    return JSONObject().put("mcpServers", servers).toString(2)
}
