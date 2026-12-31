package com.example.mcp

import com.example.data.local.BacklinkRow
import com.example.data.local.NoteEntity
import com.example.data.local.TagCount
import com.example.data.parser.MarkdownParser
import com.example.data.repository.SearchResultItem
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Narrow, non-destructive gateway exposing only read, search, create, and append operations
 * against the currently active Uteku vault.
 */
interface McpVaultGateway {
    suspend fun getActiveVaultName(): String
    suspend fun listNotes(): List<NoteEntity>
    suspend fun getNoteTagsMap(): Map<String, Set<String>>
    suspend fun searchNotes(query: String): List<SearchResultItem>
    suspend fun readNoteContent(relativePath: String): String
    suspend fun listTags(): List<TagCount>
    suspend fun getBacklinks(noteId: String, normalizedTitle: String): List<BacklinkRow>
    suspend fun createNote(title: String, folderPath: String, content: String): NoteEntity
    suspend fun saveNoteContent(note: NoteEntity, content: String): NoteEntity
}

data class McpToolCallResult(
    val text: String,
    val isError: Boolean = false
)

/**
 * Defines and executes Uteku's 7 scoped MCP tools with strict validation and path confinement.
 * Deletion, Trash access, settings mutation, and full overwrites are intentionally omitted.
 */
class McpToolExecutor(private val gateway: McpVaultGateway) {

    fun toolsListJson(): JSONArray {
        val tools = JSONArray()
        tools.put(
            toolSchema(
                name = TOOL_LIST_NOTES,
                description = "List notes in the active Uteku vault, optionally filtered by folder.",
                properties = JSONObject()
                    .put("folder", stringProp("Optional relative folder path (e.g. 'Guides' or 'Daily')."))
                    .put("limit", intProp("Maximum number of notes to return (1-100, default 50).")),
                required = emptyList()
            )
        )
        tools.put(
            toolSchema(
                name = TOOL_SEARCH_NOTES,
                description = "Search notes by title, path, content, or #tag across the active Uteku vault.",
                properties = JSONObject()
                    .put("query", stringProp("Search text or keyword."))
                    .put("tag", stringProp("Optional tag filter (with or without leading #)."))
                    .put("limit", intProp("Maximum number of results to return (1-50, default 20).")),
                required = listOf("query")
            )
        )
        tools.put(
            toolSchema(
                name = TOOL_READ_NOTE,
                description = "Read the full Markdown content of a note by id, title, or relative path.",
                properties = JSONObject()
                    .put("id", stringProp("Note ID from list_notes or search_notes."))
                    .put("title", stringProp("Exact note title (case-insensitive)."))
                    .put("path", stringProp("Relative vault path (e.g. 'Guides/Vault Guide.md').")),
                required = emptyList()
            )
        )
        tools.put(
            toolSchema(
                name = TOOL_LIST_TAGS,
                description = "List all tags and note counts indexed in the active Uteku vault.",
                properties = JSONObject(),
                required = emptyList()
            )
        )
        tools.put(
            toolSchema(
                name = TOOL_GET_BACKLINKS,
                description = "List notes linking back to the specified note via [[wikilinks]].",
                properties = JSONObject()
                    .put("id", stringProp("Note ID."))
                    .put("title", stringProp("Exact note title (case-insensitive).")),
                required = emptyList()
            )
        )
        tools.put(
            toolSchema(
                name = TOOL_CREATE_NOTE,
                description = "Create a new Markdown note in the active Uteku vault without overwriting existing notes.",
                properties = JSONObject()
                    .put("title", stringProp("Title for the new note."))
                    .put("content", stringProp("Markdown body content."))
                    .put("folder", stringProp("Optional relative folder path (defaults to vault root).")),
                required = listOf("title", "content")
            )
        )
        tools.put(
            toolSchema(
                name = TOOL_APPEND_TO_NOTE,
                description = "Append Markdown text to the end of an existing note without overwriting prior content.",
                properties = JSONObject()
                    .put("id", stringProp("Note ID."))
                    .put("title", stringProp("Exact note title (case-insensitive)."))
                    .put("content", stringProp("Markdown text to append."))
                    .put("add_timestamp", boolProp("If true, prefix the appended text with a timestamp heading.")),
                required = listOf("content")
            )
        )
        return tools
    }

