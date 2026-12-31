package com.example.data.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.syncDataStore by preferencesDataStore(name = "embervault_prefs")

enum class SyncMode(val label: String, val description: String) {
    MERGE_NEWEST("Merge Newest", "Compare timestamps and keep the latest edit from either side."),
    PUSH_ONLY("Push to Folder", "Mirror your private vault outward to the chosen folder."),
    PULL_ONLY("Pull from Folder", "Import new and updated .md files from the folder into your vault.")
}

data class SyncSettings(
    val folderUri: String? = null,
    val folderName: String? = null,
    val syncMode: SyncMode = SyncMode.MERGE_NEWEST,
    val lastSyncTime: Long = 0L,
    val lastSyncSummary: String = "Not synced yet",
    val seededStarterVault: Boolean = false,
    val autoSyncEnabled: Boolean = true,
    val lockedVaultId: String? = null
) {
    val isVaultLocked: Boolean
        get() = folderUri != null
}

enum class EditorTextScale(val label: String, val editorSp: Float, val previewSp: Float) {
    COMPACT("Compact", 13.5f, 14f),
    COMFORTABLE("Comfortable", 15f, 16f),
    LARGE("Large", 17f, 18f)
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class NoteSortOrder(val label: String) {
    MODIFIED_DESC("Newest edited"),
    MODIFIED_ASC("Oldest edited"),
    TITLE_ASC("Title A–Z"),
    TITLE_DESC("Title Z–A"),
    WORD_COUNT_DESC("Longest")
}

enum class NoteViewMode(val label: String) {
    LIST("List"),
    GRID("Grid")
}

data class AppPreferences(
    val defaultEditorMode: String = "PREVIEW",
    val editorTextScale: EditorTextScale = EditorTextScale.COMFORTABLE,
    val compactNoteRows: Boolean = false,
    val smartListContinuation: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val noteSortOrder: NoteSortOrder = NoteSortOrder.MODIFIED_DESC,
    val noteViewMode: NoteViewMode = NoteViewMode.LIST,
    val hasCompletedOnboarding: Boolean = false
)

data class McpPreferences(
    val enabled: Boolean = false,
    val port: Int = DEFAULT_MCP_PORT,
    val apiToken: String = ""
) {
    companion object {
        const val DEFAULT_MCP_PORT = 8765
        const val MIN_MCP_PORT = 1024
        const val MAX_MCP_PORT = 65535
    }
}

class SyncPreferences(private val context: Context) {

    private object Keys {
        val FOLDER_URI = stringPreferencesKey("sync_folder_uri")
        val FOLDER_NAME = stringPreferencesKey("sync_folder_name")
        val SYNC_MODE = stringPreferencesKey("sync_mode")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        val LAST_SYNC_SUMMARY = stringPreferencesKey("last_sync_summary")
        val SEEDED = booleanPreferencesKey("seeded_starter_vault")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val LOCKED_VAULT_ID = stringPreferencesKey("locked_vault_id")
        val DEFAULT_EDITOR_MODE = stringPreferencesKey("default_editor_mode")
        val EDITOR_TEXT_SCALE = stringPreferencesKey("editor_text_scale")
        val COMPACT_NOTE_ROWS = booleanPreferencesKey("compact_note_rows")
        val SMART_LIST_CONTINUATION = booleanPreferencesKey("smart_list_continuation")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val NOTE_SORT_ORDER = stringPreferencesKey("note_sort_order")
        val NOTE_VIEW_MODE = stringPreferencesKey("note_view_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MCP_ENABLED = booleanPreferencesKey("mcp_server_enabled")
        val MCP_PORT = stringPreferencesKey("mcp_server_port")
        val MCP_API_TOKEN = stringPreferencesKey("mcp_server_api_token")
    }

    val settingsFlow: Flow<SyncSettings> = context.syncDataStore.data.map { prefs ->
        val modeRaw = prefs[Keys.SYNC_MODE] ?: SyncMode.MERGE_NEWEST.name
        val mode = runCatching { SyncMode.valueOf(modeRaw) }.getOrDefault(SyncMode.MERGE_NEWEST)
        SyncSettings(
            folderUri = prefs[Keys.FOLDER_URI],
            folderName = prefs[Keys.FOLDER_NAME],
            syncMode = mode,
            lastSyncTime = prefs[Keys.LAST_SYNC_TIME] ?: 0L,
            lastSyncSummary = prefs[Keys.LAST_SYNC_SUMMARY] ?: "Not synced yet",
            seededStarterVault = prefs[Keys.SEEDED] ?: false,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            lockedVaultId = prefs[Keys.LOCKED_VAULT_ID]
        )
    }

    val appPreferencesFlow: Flow<AppPreferences> = context.syncDataStore.data.map { prefs ->
        val defaultMode = prefs[Keys.DEFAULT_EDITOR_MODE] ?: "PREVIEW"
        val scaleRaw = prefs[Keys.EDITOR_TEXT_SCALE] ?: EditorTextScale.COMFORTABLE.name
        val scale = runCatching { EditorTextScale.valueOf(scaleRaw) }
            .getOrDefault(EditorTextScale.COMFORTABLE)
        val themeRaw = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        val themeMode = runCatching { AppThemeMode.valueOf(themeRaw) }
            .getOrDefault(AppThemeMode.SYSTEM)
        val sortRaw = prefs[Keys.NOTE_SORT_ORDER] ?: NoteSortOrder.MODIFIED_DESC.name
        val sortOrder = runCatching { NoteSortOrder.valueOf(sortRaw) }
            .getOrDefault(NoteSortOrder.MODIFIED_DESC)
        val viewRaw = prefs[Keys.NOTE_VIEW_MODE] ?: NoteViewMode.LIST.name
        val viewMode = runCatching { NoteViewMode.valueOf(viewRaw) }
            .getOrDefault(NoteViewMode.LIST)
        AppPreferences(
            defaultEditorMode = if (defaultMode == "WRITE") "WRITE" else "PREVIEW",
            editorTextScale = scale,
            compactNoteRows = prefs[Keys.COMPACT_NOTE_ROWS] ?: false,
            smartListContinuation = prefs[Keys.SMART_LIST_CONTINUATION] ?: true,
            themeMode = themeMode,
            noteSortOrder = sortOrder,
            noteViewMode = viewMode,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun setDefaultEditorMode(modeName: String) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_EDITOR_MODE] = if (modeName == "WRITE") "WRITE" else "PREVIEW"
        }
    }

