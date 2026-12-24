package com.example.data.copilot

import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class CopilotSessionStorage(private val fileManager: VaultFileManager) {

    private val sessionsDir: File
        get() = File(fileManager.vaultRoot, ".copilot/sessions").apply { mkdirs() }

    suspend fun listSessions(): List<CopilotSession> = withContext(Dispatchers.IO) {
        val files = sessionsDir.listFiles { f -> f.isFile && f.extension.equals("json", true) }
            ?: return@withContext emptyList()
        files.mapNotNull { file -> parseSessionFile(file) }
            .sortedByDescending { it.updatedAt }
    }

    suspend fun saveSession(session: CopilotSession) = withContext(Dispatchers.IO) {
        val cleanId = session.id.replace(Regex("""[^A-Za-z0-9_-]"""), "_")
        val file = File(sessionsDir, "$cleanId.json")
        val json = JSONObject().apply {
            put("id", session.id)
            put("title", session.title)
            put("updatedAt", session.updatedAt)
            put("attachedNoteIds", JSONArray(session.attachedNoteIds))
            put(
                "messages",
                JSONArray().apply {
                    session.messages.forEach { msg ->
                        put(
                            JSONObject().apply {
                                put("id", msg.id)
                                put("role", msg.role.name)
                                put("content", msg.content)
                                put("contextTitles", JSONArray(msg.contextTitles))
                                put("timestamp", msg.timestamp)
                            }
                        )
                    }
                }
            )
        }
        file.writeText(json.toString(), Charsets.UTF_8)
    }

    suspend fun deleteSession(sessionId: String): Boolean = withContext(Dispatchers.IO) {
        val cleanId = sessionId.replace(Regex("""[^A-Za-z0-9_-]"""), "_")
        val file = File(sessionsDir, "$cleanId.json")
        if (file.exists()) file.delete() else false
    }

    private fun parseSessionFile(file: File): CopilotSession? = runCatching {
        val obj = JSONObject(file.readText(Charsets.UTF_8))
        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
        val title = obj.optString("title", "Copilot Thread")
        val updatedAt = obj.optLong("updatedAt", file.lastModified())

        val attachedArray = obj.optJSONArray("attachedNoteIds")
        val attached = buildList {
            if (attachedArray != null) {
                for (i in 0 until attachedArray.length()) {
                    attachedArray.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }

        val msgsArray = obj.optJSONArray("messages")
        val messages = buildList {
            if (msgsArray != null) {
                for (i in 0 until msgsArray.length()) {
                    val m = msgsArray.optJSONObject(i) ?: continue
                    val role = runCatching {
                        CopilotMessageRole.valueOf(m.optString("role", CopilotMessageRole.USER.name))
                    }.getOrDefault(CopilotMessageRole.USER)
                    val ctxArr = m.optJSONArray("contextTitles")
                    val ctxTitles = buildList {
                        if (ctxArr != null) {
                            for (j in 0 until ctxArr.length()) {
                                ctxArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                            }
                        }
                    }
                    add(
                        CopilotMessage(
                            id = m.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                            role = role,
                            content = m.optString("content"),
                            contextTitles = ctxTitles,
                            timestamp = m.optLong("timestamp", 0L)
                        )
                    )
                }
            }
        }

        CopilotSession(
            id = id,
            title = title,
            attachedNoteIds = attached,
            messages = messages,
            updatedAt = updatedAt
        )
    }.getOrNull()
}
