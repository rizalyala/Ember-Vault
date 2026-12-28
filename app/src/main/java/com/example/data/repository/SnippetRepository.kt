package com.example.data.repository

import com.example.data.local.CssSnippetEntity
import com.example.data.local.VaultDao
import com.example.data.parser.MarkdownParser
import com.example.data.storage.SnippetManifestEntry
import com.example.data.storage.StarterContent
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class SnippetRepository(
    private val dao: VaultDao,
    private val fileManager: VaultFileManager
) {
    val allSnippets: Flow<List<CssSnippetEntity>> = dao.observeAllSnippets()
    val enabledSnippets: Flow<List<CssSnippetEntity>> = dao.observeEnabledSnippets()

    suspend fun ensureStarterSnippetsIfEmpty() = withContext(Dispatchers.IO) {
        if (dao.countSnippets() == 0) {
            StarterContent.snippets.forEach { starter ->
                fileManager.writeSnippet(starter.fileName, starter.cssContent)
                dao.upsertSnippet(
                    CssSnippetEntity(
                        id = starter.id,
                        name = starter.name,
                        description = starter.description,
                        fileName = starter.fileName,
                        cssContent = starter.cssContent,
                        isEnabled = starter.isEnabled,
                        sortOrder = starter.sortOrder,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            persistManifest()
        } else if (fileManager.readSnippetManifest() == null) {
            // Seed manifest for the migrated default vault so switching away and back keeps toggles
            persistManifest()
        }
    }

    suspend fun reloadFromActiveVault(): Int = withContext(Dispatchers.IO) {
        dao.clearAllSnippets()
        val manifest = fileManager.readSnippetManifest()
        val loadedCount = if (manifest != null) {
            var count = 0
            manifest.sortedBy { it.sortOrder }.forEachIndexed { idx, entry ->
                val css = fileManager.readSnippet(entry.fileName)
                if (css.isNotBlank() || fileManager.listSnippetFiles().any { it.name == entry.fileName }) {
                    dao.upsertSnippet(
                        CssSnippetEntity(
                            id = entry.id,
                            name = entry.name,
                            description = entry.description,
                            fileName = entry.fileName,
                            cssContent = css,
                            isEnabled = entry.isEnabled,
                            sortOrder = idx,
                            updatedAt = entry.updatedAt
                        )
                    )
                    count++
                }
            }
            count
        } else {
            val cssFiles = fileManager.listSnippetFiles()
            cssFiles.forEachIndexed { idx, file ->
                val css = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                val displayName = file.nameWithoutExtension
                    .replace(Regex("""[-_]+"""), " ")
                    .trim()
                    .replaceFirstChar { it.uppercase() }
                    .ifBlank { file.nameWithoutExtension }
                dao.upsertSnippet(
                    CssSnippetEntity(
                        id = "snip_${file.nameWithoutExtension}_${idx}",
                        name = displayName,
                        description = "Imported CSS snippet",
                        fileName = file.name,
                        cssContent = css,
                        isEnabled = false,
                        sortOrder = idx,
                        updatedAt = file.lastModified()
                    )
                )
            }
            if (cssFiles.isNotEmpty()) persistManifest()
            cssFiles.size
        }
        loadedCount
    }

    suspend fun persistManifest() = withContext(Dispatchers.IO) {
        val entries = dao.getAllSnippets().map { s ->
            SnippetManifestEntry(
                id = s.id,
                name = s.name,
                description = s.description,
                fileName = s.fileName,
                isEnabled = s.isEnabled,
                sortOrder = s.sortOrder,
                updatedAt = s.updatedAt
            )
        }
        fileManager.writeSnippetManifest(entries)
    }

    suspend fun createSnippet(name: String, description: String, cssContent: String): CssSnippetEntity =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim().ifBlank { "Custom Snippet" }
            val existingSnippets = dao.getAllSnippets()
            val baseSlug = MarkdownParser.sanitizeFileName(cleanName)
                .lowercase()
                .replace(" ", "-")
            val existingFiles = existingSnippets.map { it.fileName.lowercase() }.toSet()
            var fileName = "$baseSlug.css"
            var counter = 2
            while (existingFiles.contains(fileName.lowercase())) {
                fileName = "$baseSlug-$counter.css"
                counter++
            }
            val nextOrder = (existingSnippets.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val entity = CssSnippetEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                description = description.trim().ifBlank { "Custom preview stylesheet" },
                fileName = fileName,
                cssContent = cssContent,
                isEnabled = true,
                sortOrder = nextOrder,
                updatedAt = System.currentTimeMillis()
            )
            fileManager.writeSnippet(entity.fileName, entity.cssContent)
            dao.upsertSnippet(entity)
            persistManifest()
            entity
        }

    suspend fun saveSnippet(snippet: CssSnippetEntity): CssSnippetEntity = withContext(Dispatchers.IO) {
        val updated = snippet.copy(updatedAt = System.currentTimeMillis())
        fileManager.writeSnippet(updated.fileName, updated.cssContent)
        dao.upsertSnippet(updated)
        persistManifest()
        updated
    }

    suspend fun toggleSnippet(snippetId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.setSnippetEnabled(snippetId, enabled, System.currentTimeMillis())
        persistManifest()
    }

    suspend fun deleteSnippet(snippet: CssSnippetEntity) = withContext(Dispatchers.IO) {
        fileManager.deleteSnippet(snippet.fileName)
        dao.deleteSnippetById(snippet.id)
        persistManifest()
    }

    suspend fun duplicateSnippet(snippet: CssSnippetEntity): CssSnippetEntity =
        createSnippet(
            name = "${snippet.name} Copy",
            description = snippet.description,
            cssContent = snippet.cssContent
        )

    suspend fun moveSnippet(snippet: CssSnippetEntity, moveUp: Boolean) = withContext(Dispatchers.IO) {
        val ordered = dao.getAllSnippets().toMutableList()
        val index = ordered.indexOfFirst { it.id == snippet.id }
        if (index < 0) return@withContext
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in ordered.indices) return@withContext

        val swapped = ordered[targetIndex]
        ordered[targetIndex] = ordered[index]
        ordered[index] = swapped

        ordered.forEachIndexed { idx, item ->
            if (item.sortOrder != idx) {
                dao.updateSnippet(item.copy(sortOrder = idx))
            }
        }
        persistManifest()
    }
}
