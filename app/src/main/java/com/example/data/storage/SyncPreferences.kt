package com.example.data.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
    val seededStarterVault: Boolean = false
)

class SyncPreferences(private val context: Context) {

    private object Keys {
        val FOLDER_URI = stringPreferencesKey("sync_folder_uri")
        val FOLDER_NAME = stringPreferencesKey("sync_folder_name")
        val SYNC_MODE = stringPreferencesKey("sync_mode")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        val LAST_SYNC_SUMMARY = stringPreferencesKey("last_sync_summary")
        val SEEDED = booleanPreferencesKey("seeded_starter_vault")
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
            seededStarterVault = prefs[Keys.SEEDED] ?: false
        )
    }

    suspend fun setSyncFolder(uri: String?, displayName: String?) {
        context.syncDataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(Keys.FOLDER_URI)
                prefs.remove(Keys.FOLDER_NAME)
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
}