    suspend fun setEditorTextScale(scale: EditorTextScale) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.EDITOR_TEXT_SCALE] = scale.name
        }
    }

    suspend fun setCompactNoteRows(compact: Boolean) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.COMPACT_NOTE_ROWS] = compact
        }
    }

    suspend fun setSmartListContinuation(enabled: Boolean) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.SMART_LIST_CONTINUATION] = enabled
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setNoteSortOrder(order: NoteSortOrder) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.NOTE_SORT_ORDER] = order.name
        }
    }

    suspend fun setNoteViewMode(mode: NoteViewMode) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.NOTE_VIEW_MODE] = mode.name
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun bindVaultFolder(uri: String, displayName: String?, vaultId: String) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.FOLDER_URI] = uri
            prefs[Keys.FOLDER_NAME] = displayName ?: "Selected Folder"
            prefs[Keys.LOCKED_VAULT_ID] = vaultId
        }
    }

    suspend fun unlinkVaultFolder() {
        context.syncDataStore.edit { prefs ->
            prefs.remove(Keys.FOLDER_URI)
            prefs.remove(Keys.FOLDER_NAME)
            prefs.remove(Keys.LOCKED_VAULT_ID)
            prefs.remove(Keys.LAST_SYNC_TIME)
            prefs[Keys.LAST_SYNC_SUMMARY] = "Not synced yet"
        }
    }

    suspend fun setSyncFolder(uri: String?, displayName: String?) {
        context.syncDataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(Keys.FOLDER_URI)
                prefs.remove(Keys.FOLDER_NAME)
                prefs.remove(Keys.LOCKED_VAULT_ID)
            } else {
                prefs[Keys.FOLDER_URI] = uri
                prefs[Keys.FOLDER_NAME] = displayName ?: "Selected Folder"
            }
        }
    }

    suspend fun setSyncMode(mode: SyncMode) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.SYNC_MODE] = mode.name
        }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.AUTO_SYNC_ENABLED] = enabled
        }
    }

    suspend fun recordSyncResult(timestamp: Long, summary: String) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIME] = timestamp
            prefs[Keys.LAST_SYNC_SUMMARY] = summary
        }
    }

    suspend fun markSeeded() {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.SEEDED] = true
        }
    }

    val graphSettingsJsonFlow: Flow<String?> = context.syncDataStore.data.map { prefs ->
        prefs[GRAPH_SETTINGS_KEY]
    }

    suspend fun saveGraphSettingsJson(json: String) {
        context.syncDataStore.edit { prefs ->
            prefs[GRAPH_SETTINGS_KEY] = json
        }
    }

    val mcpPreferencesFlow: Flow<McpPreferences> = context.syncDataStore.data.map { prefs ->
        val rawPort = prefs[Keys.MCP_PORT]?.toIntOrNull() ?: McpPreferences.DEFAULT_MCP_PORT
        val safePort = rawPort.coerceIn(McpPreferences.MIN_MCP_PORT, McpPreferences.MAX_MCP_PORT)
        McpPreferences(
            enabled = prefs[Keys.MCP_ENABLED] ?: false,
            port = safePort,
            apiToken = prefs[Keys.MCP_API_TOKEN].orEmpty()
        )
    }

    suspend fun setMcpEnabled(enabled: Boolean) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.MCP_ENABLED] = enabled
        }
    }

    suspend fun setMcpPort(port: Int) {
        val safePort = port.coerceIn(McpPreferences.MIN_MCP_PORT, McpPreferences.MAX_MCP_PORT)
        context.syncDataStore.edit { prefs ->
            prefs[Keys.MCP_PORT] = safePort.toString()
        }
    }

    suspend fun setMcpToken(token: String) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.MCP_API_TOKEN] = token
        }
    }

    suspend fun ensureMcpToken(): String {
        val existing = mcpPreferencesFlow.first().apiToken
        if (existing.isNotBlank()) return existing
        val fresh = generateMcpToken()
        setMcpToken(fresh)
        return fresh
    }

    suspend fun rotateMcpToken(): String {
        val fresh = generateMcpToken()
        setMcpToken(fresh)
        return fresh
    }

    companion object {
        private val GRAPH_SETTINGS_KEY = stringPreferencesKey("graph_settings_json")

        fun generateMcpToken(): String {
            val bytes = ByteArray(24)
            SecureRandom().nextBytes(bytes)
            val hex = StringBuilder(bytes.size * 2)
            for (b in bytes) {
                hex.append(Character.forDigit((b.toInt() ushr 4) and 0xF, 16))
                hex.append(Character.forDigit(b.toInt() and 0xF, 16))
            }
            return "utk_$hex"
        }
    }
}
