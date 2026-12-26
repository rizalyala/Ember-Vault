package com.example.data.storage

import com.example.data.parser.MarkdownParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class SnapshotReason(val label: String) {
    AUTO("Auto"),
    MANUAL("Manual"),
    PRE_SYNC("Pre-Sync"),
    PRE_ROLLBACK("Pre-Rollback"),
    PRE_COPILOT("Pre-Assistant")
}

data class SnapshotEntry(
    val id: String,
    val noteId: String,
    val snapshotFileName: String,
    val reason: SnapshotReason,
    val contentHash: String,
    val wordCount: Int,
    val createdAt: Long
)

class HistoryManager(private val fileManager: VaultFileManager) {

    private val historyRoot: File
        get() = File(fileManager.vaultRoot, ".history").apply { mkdirs() }

    private fun noteDir(noteId: String): File {
        val cleanId = noteId.replace(Regex("""[^A-Za-z0-9_-]"""), "_")
        return File(historyRoot, cleanId).apply { mkdirs() }
    }

    private fun indexFile(noteId: String): File = File(noteDir(noteId), "index.json")

    suspend fun listSnapshots(noteId: String): List<SnapshotEntry> = withContext(Dispatchers.IO) {
        val dir = noteDir(noteId)
        readIndex(noteId)
            .filter { File(dir, it.snapshotFileName).exists() }
            .sortedByDescending { it.createdAt }
    }

    suspend fun readSnapshotContent(noteId: String, entry: SnapshotEntry): String? =
        withContext(Dispatchers.IO) {
            val file = File(noteDir(noteId), entry.snapshotFileName)
            if (!file.exists()) null
            else runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        }

    /**
     * Records a local point-in-time snapshot of [content] for [noteId].
     * Deduplicates consecutive identical hashes, and throttles AUTO checkpoints unless
     * [AUTO_CHECKPOINT_INTERVAL_MS] has passed or the length delta >= [SIGNIFICANT_DELTA_CHARS].
     */
    suspend fun recordSnapshot(
        noteId: String,
        content: String,
        reason: SnapshotReason,
        nowMillis: Long = System.currentTimeMillis(),
        force: Boolean = false
    ): SnapshotEntry? = withContext(Dispatchers.IO) {
        if (content.isBlank()) return@withContext null

        val dir = noteDir(noteId)
        val existing = readIndex(noteId)
            .filter { File(dir, it.snapshotFileName).exists() }
            .sortedByDescending { it.createdAt }
        val latest = existing.firstOrNull()
        val hash = MarkdownParser.sha256(content)

        if (latest != null && latest.contentHash == hash) {
            return@withContext null
        }

        if (reason == SnapshotReason.AUTO && !force && latest != null) {
            val elapsed = nowMillis - latest.createdAt
            val prevText = runCatching { File(dir, latest.snapshotFileName).readText(Charsets.UTF_8) }.getOrDefault("")
            val charDelta = kotlin.math.abs(content.length - prevText.length)
            if (elapsed < AUTO_CHECKPOINT_INTERVAL_MS && charDelta < SIGNIFICANT_DELTA_CHARS) {
                return@withContext null
            }
        }

        val id = UUID.randomUUID().toString()
        val fileName = "${nowMillis}_${id.take(8)}.md"
        File(dir, fileName).writeText(content, Charsets.UTF_8)

        val wordCount = MarkdownParser.parse(content).wordCount
        val entry = SnapshotEntry(
            id = id,
            noteId = noteId,
            snapshotFileName = fileName,
            reason = reason,
            contentHash = hash,
            wordCount = wordCount,
            createdAt = nowMillis
        )

        val updated = (listOf(entry) + existing).take(MAX_SNAPSHOTS_PER_NOTE)
        val keepFiles = updated.map { it.snapshotFileName }.toSet()
        existing.filter { it.snapshotFileName !in keepFiles }.forEach { dropped ->
            File(dir, dropped.snapshotFileName).delete()
        }
        writeIndex(noteId, updated)
        entry
    }

    suspend fun deleteHistoryForNote(noteId: String): Boolean = withContext(Dispatchers.IO) {
        val cleanId = noteId.replace(Regex("""[^A-Za-z0-9_-]"""), "_")
        val dir = File(historyRoot, cleanId)
        if (dir.exists()) dir.deleteRecursively() else true
    }

    private fun readIndex(noteId: String): List<SnapshotEntry> {
        val file = indexFile(noteId)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val fileName = obj.optString("snapshotFileName").takeIf { it.isNotBlank() } ?: continue
                    val reason = runCatching {
                        SnapshotReason.valueOf(obj.optString("reason", SnapshotReason.AUTO.name))
                    }.getOrDefault(SnapshotReason.AUTO)
                    add(
                        SnapshotEntry(
                            id = id,
                            noteId = noteId,
                            snapshotFileName = fileName,
                            reason = reason,
                            contentHash = obj.optString("contentHash"),
                            wordCount = obj.optInt("wordCount", 0),
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(noteId: String, entries: List<SnapshotEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("noteId", entry.noteId)
                    put("snapshotFileName", entry.snapshotFileName)
                    put("reason", entry.reason.name)
                    put("contentHash", entry.contentHash)
                    put("wordCount", entry.wordCount)
                    put("createdAt", entry.createdAt)
                }
            )
        }
        indexFile(noteId).writeText(array.toString(), Charsets.UTF_8)
    }

    companion object {
        const val MAX_SNAPSHOTS_PER_NOTE = 25
        const val AUTO_CHECKPOINT_INTERVAL_MS = 5 * 60 * 1000L
        const val SIGNIFICANT_DELTA_CHARS = 80
    }
}
