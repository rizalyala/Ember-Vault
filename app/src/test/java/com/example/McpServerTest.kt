package com.example

import com.example.data.local.BacklinkRow
import com.example.data.local.NoteEntity
import com.example.data.local.TagCount
import com.example.data.parser.MarkdownParser
import com.example.data.repository.SearchResultItem
import com.example.data.storage.SyncPreferences
import com.example.mcp.McpHttpServer
import com.example.mcp.McpProtocolHandler
import com.example.mcp.McpToolExecutor
import com.example.mcp.McpVaultGateway
import com.example.mcp.buildMcpClientConfigJson
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class McpServerTest {

    private class FakeVaultGateway : McpVaultGateway {
        val vaultName = "Personal Vault"
        val contents = linkedMapOf(
            "Guides/Vault Guide.md" to "# Vault Guide\nWelcome to [[Daily Log]]. #guide",
            "Daily/Daily Log.md" to "# Daily Log\nWorked on Uteku MCP. #daily #dev"
        )
        val notes = mutableListOf(
            NoteEntity(
                id = "n1",
                relativePath = "Guides/Vault Guide.md",
                title = "Vault Guide",
                normalizedTitle = MarkdownParser.normalizeTitle("Vault Guide"),
                folderPath = "Guides",
                excerpt = "Welcome to Daily Log.",
                wordCount = 7,
                isPinned = true,
                modifiedAt = 2_000L,
                contentHash = "h1"
            ),
            NoteEntity(
                id = "n2",
                relativePath = "Daily/Daily Log.md",
                title = "Daily Log",
                normalizedTitle = MarkdownParser.normalizeTitle("Daily Log"),
                folderPath = "Daily",
                excerpt = "Worked on Uteku MCP.",
                wordCount = 7,
                isPinned = false,
                modifiedAt = 1_000L,
                contentHash = "h2"
            )
        )
        val tagsByNote = mutableMapOf(
            "n1" to mutableSetOf("guide"),
            "n2" to mutableSetOf("daily", "dev")
        )

        override suspend fun getActiveVaultName(): String = vaultName

        override suspend fun listNotes(): List<NoteEntity> = notes.toList()

        override suspend fun getNoteTagsMap(): Map<String, Set<String>> =
            tagsByNote.mapValues { it.value.toSet() }

        override suspend fun searchNotes(query: String): List<SearchResultItem> {
            val q = query.lowercase()
            return notes.mapNotNull { note ->
                val text = contents[note.relativePath].orEmpty()
                val titleMatch = note.title.lowercase().contains(q)
                val bodyMatch = text.lowercase().contains(q)
                if (titleMatch || bodyMatch) {
                    SearchResultItem(
                        note = note,
                        matchLineNumber = if (bodyMatch) 2 else null,
                        matchSnippet = text.lines().firstOrNull { it.lowercase().contains(q) } ?: note.excerpt,
                        isTitleMatch = titleMatch
                    )
                } else {
                    null
                }
            }
        }

        override suspend fun readNoteContent(relativePath: String): String =
            contents[relativePath] ?: error("Missing note at $relativePath")

        override suspend fun listTags(): List<TagCount> {
            val counts = mutableMapOf<String, Int>()
            tagsByNote.values.flatten().forEach { tag ->
                counts[tag] = (counts[tag] ?: 0) + 1
            }
            return counts.entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { TagCount(it.key, it.value) }
        }

        override suspend fun getBacklinks(noteId: String, normalizedTitle: String): List<BacklinkRow> {
            return if (noteId == "n2") {
                listOf(
                    BacklinkRow(
                        sourceNoteId = "n1",
                        sourceTitle = "Vault Guide",
                        sourceRelativePath = "Guides/Vault Guide.md",
                        sourceFolderPath = "Guides",
                        targetRawTitle = "Daily Log",
                        contextSnippet = "Welcome to [[Daily Log]]."
                    )
                )
            } else {
                emptyList()
            }
        }

        override suspend fun createNote(title: String, folderPath: String, content: String): NoteEntity {
            val relPath = if (folderPath.isEmpty()) "$title.md" else "$folderPath/$title.md"
            require(!contents.containsKey(relPath)) { "Note already exists" }
            val note = NoteEntity(
                id = "n${notes.size + 1}",
                relativePath = relPath,
                title = title,
                normalizedTitle = MarkdownParser.normalizeTitle(title),
                folderPath = folderPath,
                excerpt = content.take(40),
                wordCount = content.split(Regex("\\s+")).count { it.isNotBlank() },
                isPinned = false,
                modifiedAt = 3_000L,
                contentHash = "h${notes.size + 1}"
            )
            notes.add(note)
            contents[relPath] = content
            tagsByNote[note.id] = mutableSetOf()
            return note
        }

        override suspend fun saveNoteContent(note: NoteEntity, content: String): NoteEntity {
            contents[note.relativePath] = content
            val updated = note.copy(
                wordCount = content.split(Regex("\\s+")).count { it.isNotBlank() },
                modifiedAt = note.modifiedAt + 100L
            )
            val idx = notes.indexOfFirst { it.id == note.id }
            if (idx >= 0) notes[idx] = updated
            return updated
        }
    }

    @Test
    fun `validateBearerToken enforces constant-time exact token check`() {
        val secret = "utk_0123456789abcdef0123456789abcdef0123456789abcdef"
        assertTrue(McpProtocolHandler.validateBearerToken("Bearer $secret", secret))
        assertTrue(McpProtocolHandler.validateBearerToken("bearer $secret", secret))
        assertFalse(McpProtocolHandler.validateBearerToken(null, secret))
        assertFalse(McpProtocolHandler.validateBearerToken("", secret))
        assertFalse(McpProtocolHandler.validateBearerToken("Basic $secret", secret))
        assertFalse(McpProtocolHandler.validateBearerToken("Bearer wrong", secret))
        assertFalse(McpProtocolHandler.validateBearerToken("Bearer ", secret))
        assertFalse(McpProtocolHandler.validateBearerToken("Bearer $secret", ""))
    }

    @Test
    fun `isAllowedOrigin permits native clients and same-host while blocking cross-origin`() {
        assertTrue(McpProtocolHandler.isAllowedOrigin(null, "192.168.1.20:8765"))
        assertTrue(McpProtocolHandler.isAllowedOrigin("", "192.168.1.20:8765"))
        assertTrue(McpProtocolHandler.isAllowedOrigin("http://localhost:3000", "192.168.1.20:8765"))
        assertTrue(McpProtocolHandler.isAllowedOrigin("http://127.0.0.1:8765", "127.0.0.1:8765"))
        assertTrue(McpProtocolHandler.isAllowedOrigin("http://[::1]:8765", "[::1]:8765"))
        assertTrue(McpProtocolHandler.isAllowedOrigin("http://192.168.1.20:8765", "192.168.1.20:8765"))
        assertFalse(McpProtocolHandler.isAllowedOrigin("https://evil.example", "192.168.1.20:8765"))
        assertFalse(McpProtocolHandler.isAllowedOrigin("http://192.168.1.99:8765", "192.168.1.20:8765"))
        assertFalse(McpProtocolHandler.isAllowedOrigin("not a uri", "192.168.1.20:8765"))
    }

    @Test
    fun `protocol handshake and tools list expose only 7 non-destructive tools`() = runBlocking {
        val gateway = FakeVaultGateway()
        val recorded = mutableListOf<String>()
        val handler = McpProtocolHandler(
            toolExecutor = McpToolExecutor(gateway),
            serverVersion = "1.0",
            onActivity = { tool, status, _ -> recorded.add("$tool:$status") }
        )

        // initialize negotiates requested supported version & sets session header flag
        val initReq = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", "initialize")
            .put("params", JSONObject().put("protocolVersion", "2024-11-05"))
        val initResp = handler.handleJsonRpcPayload(initReq.toString())
        assertEquals(200, initResp.statusCode)
        assertTrue(initResp.assignSessionHeader)
        val initJson = JSONObject(initResp.jsonBody!!)
        assertEquals("2024-11-05", initJson.getJSONObject("result").getString("protocolVersion"))
        assertEquals("uteku-vault-mcp", initJson.getJSONObject("result").getJSONObject("serverInfo").getString("name"))

        // notification returns 202 with null body
        val notifReq = JSONObject()
            .put("jsonrpc", "2.0")
            .put("method", "notifications/initialized")
        val notifResp = handler.handleJsonRpcPayload(notifReq.toString())
        assertEquals(202, notifResp.statusCode)
        assertNull(notifResp.jsonBody)

        // ping returns empty result object
        val pingResp = handler.handleJsonRpcPayload(
            JSONObject().put("jsonrpc", "2.0").put("id", "p1").put("method", "ping").toString()
        )
        assertEquals(200, pingResp.statusCode)
        assertEquals("p1", JSONObject(pingResp.jsonBody!!).getString("id"))

        // tools/list returns strictly the 7 scoped tools
        val listResp = handler.handleJsonRpcPayload(
            JSONObject().put("jsonrpc", "2.0").put("id", 2).put("method", "tools/list").toString()
        )
        assertEquals(200, listResp.statusCode)
        val toolsArr = JSONObject(listResp.jsonBody!!).getJSONObject("result").getJSONArray("tools")
        val toolNames = (0 until toolsArr.length()).map { toolsArr.getJSONObject(it).getString("name") }.toSet()
        assertEquals(
            setOf(
                "list_notes",
                "search_notes",
                "read_note",
                "list_tags",
                "get_backlinks",
                "create_note",
                "append_to_note"
            ),
            toolNames
        )
        assertFalse(toolNames.any { it.contains("delete") || it.contains("overwrite") || it.contains("trash") })

        // batch JSON-RPC returns array of responses
        val batch = JSONArray()
            .put(JSONObject().put("jsonrpc", "2.0").put("id", 10).put("method", "ping"))
            .put(JSONObject().put("jsonrpc", "2.0").put("method", "notifications/initialized"))
        val batchResp = handler.handleJsonRpcPayload(batch.toString())
        assertEquals(200, batchResp.statusCode)
        assertEquals(1, JSONArray(batchResp.jsonBody!!).length())

        // malformed JSON returns 400 parse error
        val badResp = handler.handleJsonRpcPayload("{not json")
        assertEquals(400, badResp.statusCode)
        assertTrue(recorded.isNotEmpty())
    }

    @Test
    fun `all 7 MCP tools work end to end and block path traversal`() = runBlocking {
        val gateway = FakeVaultGateway()
        val executor = McpToolExecutor(gateway)

        // list_notes with folder filter
        val listRes = executor.callTool("list_notes", JSONObject().put("folder", "Guides").put("limit", 10))
        assertFalse(listRes.isError)
        val listJson = JSONObject(listRes.text)
        assertEquals(1, listJson.getInt("count"))
        assertEquals("Vault Guide", listJson.getJSONArray("notes").getJSONObject(0).getString("title"))

        // search_notes with tag filter
        val searchRes = executor.callTool(
            "search_notes",
            JSONObject().put("query", "Uteku").put("tag", "#dev")
        )
        assertFalse(searchRes.isError)
        assertEquals(1, JSONObject(searchRes.text).getInt("count"))

        // missing query rejected
        assertTrue(executor.callTool("search_notes", JSONObject()).isError)

        // read_note by id, title, and path
        assertFalse(executor.callTool("read_note", JSONObject().put("id", "n1")).isError)
        assertFalse(executor.callTool("read_note", JSONObject().put("title", "daily log")).isError)
        val readByPath = executor.callTool("read_note", JSONObject().put("path", "Guides/Vault Guide.md"))
        assertFalse(readByPath.isError)
        assertTrue(JSONObject(readByPath.text).getString("content").contains("Vault Guide"))

        // list_tags
        val tagsRes = executor.callTool("list_tags", JSONObject())
        assertFalse(tagsRes.isError)
        assertEquals(3, JSONObject(tagsRes.text).getInt("count"))

        // get_backlinks
        val backlinksRes = executor.callTool("get_backlinks", JSONObject().put("id", "n2"))
        assertFalse(backlinksRes.isError)
        assertEquals(1, JSONObject(backlinksRes.text).getInt("count"))

        // create_note
        val createRes = executor.callTool(
            "create_note",
            JSONObject()
                .put("title", "Ideas")
                .put("folder", "Inbox")
                .put("content", "# Ideas\nBuild mobile MCP.")
        )
        assertFalse(createRes.isError)
        val createdId = JSONObject(createRes.text).getString("id")
        assertEquals("Inbox/Ideas.md", JSONObject(createRes.text).getString("path"))

        // append_to_note (plain + timestamped)
        val appendPlain = executor.callTool(
            "append_to_note",
            JSONObject().put("id", createdId).put("content", "- First item")
        )
        assertFalse(appendPlain.isError)
        val appendStamped = executor.callTool(
            "append_to_note",
            JSONObject()
                .put("title", "Ideas")
                .put("content", "- Timed item")
                .put("add_timestamp", true)
        )
        assertFalse(appendStamped.isError)
        val fullAfterAppend = gateway.readNoteContent("Inbox/Ideas.md")
        assertTrue(fullAfterAppend.contains("Build mobile MCP."))
        assertTrue(fullAfterAppend.contains("- First item"))
        assertTrue(fullAfterAppend.contains("### "))
        assertTrue(fullAfterAppend.contains("- Timed item"))

        // Path traversal & unsafe titles must be rejected
        assertTrue(executor.callTool("list_notes", JSONObject().put("folder", "../secret")).isError)
        assertTrue(executor.callTool("read_note", JSONObject().put("path", "/etc/passwd")).isError)
        assertTrue(executor.callTool("read_note", JSONObject().put("path", "foo\\bar.md")).isError)
        assertTrue(executor.callTool("read_note", JSONObject().put("path", ".hidden/secret.md")).isError)
        assertTrue(
            executor.callTool(
                "create_note",
                JSONObject().put("title", "a/b").put("content", "bad")
            ).isError
        )
        assertTrue(
            executor.callTool(
                "create_note",
                JSONObject().put("title", "bad").put("folder", "../out").put("content", "bad")
            ).isError
        )
        // Unknown tool rejected
        assertTrue(executor.callTool("delete_note", JSONObject().put("id", "n1")).isError)
    }

    @Test
    fun `live loopback HTTP server enforces auth, origin, method, and session headers`() {
        val token = "utk_testtoken0123456789abcdef0123456789abcdef012345"
        val handler = McpProtocolHandler(McpToolExecutor(FakeVaultGateway()))
        val server = McpHttpServer(
            port = 0,
            bindAddress = InetAddress.getLoopbackAddress(),
            protocolHandler = handler,
            apiTokenProvider = { token }
        )
        server.start()
        try {
            val baseUrl = "http://127.0.0.1:${server.boundPort}"

            // 1. GET /health -> 200
            val healthConn = (URL("$baseUrl/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, healthConn.responseCode)
            val healthBody = readResponseBody(healthConn)
            assertTrue(JSONObject(healthBody).getBoolean("ok"))
            assertEquals("Uteku", JSONObject(healthBody).getString("app"))
            assertNull(healthConn.getHeaderField("Access-Control-Allow-Origin"))
            healthConn.disconnect()

            // 2. POST /mcp without Bearer token -> 401
            val unauthConn = postJson("$baseUrl/mcp", """{"jsonrpc":"2.0","id":1,"method":"ping"}""")
            assertEquals(401, unauthConn.responseCode)
            assertNotNull(unauthConn.getHeaderField("WWW-Authenticate"))
            unauthConn.disconnect()

            // 3. POST /mcp with cross-origin Origin -> 403 (use raw Socket because HttpURLConnection strips Origin)
            val evilBody = """{"jsonrpc":"2.0","id":1,"method":"ping"}"""
            val evilStatusLine = java.net.Socket("127.0.0.1", server.boundPort).use { sock ->
                val rawReq = buildString {
                    append("POST /mcp HTTP/1.1\r\n")
                    append("Host: 127.0.0.1:${server.boundPort}\r\n")
                    append("Authorization: Bearer $token\r\n")
                    append("Origin: https://evil.example\r\n")
                    append("Content-Type: application/json\r\n")
                    append("Content-Length: ${evilBody.toByteArray(Charsets.UTF_8).size}\r\n")
                    append("Connection: close\r\n\r\n")
                    append(evilBody)
                }
                sock.getOutputStream().write(rawReq.toByteArray(Charsets.UTF_8))
                sock.getOutputStream().flush()
                BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8)).readLine()
            }
            assertTrue("Expected 403 Forbidden, got: $evilStatusLine", evilStatusLine.contains(" 403 "))

            // 4. GET /mcp with valid token -> 405
            val getMcpConn = (URL("$baseUrl/mcp").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
            }
            assertEquals(405, getMcpConn.responseCode)
            getMcpConn.disconnect()

            // 5. POST /mcp initialize -> 200 + Mcp-Session-Id + no wildcard CORS
            val initConn = postJson(
                "$baseUrl/mcp",
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", 1)
                    .put("method", "initialize")
                    .put("params", JSONObject().put("protocolVersion", "2025-03-26"))
                    .toString(),
                headers = mapOf("Authorization" to "Bearer $token")
            )
            assertEquals(200, initConn.responseCode)
            val sessionId = initConn.getHeaderField("Mcp-Session-Id")
            assertNotNull(sessionId)
            assertNull(initConn.getHeaderField("Access-Control-Allow-Origin"))
            assertEquals("no-store", initConn.getHeaderField("Cache-Control"))
            assertEquals("nosniff", initConn.getHeaderField("X-Content-Type-Options"))
            initConn.disconnect()

            // 6. POST /mcp tools/list with session + Bearer token -> 200
            val toolsConn = postJson(
                "$baseUrl/mcp",
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", 2)
                    .put("method", "tools/list")
                    .toString(),
                headers = mapOf(
                    "Authorization" to "Bearer $token",
                    "Mcp-Session-Id" to sessionId!!
                )
            )
            assertEquals(200, toolsConn.responseCode)
            val toolsBody = JSONObject(readResponseBody(toolsConn))
            assertEquals(7, toolsBody.getJSONObject("result").getJSONArray("tools").length())
            toolsConn.disconnect()

            // 7. DELETE /mcp -> 204
            val deleteConn = (URL("$baseUrl/mcp").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Mcp-Session-Id", sessionId)
            }
            assertEquals(204, deleteConn.responseCode)
            deleteConn.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun `buildMcpClientConfigJson and generateMcpToken produce valid credentials`() {
        val t1 = SyncPreferences.generateMcpToken()
        val t2 = SyncPreferences.generateMcpToken()
        assertTrue(t1.startsWith("utk_"))
        assertEquals(52, t1.length) // "utk_" + 48 hex chars
        assertTrue(t1.substring(4).all { it in '0'..'9' || it in 'a'..'f' })
        assertNotEquals(t1, t2)

        val jsonText = buildMcpClientConfigJson("http://192.168.1.42:8765/mcp", t1)
        val parsed = JSONObject(jsonText)
        val uteku = parsed.getJSONObject("mcpServers").getJSONObject("uteku")
        assertEquals("http://192.168.1.42:8765/mcp", uteku.getString("url"))
        assertEquals("Bearer $t1", uteku.getJSONObject("headers").getString("Authorization"))
    }

    private fun postJson(
        url: String,
        body: String,
        headers: Map<String, String> = emptyMap()
    ): HttpURLConnection {
        val bytes = body.toByteArray(Charsets.UTF_8)
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 3000
            readTimeout = 3000
            setRequestProperty("Content-Type", "application/json")
            setFixedLengthStreamingMode(bytes.size)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            outputStream.use { it.write(bytes) }
        }
    }

    private fun readResponseBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }
}