    suspend fun callTool(name: String, arguments: JSONObject?): McpToolCallResult {
        val args = arguments ?: JSONObject()
        return runCatching {
            when (name) {
                TOOL_LIST_NOTES -> handleListNotes(args)
                TOOL_SEARCH_NOTES -> handleSearchNotes(args)
                TOOL_READ_NOTE -> handleReadNote(args)
                TOOL_LIST_TAGS -> handleListTags()
                TOOL_GET_BACKLINKS -> handleGetBacklinks(args)
                TOOL_CREATE_NOTE -> handleCreateNote(args)
                TOOL_APPEND_TO_NOTE -> handleAppendToNote(args)
                else -> McpToolCallResult("Unknown tool: $name", isError = true)
            }
        }.getOrElse { err ->
            McpToolCallResult(err.message ?: "Tool execution failed.", isError = true)
        }
    }

    private suspend fun handleListNotes(args: JSONObject): McpToolCallResult {
        val folderArg = args.optString("folder", "").trim()
        val cleanFolder = if (folderArg.isEmpty()) "" else sanitizeRelativeFolder(folderArg)
            ?: return McpToolCallResult("Invalid folder path.", isError = true)
        val limit = args.optInt("limit", 50).coerceIn(1, 100)

        val tagsMap = gateway.getNoteTagsMap()
        val filtered = gateway.listNotes()
            .filter { note ->
                if (cleanFolder.isEmpty()) true
                else note.folderPath.equals(cleanFolder, ignoreCase = true) ||
                    note.folderPath.lowercase(Locale.ROOT).startsWith("${cleanFolder.lowercase(Locale.ROOT)}/")
            }
            .take(limit)

        val items = JSONArray()
        for (note in filtered) {
            items.put(noteSummaryJson(note, tagsMap[note.id].orEmpty()))
        }
        val payload = JSONObject()
            .put("vault", gateway.getActiveVaultName())
            .put("count", items.length())
            .put("notes", items)
        return McpToolCallResult(payload.toString(2))
    }

    private suspend fun handleSearchNotes(args: JSONObject): McpToolCallResult {
        val query = args.optString("query", "").trim()
        if (query.isEmpty()) {
            return McpToolCallResult("Parameter 'query' is required.", isError = true)
        }
        if (query.length > MAX_QUERY_LENGTH) {
            return McpToolCallResult("Query is too long.", isError = true)
        }
        val tagFilter = args.optString("tag", "").trim().removePrefix("#").lowercase(Locale.ROOT)
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val tagsMap = gateway.getNoteTagsMap()

        val matches = gateway.searchNotes(query)
            .filter { item ->
                if (tagFilter.isEmpty()) true
                else tagsMap[item.note.id].orEmpty().any { it.equals(tagFilter, ignoreCase = true) }
            }
            .take(limit)

        val items = JSONArray()
        for (item in matches) {
            val obj = noteSummaryJson(item.note, tagsMap[item.note.id].orEmpty())
                .put("snippet", item.matchSnippet)
                .put("isTitleMatch", item.isTitleMatch)
            if (item.matchLineNumber != null) {
                obj.put("line", item.matchLineNumber)
            }
            items.put(obj)
        }
        val payload = JSONObject()
            .put("vault", gateway.getActiveVaultName())
            .put("query", query)
            .put("count", items.length())
            .put("results", items)
        return McpToolCallResult(payload.toString(2))
    }

