package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.data.parser.MarkdownParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VaultImportResult(
    val notesImported: Int,
    val foldersCreated: Int,
    val snippetsImported: Int,
    val errors: Int
)

data class SyncReport(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val updatedLocal: Int = 0,
    val updatedRemote: Int = 0,
    val deletedRemote: Int = 0,
    val unchanged: Int = 0,
    val conflicts: Int = 0,
    val errors: Int = 0,
    val details: List<String> = emptyList()
) {
    fun summaryLine(): String {
        val parts = mutableListOf<String>()
        if (pushed + updatedRemote > 0) parts.add("${pushed + updatedRemote} pushed")
        if (pulled + updatedLocal > 0) parts.add("${pulled + updatedLocal} pulled")
        if (deletedRemote > 0) parts.add("$deletedRemote deleted")
        if (conflicts > 0) parts.add("$conflicts conflict(s) saved")
        if (unchanged > 0) parts.add("$unchanged unchanged")
        if (errors > 0) parts.add("$errors errors")
        return if (parts.isEmpty()) "Vault already up to date" else parts.joinToString(" · ")
    }
}

private data class RemoteDocEntry(
    val docId: String,
    val uri: Uri,
    val relativePath: String,
    val lastModified: Long,
    val mimeType: String
)

class SafSyncManager(
    private val context: Context,
    private val fileManager: VaultFileManager
) {
    private val resolver = context.contentResolver
    private val legacyPendingDeletesFile: File
        get() = File(context.filesDir, "sync_pending_deletes.json")

    private val pendingDeletesFile: File
        get() = File(fileManager.vaultRoot, ".ember_pending_deletes.json")

    @Synchronized
    fun readPendingRemoteDeletes(): Set<String> {
        val file = pendingDeletesFile
        val source = when {
            file.exists() -> file
            fileManager.activeVaultId == VaultRegistryStore.DEFAULT_VAULT_ID && legacyPendingDeletesFile.exists() -> legacyPendingDeletesFile
            else -> return emptySet()
        }
        val parsed = runCatching {
            val array = JSONArray(source.readText(Charsets.UTF_8))
            buildSet {
                for (i in 0 until array.length()) {
                    val path = fileManager.normalizeRelativePath(array.optString(i))
                    if (path.isNotEmpty()) add(path)
                }
            }
        }.getOrDefault(emptySet())
        if (source == legacyPendingDeletesFile && parsed.isNotEmpty()) {
            writePendingRemoteDeletes(parsed)
            runCatching { legacyPendingDeletesFile.delete() }
        }
        return parsed
    }

    @Synchronized
    fun queueRemoteDeletes(relativePaths: Collection<String>) {
        if (relativePaths.isEmpty()) return
        val updated = readPendingRemoteDeletes().toMutableSet()
        relativePaths.forEach { raw ->
            val clean = fileManager.normalizeRelativePath(raw)
            if (clean.isNotEmpty()) updated.add(clean)
        }
        writePendingRemoteDeletes(updated)
    }

    @Synchronized
    fun clearRemoteDeletes(relativePaths: Collection<String>) {
        if (relativePaths.isEmpty()) return
        val updated = readPendingRemoteDeletes().toMutableSet()
        var changed = false
        relativePaths.forEach { raw ->
            val clean = fileManager.normalizeRelativePath(raw)
            if (updated.remove(clean)) changed = true
        }
        if (changed) writePendingRemoteDeletes(updated)
    }

    @Synchronized
    fun clearAllRemoteDeletes() {
        if (pendingDeletesFile.exists()) {
            pendingDeletesFile.delete()
        }
        if (fileManager.activeVaultId == VaultRegistryStore.DEFAULT_VAULT_ID && legacyPendingDeletesFile.exists()) {
            legacyPendingDeletesFile.delete()
        }
    }

    private fun writePendingRemoteDeletes(paths: Set<String>) {
        val file = pendingDeletesFile
        if (paths.isEmpty()) {
            if (file.exists()) file.delete()
            return
        }
        file.parentFile?.mkdirs()
        val array = JSONArray()
        paths.sorted().forEach { array.put(it) }
        file.writeText(array.toString(), Charsets.UTF_8)
    }

    fun persistTreePermission(uri: Uri): String {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { resolver.takePersistableUriPermission(uri, flags) }
        return resolveFolderDisplayName(uri)
    }

    fun resolveFolderDisplayName(treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            resolver.query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
            ?: "Synced Folder"
    }

    fun releaseTreePermission(treeUriString: String?) {
        if (treeUriString.isNullOrBlank()) return
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { resolver.releasePersistableUriPermission(Uri.parse(treeUriString), flags) }
    }

    /**
     * Reads or creates a lightweight `.embervault_id` marker inside the root of a synced folder.
     * Non-fatal if the storage provider denies dot-files.
     */
    suspend fun readOrWriteVaultMarker(treeUri: Uri, preferredVaultId: String): String =
        withContext(Dispatchers.IO) {
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: return@withContext preferredVaultId
            val markerName = ".embervault_id"
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )
            val existingDocId = runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        if (cursor.getString(1) == markerName) {
                            return@use cursor.getString(0)
                        }
                    }
                    null
                }
            }.getOrNull()

            if (existingDocId != null) {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingDocId)
                val existingId = runCatching { readRemoteText(docUri).trim() }.getOrNull()
                if (!existingId.isNullOrBlank()) return@withContext existingId
            }

            runCatching {
                val createdUri = DocumentsContract.createDocument(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId),
                    "text/plain",
                    markerName
                )
                if (createdUri != null) {
                    writeRemoteText(createdUri, preferredVaultId)
                }
            }
            preferredVaultId
        }

    suspend fun syncWithFolder(
        treeUriString: String,
        mode: SyncMode,
        lastSyncTime: Long = 0L,
        onBeforeOverwriteLocal: (suspend (relativePath: String, existingContent: String) -> Unit)? = null
    ): SyncReport = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(treeUriString)
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrElse {
                return@withContext SyncReport(errors = 1, details = listOf("Invalid folder permission URI."))
            }

        var pushed = 0
        var pulled = 0
        var updatedLocal = 0
        var updatedRemote = 0
        var deletedRemote = 0
        var unchanged = 0
        var conflicts = 0
        var errors = 0
        val details = mutableListOf<String>()
        val conflictStamp = SimpleDateFormat("yyyy-MM-dd HHmmss", Locale.US).format(Date())

        val pendingDeletes = readPendingRemoteDeletes().toMutableSet()
        var pendingDeletesChanged = false

        val localMap = fileManager.listAllMarkdownFiles().associateBy { it.relativePath }
        val remoteDocs = mutableMapOf<String, RemoteDocEntry>()
        val remoteFolders = mutableMapOf<String, String>() // relativePath -> docId
        remoteFolders[""] = rootDocId

        walkRemoteTree(treeUri, rootDocId, "", remoteDocs, remoteFolders)

        // Drop tombstones for notes that exist locally again (recreated or restored)
        val staleCleared = pendingDeletes.filter { path -> localMap.containsKey(path) }
        if (staleCleared.isNotEmpty()) {
            pendingDeletes.removeAll(staleCleared.toSet())
            pendingDeletesChanged = true
        }

        val allPaths = (localMap.keys + remoteDocs.keys).sorted()
        for (relPath in allPaths) {
            val local = localMap[relPath]
            val remote = remoteDocs[relPath]

            runCatching {
                when {
                    local != null && remote == null -> {
                        if (mode == SyncMode.PUSH_ONLY || mode == SyncMode.MERGE_NEWEST) {
                            val parentDocId = ensureRemoteFolders(treeUri, relPath.substringBeforeLast('/', ""), remoteFolders)
                            val fileName = relPath.substringAfterLast('/')
                            val createdUri = DocumentsContract.createDocument(
                                resolver,
                                DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId),
                                "text/markdown",
                                fileName
                            ) ?: error("Could not create $fileName")
                            writeRemoteText(createdUri, local.content)
                            pushed++
                            details.add("↑ Pushed $relPath")
                        }
                    }

                    local == null && remote != null -> {
                        if (pendingDeletes.contains(relPath)) {
                            if (mode == SyncMode.PUSH_ONLY || mode == SyncMode.MERGE_NEWEST) {
                                val deleted = runCatching {
                                    DocumentsContract.deleteDocument(resolver, remote.uri)
                                }.getOrDefault(false)
                                if (deleted) {
                                    pendingDeletes.remove(relPath)
                                    pendingDeletesChanged = true
                                    deletedRemote++
                                    details.add("✕ Deleted remote $relPath")
                                } else {
                                    errors++
                                    details.add("! Could not delete remote $relPath")
                                }
                            }
                            // In PULL_ONLY, skip pulling back a locally trashed note
                        } else if (mode == SyncMode.PULL_ONLY || mode == SyncMode.MERGE_NEWEST) {
                            val remoteContent = readRemoteText(remote.uri)
                            fileManager.writeNote(relPath, remoteContent, remote.lastModified)
                            pulled++
                            details.add("↓ Pulled $relPath")
                        }
                    }

                    local != null && remote != null -> {
                        val remoteContent = readRemoteText(remote.uri)
                        val localHash = MarkdownParser.sha256(local.content)
                        val remoteHash = MarkdownParser.sha256(remoteContent)
                        if (localHash == remoteHash) {
                            unchanged++
                        } else {
                            when (mode) {
                                SyncMode.PUSH_ONLY -> {
                                    writeRemoteText(remote.uri, local.content)
                                    updatedRemote++
                                    details.add("↑ Updated remote $relPath")
                                }
                                SyncMode.PULL_ONLY -> {
                                    onBeforeOverwriteLocal?.invoke(relPath, local.content)
                                    fileManager.writeNote(relPath, remoteContent, remote.lastModified)
                                    updatedLocal++
                                    details.add("↓ Updated local $relPath")
                                }
                                SyncMode.MERGE_NEWEST -> {
                                    val bothModifiedAfterSync = lastSyncTime > 0L &&
                                        local.lastModified > lastSyncTime + 2000L &&
                                        remote.lastModified > lastSyncTime + 2000L
                                    if (bothModifiedAfterSync) {
                                        // Preserve BOTH versions safely without overwriting any prior conflict copy
                                        val basePath = relPath.removeSuffix(".md")
                                        var candidate = "$basePath (conflict $conflictStamp).md"
                                        var counter = 2
                                        while (localMap.containsKey(candidate)) {
                                            candidate = "$basePath (conflict $conflictStamp #$counter).md"
                                            counter++
                                        }
                                        fileManager.writeNote(candidate, remoteContent, remote.lastModified)
                                        conflicts++
                                        details.add("⚠ Conflict saved: $candidate")
                                    } else if (local.lastModified >= remote.lastModified) {
                                        writeRemoteText(remote.uri, local.content)
                                        updatedRemote++
                                        details.add("↑ Newer local → $relPath")
                                    } else {
                                        onBeforeOverwriteLocal?.invoke(relPath, local.content)
                                        fileManager.writeNote(relPath, remoteContent, remote.lastModified)
                                        updatedLocal++
                                        details.add("↓ Newer remote → $relPath")
                                    }
                                }
                            }
                        }
                    }
                }
            }.onFailure { err ->
                errors++
                details.add("! Error on $relPath: ${err.localizedMessage ?: "I/O failure"}")
            }
        }

        if (pendingDeletesChanged) {
            writePendingRemoteDeletes(pendingDeletes)
        }

        SyncReport(
            pushed = pushed,
            pulled = pulled,
            updatedLocal = updatedLocal,
            updatedRemote = updatedRemote,
            deletedRemote = deletedRemote,
            unchanged = unchanged,
            conflicts = conflicts,
            errors = errors,
            details = details.take(40)
        )
    }

    suspend fun importSingleMarkdown(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = "Imported Note.md"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    displayName = cursor.getString(0) ?: displayName
                }
            }
            val text = readRemoteText(uri)
            val safeName = MarkdownParser.sanitizeFileName(displayName.removeSuffix(".md"))
            safeName to text
        }.getOrNull()
    }

    suspend fun exportSingleMarkdown(uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            writeRemoteText(uri, content)
            true
        }.getOrDefault(false)
    }

    /**
     * Scans a user-selected SAF folder (such as an existing Obsidian vault) without modifying it.
     * Collects markdown notes, folders, CSS files under `.obsidian/snippets/`, and
     * `.obsidian/appearance.json` enabled snippet names.
     */
    suspend fun scanObsidianVault(treeUri: Uri): VaultScanPreview = withContext(Dispatchers.IO) {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val displayName = resolveFolderDisplayName(treeUri)
        val remoteDocs = mutableMapOf<String, RemoteDocEntry>()
        val remoteFolders = mutableMapOf<String, String>()
        remoteFolders[""] = rootDocId
        walkRemoteTree(treeUri, rootDocId, "", remoteDocs, remoteFolders)

        val snippetEntries = listObsidianSnippetDocs(treeUri, rootDocId)
        val enabledNames = readObsidianEnabledSnippets(treeUri, rootDocId)

        VaultScanPreview(
            treeUri = treeUri.toString(),
            suggestedName = displayName.ifBlank { "Imported Vault" },
            markdownCount = remoteDocs.size,
            folderCount = remoteFolders.keys.count { it.isNotEmpty() },
            cssSnippetFiles = snippetEntries.map { it.first }.sorted(),
            enabledSnippetNames = enabledNames
        )
    }

    /**
     * Copies notes, folders, and CSS files under `.obsidian/snippets/` from a SAF folder into
     * [targetProfile]. Preserves original `.md` modification times and respects
     * `.obsidian/appearance.json` toggles.
     */
    suspend fun importObsidianVaultToProfile(
        treeUri: Uri,
        targetProfile: VaultProfile,
        preview: VaultScanPreview,
        onProgress: (String) -> Unit = {}
    ): VaultImportResult = withContext(Dispatchers.IO) {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val remoteDocs = mutableMapOf<String, RemoteDocEntry>()
        val remoteFolders = mutableMapOf<String, String>()
        remoteFolders[""] = rootDocId

        onProgress("Reading vault folders…")
        walkRemoteTree(treeUri, rootDocId, "", remoteDocs, remoteFolders)

        fileManager.ensureVaultDirectories(targetProfile)

        var foldersCreated = 0
        var notesImported = 0
        var snippetsImported = 0
        var errors = 0

        remoteFolders.keys.filter { it.isNotEmpty() }.sorted().forEach { relFolder ->
            if (fileManager.ensureFolderFor(targetProfile, relFolder)) {
                foldersCreated++
            }
        }

        val sortedDocs = remoteDocs.values.sortedBy { it.relativePath.lowercase() }
        sortedDocs.forEachIndexed { index, doc ->
            if (index == 0 || (index + 1) % 10 == 0 || index == sortedDocs.lastIndex) {
                onProgress("Importing note ${index + 1} of ${sortedDocs.size}…")
            }
            runCatching {
                val content = readRemoteText(doc.uri)
                fileManager.writeNoteFor(targetProfile, doc.relativePath, content, doc.lastModified)
                notesImported++
            }.onFailure {
                errors++
            }
        }

        val snippetDocs = listObsidianSnippetDocs(treeUri, rootDocId)
        if (snippetDocs.isNotEmpty()) {
            onProgress("Importing CSS snippets…")
            val enabledSet = preview.enabledSnippetNames.map { it.lowercase() }.toSet()
            val manifestEntries = mutableListOf<SnippetManifestEntry>()
            snippetDocs.sortedBy { it.first.lowercase() }.forEachIndexed { idx, (fileName, docUri) ->
                runCatching {
                    val css = readRemoteText(docUri)
                    fileManager.writeSnippetFor(targetProfile, fileName, css)
                    val stem = fileName.removeSuffix(".css").removeSuffix(".CSS")
                    val displayName = stem
                        .replace(Regex("""[-_]+"""), " ")
                        .trim()
                        .replaceFirstChar { it.uppercase() }
                        .ifBlank { stem }
                    val isEnabled = enabledSet.contains(stem.lowercase()) ||
                        enabledSet.contains(fileName.lowercase())
                    manifestEntries.add(
                        SnippetManifestEntry(
                            id = "obs_${stem}_${idx}",
                            name = displayName,
                            description = "Imported from .obsidian/snippets",
                            fileName = fileName,
                            isEnabled = isEnabled,
                            sortOrder = idx,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    snippetsImported++
                }.onFailure {
                    errors++
                }
            }
            if (manifestEntries.isNotEmpty()) {
                fileManager.writeSnippetManifest(manifestEntries, targetProfile)
            }
        }

        VaultImportResult(
            notesImported = notesImported,
            foldersCreated = foldersCreated,
            snippetsImported = snippetsImported,
            errors = errors
        )
    }

    private fun findChildDoc(treeUri: Uri, parentDocId: String, targetName: String): Pair<String, String>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    if (name == targetName) {
                        val id = cursor.getString(0) ?: return@use null
                        val mime = cursor.getString(2).orEmpty()
                        return@use id to mime
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun listObsidianSnippetDocs(treeUri: Uri, rootDocId: String): List<Pair<String, Uri>> {
        val obsidianDir = findChildDoc(treeUri, rootDocId, ".obsidian") ?: return emptyList()
        if (obsidianDir.second != DocumentsContract.Document.MIME_TYPE_DIR) return emptyList()
        val snippetsDir = findChildDoc(treeUri, obsidianDir.first, "snippets") ?: return emptyList()
        if (snippetsDir.second != DocumentsContract.Document.MIME_TYPE_DIR) return emptyList()

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, snippetsDir.first)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: continue
                        val mime = cursor.getString(2).orEmpty()
                        if (mime != DocumentsContract.Document.MIME_TYPE_DIR && name.endsWith(".css", ignoreCase = true)) {
                            add(name to DocumentsContract.buildDocumentUriUsingTree(treeUri, id))
                        }
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun readObsidianEnabledSnippets(treeUri: Uri, rootDocId: String): Set<String> {
        val obsidianDir = findChildDoc(treeUri, rootDocId, ".obsidian") ?: return emptySet()
        if (obsidianDir.second != DocumentsContract.Document.MIME_TYPE_DIR) return emptySet()
        val appearanceFile = findChildDoc(treeUri, obsidianDir.first, "appearance.json") ?: return emptySet()
        val appearanceUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, appearanceFile.first)
        return runCatching {
            val raw = readRemoteText(appearanceUri)
            val json = JSONObject(raw)
            val arr = json.optJSONArray("enabledCssSnippets") ?: return@runCatching emptySet()
            buildSet {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun walkRemoteTree(
        treeUri: Uri,
        parentDocId: String,
        parentRelative: String,
        docsOut: MutableMap<String, RemoteDocEntry>,
        foldersOut: MutableMap<String, String>
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    if (name.startsWith(".")) continue
                    val mime = cursor.getString(2).orEmpty()
                    val modified = cursor.getLong(3)
                    val rel = if (parentRelative.isEmpty()) name else "$parentRelative/$name"

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        foldersOut[rel] = docId
                        walkRemoteTree(treeUri, docId, rel, docsOut, foldersOut)
                    } else if (name.endsWith(".md", ignoreCase = true) || mime == "text/markdown") {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        docsOut[rel] = RemoteDocEntry(
                            docId = docId,
                            uri = docUri,
                            relativePath = rel,
                            lastModified = modified,
                            mimeType = mime
                        )
                    }
                }
            }
        }
    }

    private fun ensureRemoteFolders(
        treeUri: Uri,
        folderPath: String,
        foldersMap: MutableMap<String, String>
    ): String {
        val clean = fileManager.normalizeRelativePath(folderPath)
        if (clean.isEmpty()) return foldersMap[""] ?: error("Root folder missing")
        foldersMap[clean]?.let { return it }

        var currentPath = ""
        var parentDocId = foldersMap[""] ?: error("Root folder missing")
        for (segment in clean.split('/')) {
            currentPath = if (currentPath.isEmpty()) segment else "$currentPath/$segment"
            val existing = foldersMap[currentPath]
            if (existing != null) {
                parentDocId = existing
            } else {
                val created = DocumentsContract.createDocument(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId),
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    segment
                ) ?: error("Unable to create folder $segment")
                val newDocId = DocumentsContract.getDocumentId(created)
                foldersMap[currentPath] = newDocId
                parentDocId = newDocId
            }
        }
        return parentDocId
    }

    private fun readRemoteText(uri: Uri): String {
        return resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
    }

    private fun writeRemoteText(uri: Uri, content: String) {
        resolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
            writer.write(content)
        } ?: error("Cannot open output stream for $uri")
    }
}
