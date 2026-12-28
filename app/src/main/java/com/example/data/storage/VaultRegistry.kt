package com.example.data.storage

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class VaultStorageMode(val label: String) {
    PRIVATE("Private"),
    LINKED_FOLDER("Synced Folder")
}

data class VaultProfile(
    val id: String,
    val name: String,
    val storageMode: VaultStorageMode = VaultStorageMode.PRIVATE,
    val usesLegacyRoot: Boolean = false,
    val syncTreeUri: String? = null,
    val syncDisplayName: String? = null,
    val syncMode: SyncMode = SyncMode.MERGE_NEWEST,
    val autoSyncEnabled: Boolean = true,
    val lockedVaultMarkerId: String? = null,
    val lastSyncTime: Long = 0L,
    val lastSyncSummary: String = "Not synced yet",
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val noteCount: Int = 0,
    val snippetCount: Int = 0
) {
    val isLinked: Boolean
        get() = storageMode == VaultStorageMode.LINKED_FOLDER && !syncTreeUri.isNullOrBlank()

    fun initials(): String {
        val parts = name.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "UT"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }

    fun toSyncSettings(seeded: Boolean = true): SyncSettings = SyncSettings(
        folderUri = syncTreeUri,
        folderName = syncDisplayName,
        syncMode = syncMode,
        lastSyncTime = lastSyncTime,
        lastSyncSummary = lastSyncSummary,
        seededStarterVault = seeded,
        autoSyncEnabled = autoSyncEnabled,
        lockedVaultId = lockedVaultMarkerId
    )
}

data class VaultScanPreview(
    val treeUri: String,
    val suggestedName: String,
    val markdownCount: Int,
    val folderCount: Int,
    val cssSnippetFiles: List<String>,
    val enabledSnippetNames: Set<String>,
    val duplicateExistingVaultId: String? = null,
    val duplicateExistingVaultName: String? = null
)

sealed class VaultImportState {
    data object Idle : VaultImportState()
    data class Scanning(val folderName: String) : VaultImportState()
    data class ReadyToConfirm(val preview: VaultScanPreview) : VaultImportState()
    data class Importing(val statusLabel: String) : VaultImportState()
    data class Error(val message: String) : VaultImportState()
}

data class SnippetManifestEntry(
    val id: String,
    val name: String,
    val description: String,
    val fileName: String,
    val isEnabled: Boolean,
    val sortOrder: Int,
    val updatedAt: Long
)

/**
 * Persists EmberVault's multi-vault registry atomically as JSON in app-private storage.
 * Pure File constructor enables fast JVM unit tests without an Android Context.
 */
class VaultRegistryStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "vault_registry.json"))

    private val lock = Any()
    private val _profiles = MutableStateFlow<List<VaultProfile>>(emptyList())
    val profilesFlow: StateFlow<List<VaultProfile>> = _profiles.asStateFlow()

    private val _activeVaultId = MutableStateFlow(DEFAULT_VAULT_ID)
    val activeVaultIdFlow: StateFlow<String> = _activeVaultId.asStateFlow()

    val currentActiveVault: VaultProfile?
        get() = _profiles.value.firstOrNull { it.id == _activeVaultId.value }
            ?: _profiles.value.firstOrNull()

    /**
     * Loads the registry from disk or seamlessly registers the existing single-vault
     * workspace (including any previously bound SAF sync folder) as the initial vault.
     */
    fun loadOrMigrate(
        legacySyncSettings: SyncSettings,
        initialNoteCount: Int,
        initialSnippetCount: Int
    ): VaultProfile = synchronized(lock) {
        val loaded = readFromDisk()
        if (loaded != null && loaded.first.isNotEmpty()) {
            val profiles = loaded.first
            val activeId = profiles.firstOrNull { it.id == loaded.second }?.id
                ?: profiles.first().id
            _profiles.value = profiles
            _activeVaultId.value = activeId
            return@synchronized profiles.first { it.id == activeId }
        }

        val initialName = legacySyncSettings.folderName
            ?.takeIf { it.isNotBlank() }
            ?: "My Vault"
        val isLinked = legacySyncSettings.isVaultLocked
        val initialProfile = VaultProfile(
            id = DEFAULT_VAULT_ID,
            name = initialName,
            storageMode = if (isLinked) VaultStorageMode.LINKED_FOLDER else VaultStorageMode.PRIVATE,
            usesLegacyRoot = true,
            syncTreeUri = legacySyncSettings.folderUri,
            syncDisplayName = legacySyncSettings.folderName,
            syncMode = legacySyncSettings.syncMode,
            autoSyncEnabled = legacySyncSettings.autoSyncEnabled,
            lockedVaultMarkerId = legacySyncSettings.lockedVaultId,
            lastSyncTime = legacySyncSettings.lastSyncTime,
            lastSyncSummary = legacySyncSettings.lastSyncSummary,
            lastOpenedAt = System.currentTimeMillis(),
            noteCount = initialNoteCount,
            snippetCount = initialSnippetCount
        )
        _profiles.value = listOf(initialProfile)
        _activeVaultId.value = initialProfile.id
        writeToDisk(_profiles.value, _activeVaultId.value)
        initialProfile
    }

    fun addProfile(profile: VaultProfile, makeActive: Boolean = true): VaultProfile = synchronized(lock) {
        val updated = _profiles.value.filterNot { it.id == profile.id } + profile
        _profiles.value = updated
        if (makeActive) {
            _activeVaultId.value = profile.id
        }
        writeToDisk(updated, _activeVaultId.value)
        profile
    }

    fun updateProfile(vaultId: String, transform: (VaultProfile) -> VaultProfile): VaultProfile? =
        synchronized(lock) {
            var updatedTarget: VaultProfile? = null
            val updatedList = _profiles.value.map { item ->
                if (item.id == vaultId) {
                    transform(item).also { updatedTarget = it }
                } else {
                    item
                }
            }
            if (updatedTarget != null) {
                _profiles.value = updatedList
                writeToDisk(updatedList, _activeVaultId.value)
            }
            updatedTarget
        }

    fun setActiveVault(vaultId: String): VaultProfile? = synchronized(lock) {
        val target = _profiles.value.firstOrNull { it.id == vaultId } ?: return@synchronized null
        val now = System.currentTimeMillis()
        val updatedList = _profiles.value.map {
            if (it.id == vaultId) it.copy(lastOpenedAt = now) else it
        }
        _profiles.value = updatedList
        _activeVaultId.value = vaultId
        writeToDisk(updatedList, vaultId)
        updatedList.first { it.id == vaultId }
    }

    /**
     * Removes [vaultId] from the registry. Returns the newly active vault if another exists,
     * or null when the last vault was removed.
     */
    fun removeProfile(vaultId: String): VaultProfile? = synchronized(lock) {
        val remaining = _profiles.value.filterNot { it.id == vaultId }
        _profiles.value = remaining
        val nextActive = if (_activeVaultId.value == vaultId) {
            remaining.maxByOrNull { it.lastOpenedAt }
        } else {
            remaining.firstOrNull { it.id == _activeVaultId.value } ?: remaining.firstOrNull()
        }
        _activeVaultId.value = nextActive?.id ?: ""
        writeToDisk(remaining, _activeVaultId.value)
        nextActive
    }

    fun findByTreeUri(treeUri: String): VaultProfile? = synchronized(lock) {
        _profiles.value.firstOrNull { it.syncTreeUri == treeUri }
    }

    fun generateVaultId(): String = "v_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    private fun readFromDisk(): Pair<List<VaultProfile>, String>? {
        if (!storageFile.exists()) return null
        return runCatching {
            val root = JSONObject(storageFile.readText(Charsets.UTF_8))
            val activeId = root.optString("activeVaultId", DEFAULT_VAULT_ID)
            val arr = root.optJSONArray("vaults") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val modeRaw = obj.optString("storageMode", VaultStorageMode.PRIVATE.name)
                    val mode = runCatching { VaultStorageMode.valueOf(modeRaw) }
                        .getOrDefault(VaultStorageMode.PRIVATE)
                    val syncModeRaw = obj.optString("syncMode", SyncMode.MERGE_NEWEST.name)
                    val syncMode = runCatching { SyncMode.valueOf(syncModeRaw) }
                        .getOrDefault(SyncMode.MERGE_NEWEST)
                    val treeUri = obj.optString("syncTreeUri").takeIf { it.isNotBlank() }
                    add(
                        VaultProfile(
                            id = id,
                            name = obj.optString("name", "Untitled Vault"),
                            storageMode = mode,
                            usesLegacyRoot = obj.optBoolean("usesLegacyRoot", false),
                            syncTreeUri = treeUri,
                            syncDisplayName = obj.optString("syncDisplayName").takeIf { it.isNotBlank() },
                            syncMode = syncMode,
                            autoSyncEnabled = obj.optBoolean("autoSyncEnabled", true),
                            lockedVaultMarkerId = obj.optString("lockedVaultMarkerId").takeIf { it.isNotBlank() },
                            lastSyncTime = obj.optLong("lastSyncTime", 0L),
                            lastSyncSummary = obj.optString("lastSyncSummary", "Not synced yet"),
                            lastOpenedAt = obj.optLong("lastOpenedAt", System.currentTimeMillis()),
                            noteCount = obj.optInt("noteCount", 0),
                            snippetCount = obj.optInt("snippetCount", 0)
                        )
                    )
                }
            }
            list to activeId
        }.getOrNull()
    }

    private fun writeToDisk(profiles: List<VaultProfile>, activeId: String) {
        storageFile.parentFile?.mkdirs()
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("storageMode", p.storageMode.name)
                    put("usesLegacyRoot", p.usesLegacyRoot)
                    put("syncTreeUri", p.syncTreeUri ?: "")
                    put("syncDisplayName", p.syncDisplayName ?: "")
                    put("syncMode", p.syncMode.name)
                    put("autoSyncEnabled", p.autoSyncEnabled)
                    put("lockedVaultMarkerId", p.lockedVaultMarkerId ?: "")
                    put("lastSyncTime", p.lastSyncTime)
                    put("lastSyncSummary", p.lastSyncSummary)
                    put("lastOpenedAt", p.lastOpenedAt)
                    put("noteCount", p.noteCount)
                    put("snippetCount", p.snippetCount)
                }
            )
        }
        val root = JSONObject().apply {
            put("activeVaultId", activeId)
            put("vaults", arr)
        }
        val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(storageFile)) {
            storageFile.writeText(root.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        const val DEFAULT_VAULT_ID = "default"
    }
}