    private suspend fun handleReadNote(args: JSONObject): McpToolCallResult {
        val rawPath = args.optString("path", "").trim()
        val note = if (rawPath.isNotEmpty()) {
            val safePath = sanitizeRelativePath(rawPath)
                ?: return McpToolCallResult("Invalid note path.", isError = true)
            gateway.listNotes().firstOrNull { it.relativePath.equals(safePath, ignoreCase = true) }
        } else {
            resolveNoteByIdOrTitle(args)
        } ?: return McpToolCallResult("Note not found.", isError = true)

        val content = gateway.readNoteContent(note.relativePath)
        val tags = gateway.getNoteTagsMap()[note.id].orEmpty()
        val payload = noteSummaryJson(note, tags).put("content", content)
        return McpToolCallResult(payload.toString(2))
    }

    private suspend fun handleListTags(): McpToolCallResult {
        val tagsArray = JSONArray()
        for (tc in gateway.listTags()) {
            tagsArray.put(JSONObject().put("tag", tc.tag).put("count", tc.count))
        }
        val payload = JSONObject()
            .put("vault", gateway.getActiveVaultName())
            .put("count", tagsArray.length())
            .put("tags", tagsArray)
        return McpToolCallResult(payload.toString(2))
    }

    private suspend fun handleGetBacklinks(args: JSONObject): McpToolCallResult {
        val note = resolveNoteByIdOrTitle(args)
            ?: return McpToolCallResult("Note not found. Provide a valid 'id' or 'title'.", isError = true)

        val rows = gateway.getBacklinks(note.id, note.normalizedTitle)
        val array = JSONArray()
        for (row in rows) {
            array.put(
                JSONObject()
                    .put("sourceId", row.sourceNoteId)
                    .put("sourceTitle", row.sourceTitle)
                    .put("sourcePath", row.sourceRelativePath)
                    .put("snippet", row.contextSnippet)
            )
        }
        val payload = JSONObject()
            .put("targetTitle", note.title)
            .put("count", array.length())
            .put("backlinks", array)
        return McpToolCallResult(payload.toString(2))
    }

    private suspend fun handleCreateNote(args: JSONObject): McpToolCallResult {
        val rawTitle = args.optString("title", "").trim()
        if (rawTitle.isEmpty() || containsUnsafePathChars(rawTitle)) {
            return McpToolCallResult("Invalid note title.", isError = true)
        }
        if (!args.has("content")) {
            return McpToolCallResult("Parameter 'content' is required.", isError = true)
        }
        val content = args.optString("content", "")
        if (content.toByteArray(Charsets.UTF_8).size > MAX_NOTE_WRITE_BYTES) {
            return McpToolCallResult("Note content exceeds 256 KB limit.", isError = true)
        }
        val folderRaw = args.optString("folder", "").trim()
        val cleanFolder = if (folderRaw.isEmpty()) "" else sanitizeRelativeFolder(folderRaw)
            ?: return McpToolCallResult("Invalid folder path.", isError = true)

        val created = gateway.createNote(rawTitle, cleanFolder, content)
        val payload = JSONObject()
            .put("status", "created")
            .put("id", created.id)
            .put("title", created.title)
            .put("path", created.relativePath)
            .put("folder", created.folderPath)
            .put("wordCount", created.wordCount)
        return McpToolCallResult(payload.toString(2))
    }

