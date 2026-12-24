package com.example.data.storage

import com.example.data.local.NoteEntity
import com.example.data.parser.MarkdownParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

data class TrashEntry(
    val id: String,
    val trashFileName: String,
    val originalRelativePath: String,
    val originalTitle: String,
    val folderPath: String,
    val excerpt: String,
    val wordCount: Int,
    val deletedAt: Long
) {
    fun daysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val elapsedMs = (nowMillis - deletedAt).coerceAtLeast(0L)
        val elapsedDays = TimeUnit.MILLISECONDS.toDays(elapsedMs).toInt()
        return (TrashManager.RETENTION_DAYS - elapsedDays).coerceAtLeast(0)
    }
}

class TrashManager(private val fileManager: VaultFileManager) {

    private val trashRoot: File
        get() = File(fileManager.vaultRoot, ".trash").apply { mkdirs() }

    private val indexFile: File
        get() = File(trashRoot, "index.json")

    suspend fun listTrash(): List<TrashEntry> = withContext(Dispatchers.IO) {
        readIndex()
            .filter { File(trashRoot, it.trashFileName).exists() }
            .sortedByDescending { it.deletedAt }
    }

    suspend fun moveToTrash(note: NoteEntity, content: String, deletedAt: Long = System.currentTimeMillis()): TrashEntry =
        withContext(Dispatchers.IO) {
            val id = UUID.randomUUID().toString()
            val safeName = MarkdownParser.sanitizeFileName(note.title)
            val trashFileName = "${safeName}_${id.take(8)}.md"
            val targetFile = File(trashRoot, trashFileName)
            targetFile.writeText(content, Charsets.UTF_8)

            // Remove the live file only after the backup copy in .trash/ is safely written
            fileManager.deleteNote(note.relativePath)

            val entry = TrashEntry(
                id = id,
                trashFileName = trashFileName,
                originalRelativePath = note.relativePath,
                originalTitle = note.title,
                folderPath = note.folderPath,
                excerpt = note.excerpt,
                wordCount = note.wordCount,
                deletedAt = deletedAt
            )
            val updated = readIndex().filterNot { it.id == id } + entry
            writeIndex(updated)
            entry
        }

    /**
     * Restores a trashed note back to its original folder path.
     * Appends a numeric suffix if a newer note already occupies that path.
     * Returns (finalRelativePath, content) or null if the trashed file is missing.
     */
    suspend fun restore(entry: TrashEntry): Pair<String, String>? = withContext(Dispatchers.IO) {
        val trashedFile = File(trashRoot, entry.trashFileName)
        if (!trashedFile.exists()) {
            writeIndex(readIndex().filterNot { it.id == entry.id })
            return@withContext null
        }

        val content = runCatching { trashedFile.readText(Charsets.UTF_8) }.getOrNull() ?: return@withContext null
        val cleanFolder = fileManager.normalizeRelativePath(entry.folderPath)
        val baseTitle = MarkdownParser.sanitizeFileName(entry.originalTitle)
        var finalTitle = baseTitle
        var counter = 2
        var targetRel = buildRelativePath(cleanFolder, finalTitle)
        while (fileManager.exists(targetRel)) {
            finalTitle = "$baseTitle $counter"
            targetRel = buildRelativePath(cleanFolder, finalTitle)
            counter++
        }

        fileManager.writeNote(targetRel, content)
        trashedFile.delete()
        writeIndex(readIndex().filterNot { it.id == entry.id })
        targetRel to content
    }

    suspend fun deleteForever(entry: TrashEntry): Boolean = withContext(Dispatchers.IO) {
        val trashedFile = File(trashRoot, entry.trashFileName)
        val deleted = if (trashedFile.exists()) trashedFile.delete() else true
        writeIndex(readIndex().filterNot { it.id == entry.id })
        deleted
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val entries = readIndex()
        var count = 0
        entries.forEach { entry ->
            val file = File(trashRoot, entry.trashFileName)
            if (file.exists()) {
                file.delete()
                count++
            }
        }
        // Clean up any stray files inside .trash except index.json
        trashRoot.listFiles()?.forEach { f ->
            if (f.isFile && f.name != "index.json") {
                f.delete()
            }
        }
        writeIndex(emptyList())
        count
    }

    /**
     * Permanently removes entries older than [RETENTION_DAYS] days.
     * Returns the count of purged notes.
     */
    suspend fun purgeExpired(nowMillis: Long = System.currentTimeMillis()): Int = withContext(Dispatchers.IO) {
        val cutoff = nowMillis - TimeUnit.DAYS.toMillis(RETENTION_DAYS.toLong())
        val current = readIndex()
        val (expired, kept) = current.partition { it.deletedAt <= cutoff }
        if (expired.isEmpty()) return@withContext 0
        expired.forEach { entry ->
            File(trashRoot, entry.trashFileName).delete()
        }
        writeIndex(kept.filter { File(trashRoot, it.trashFileName).exists() })
        expired.size
    }

    private fun readIndex(): List<TrashEntry> {
        val file = indexFile
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val trashFileName = obj.optString("trashFileName").takeIf { it.isNotBlank() } ?: continue
                    add(
                        TrashEntry(
                            id = id,
                            trashFileName = trashFileName,
                            originalRelativePath = obj.optString("originalRelativePath"),
                            originalTitle = obj.optString("originalTitle", "Untitled Note"),
                            folderPath = obj.optString("folderPath"),
                            excerpt = obj.optString("excerpt"),
                            wordCount = obj.optInt("wordCount", 0),
                            deletedAt = obj.optLong("deletedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(entries: List<TrashEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("trashFileName", entry.trashFileName)
                    put("originalRelativePath", entry.originalRelativePath)
                    put("originalTitle", entry.originalTitle)
                    put("folderPath", entry.folderPath)
                    put("excerpt", entry.excerpt)
                    put("wordCount", entry.wordCount)
                    put("deletedAt", entry.deletedAt)
                }
            )
        }
        indexFile.writeText(array.toString(), Charsets.UTF_8)
    }

    private fun buildRelativePath(folderPath: String, title: String): String {
        return if (folderPath.isEmpty()) "$title.md" else "$folderPath/$title.md"
    }

    companion object {
        const val RETENTION_DAYS = 30
    }
}