    private suspend fun handleAppendToNote(args: JSONObject): McpToolCallResult {
        val note = resolveNoteByIdOrTitle(args)
            ?: return McpToolCallResult("Note not found. Provide a valid 'id' or 'title'.", isError = true)
        val addition = args.optString("content", "")
        if (addition.isEmpty()) {
            return McpToolCallResult("Parameter 'content' cannot be empty.", isError = true)
        }
        if (addition.toByteArray(Charsets.UTF_8).size > MAX_NOTE_WRITE_BYTES) {
            return McpToolCallResult("Appended content exceeds 256 KB limit.", isError = true)
        }

        val addTimestamp = args.optBoolean("add_timestamp", false)
        val existing = gateway.readNoteContent(note.relativePath)
        val separator = when {
            existing.isEmpty() -> ""
            existing.endsWith("\n\n") -> ""
            existing.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val block = if (addTimestamp) {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            "### $stamp\n$addition"
        } else {
            addition
        }
        val updatedContent = "$existing$separator$block"
        if (updatedContent.toByteArray(Charsets.UTF_8).size > MAX_TOTAL_NOTE_BYTES) {
            return McpToolCallResult("Resulting note exceeds 1 MB safety limit.", isError = true)
        }
        val saved = gateway.saveNoteContent(note, updatedContent)
        val payload = JSONObject()
            .put("status", "appended")
            .put("id", saved.id)
            .put("title", saved.title)
            .put("path", saved.relativePath)
            .put("wordCount", saved.wordCount)
        return McpToolCallResult(payload.toString(2))
    }

    private suspend fun resolveNoteByIdOrTitle(args: JSONObject): NoteEntity? {
        val notes = gateway.listNotes()
        val id = args.optString("id", "").trim()
        if (id.isNotEmpty()) {
            return notes.firstOrNull { it.id == id }
        }
        val title = args.optString("title", "").trim()
        if (title.isNotEmpty()) {
            val norm = MarkdownParser.normalizeTitle(title)
            return notes.firstOrNull { it.normalizedTitle == norm || it.title.equals(title, ignoreCase = true) }
        }
        return null
    }

    private fun noteSummaryJson(note: NoteEntity, tags: Set<String>): JSONObject {
        val tagsArr = JSONArray()
        tags.sorted().forEach { tagsArr.put(it) }
        return JSONObject()
            .put("id", note.id)
            .put("title", note.title)
            .put("path", note.relativePath)
            .put("folder", note.folderPath)
            .put("excerpt", note.excerpt)
            .put("wordCount", note.wordCount)
            .put("modifiedAt", note.modifiedAt)
            .put("tags", tagsArr)
    }

    private fun toolSchema(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String>
    ): JSONObject {
        val inputSchema = JSONObject()
            .put("type", "object")
            .put("properties", properties)
            .put("additionalProperties", false)
        if (required.isNotEmpty()) {
            val req = JSONArray()
            required.forEach { req.put(it) }
            inputSchema.put("required", req)
        }
        return JSONObject()
            .put("name", name)
            .put("description", description)
            .put("inputSchema", inputSchema)
    }

    private fun stringProp(desc: String) = JSONObject().put("type", "string").put("description", desc)
    private fun intProp(desc: String) = JSONObject().put("type", "integer").put("description", desc)
    private fun boolProp(desc: String) = JSONObject().put("type", "boolean").put("description", desc)

    companion object {
        const val TOOL_LIST_NOTES = "list_notes"
        const val TOOL_SEARCH_NOTES = "search_notes"
        const val TOOL_READ_NOTE = "read_note"
        const val TOOL_LIST_TAGS = "list_tags"
        const val TOOL_GET_BACKLINKS = "get_backlinks"
        const val TOOL_CREATE_NOTE = "create_note"
        const val TOOL_APPEND_TO_NOTE = "append_to_note"

        private const val MAX_QUERY_LENGTH = 200
        private const val MAX_NOTE_WRITE_BYTES = 256 * 1024
        private const val MAX_TOTAL_NOTE_BYTES = 1024 * 1024

        internal fun sanitizeRelativeFolder(raw: String): String? {
            if (raw.contains('\u0000') || raw.contains('\\')) return null
            if (raw.startsWith("/")) return null
            val parts = raw.trim().split('/').filter { it.isNotEmpty() }
            if (parts.any { it == "." || it == ".." || it.startsWith(".") }) return null
            return parts.joinToString("/")
        }

        internal fun sanitizeRelativePath(raw: String): String? {
            if (raw.contains('\u0000') || raw.contains('\\')) return null
            if (raw.startsWith("/")) return null
            val parts = raw.trim().split('/').filter { it.isNotEmpty() }
            if (parts.isEmpty() || parts.any { it == "." || it == ".." || it.startsWith(".") }) return null
            return parts.joinToString("/")
        }

        internal fun containsUnsafePathChars(rawTitle: String): Boolean {
            return rawTitle.contains('\u0000') ||
                rawTitle.contains("..") ||
                rawTitle.contains('/') ||
                rawTitle.contains('\\')
        }
    }
}
