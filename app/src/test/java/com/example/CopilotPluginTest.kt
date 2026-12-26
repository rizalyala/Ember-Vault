package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.copilot.CopilotApiClient
import com.example.data.copilot.CopilotApiResult
import com.example.data.copilot.CopilotKeyStore
import com.example.data.copilot.CopilotMessage
import com.example.data.copilot.CopilotMessageRole
import com.example.data.copilot.CopilotPromptBuilder
import com.example.data.copilot.CopilotProvider
import com.example.data.copilot.CopilotSession
import com.example.data.copilot.CopilotSessionStorage
import com.example.data.copilot.CopilotTurn
import com.example.data.copilot.EndpointValidation
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CopilotPluginTest {

    private lateinit var context: Context
    private lateinit var fileManager: VaultFileManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "vault").deleteRecursively()
        context.getSharedPreferences("embervault_copilot_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        fileManager = VaultFileManager(context)
    }

    @After
    fun tearDown() {
        File(context.filesDir, "vault").deleteRecursively()
        context.getSharedPreferences("embervault_copilot_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    @Test
    fun `detectFromApiKey recognizes Gemini OpenRouter and OpenAI key prefixes`() {
        assertEquals(CopilotProvider.GEMINI, CopilotProvider.detectFromApiKey("AIzaSyDummyKey123"))
        assertEquals(CopilotProvider.OPENROUTER, CopilotProvider.detectFromApiKey("sk-or-v1-abc123"))
        assertEquals(CopilotProvider.OPENAI, CopilotProvider.detectFromApiKey("sk-proj-abc123"))
        assertNull(CopilotProvider.detectFromApiKey("unknown-key-format"))
        assertNull(CopilotProvider.detectFromApiKey("   "))
    }

    @Test
    fun `parseModelsResponse filters chat and generateContent models for each provider`() {
        val client = CopilotApiClient()

        val geminiJson = """
            {
              "models": [
                {
                  "name": "models/gemini-2.5-flash",
                  "displayName": "Gemini 2.5 Flash",
                  "supportedGenerationMethods": ["generateContent", "countTokens"]
                },
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Text Embedding 004",
                  "supportedGenerationMethods": ["embedContent"]
                }
              ]
            }
        """.trimIndent()
        val geminiModels = client.parseModelsResponse(CopilotProvider.GEMINI, geminiJson)
        assertEquals(1, geminiModels.size)
        assertEquals("gemini-2.5-flash", geminiModels.first().id)
        assertEquals("Gemini 2.5 Flash", geminiModels.first().displayName)
        assertTrue(geminiModels.first().isLiveFetched)

        val openAiJson = """
            {
              "data": [
                {"id": "gpt-4o-mini"},
                {"id": "text-embedding-3-large"},
                {"id": "gpt-4o"},
                {"id": "whisper-1"}
              ]
            }
        """.trimIndent()
        val openAiModels = client.parseModelsResponse(CopilotProvider.OPENAI, openAiJson)
        assertEquals(listOf("gpt-4o-mini", "gpt-4o"), openAiModels.map { it.id })

        val geminiReq = client.buildListModelsRequest(CopilotProvider.GEMINI, "AIza123")
        assertEquals("AIza123", geminiReq.header("x-goog-api-key"))
        assertTrue(geminiReq.url.toString().contains("/v1beta/models"))

        val openAiReq = client.buildListModelsRequest(CopilotProvider.OPENAI, "sk-123")
        assertEquals("Bearer sk-123", openAiReq.header("Authorization"))
        assertTrue(openAiReq.url.toString().endsWith("/v1/models"))
    }

    @Test
    fun `validateEndpointUrl enforces HTTPS for remote endpoints`() {
        assertTrue(
            CopilotPromptBuilder.validateEndpointUrl("https://api.openai.com/v1/", allowLocalHttp = false)
                is EndpointValidation.Valid
        )
        assertTrue(
            CopilotPromptBuilder.validateEndpointUrl("http://api.openai.com/v1", allowLocalHttp = false)
                is EndpointValidation.Invalid
        )
    }

    @Test
    fun `buildScopedContext includes only explicitly passed notes and caps large bodies`() {
        val longBody = "A".repeat(CopilotPromptBuilder.MAX_CHARS_PER_NOTE + 500)
        val payload = CopilotPromptBuilder.buildScopedContext(
            listOf(
                "Note One" to "Secret alpha facts.",
                "Huge Note" to longBody
            )
        )
        assertEquals(listOf("Note One", "Huge Note"), payload.includedTitles)
        assertTrue(payload.wasTruncated)
        assertTrue(payload.blockText.contains("=== NOTE: Note One ==="))
        assertTrue(payload.blockText.contains("Secret alpha facts."))
        assertTrue(payload.blockText.contains("truncated for context limit"))
    }

    @Test
    fun `parseLinkTagSuggestions and applyAcceptedLinksAndTags link existing text and avoid duplicates`() {
        val rawAiJson = """
            ```json
            {
              "links": [
                {"title": "[[Systems Thinking]]", "reason": "Core concept referenced in text"},
                {"title": "Feedback Loops", "reason": "Closely related mental model"},
                {"title": "Already Linked", "reason": "Should be filtered out"}
              ],
              "tags": ["#architecture", "systems-design", "#existing"]
            }
            ```
        """.trimIndent()

        val parsed = CopilotPromptBuilder.parseLinkTagSuggestions(
            rawResponse = rawAiJson,
            sourceNoteId = "id-1",
            sourceNoteTitle = "My Draft",
            existingVaultTitlesNormalized = setOf("systems thinking", "already linked"),
            existingVaultTags = setOf("architecture"),
            alreadyLinkedNormalized = setOf("already linked"),
            alreadyTaggedNormalized = setOf("existing")
        )

        assertEquals(2, parsed.links.size)
        assertEquals("Systems Thinking", parsed.links[0].targetTitle)
        assertTrue(parsed.links[0].existsInVault)
        assertEquals("Feedback Loops", parsed.links[1].targetTitle)
        assertFalse(parsed.links[1].existsInVault)

        assertEquals(2, parsed.tags.size)
        assertEquals("architecture", parsed.tags[0].tag)
        assertTrue(parsed.tags[0].existsInVault)
        assertEquals("systems-design", parsed.tags[1].tag)
        assertFalse(parsed.tags[1].existsInVault)

        val originalBody = """
            # My Draft

            We should study Systems Thinking before building [[Already Linked]].

            #existing
        """.trimIndent()

        val updated = CopilotPromptBuilder.applyAcceptedLinksAndTags(
            content = originalBody,
            acceptedLinks = listOf("Systems Thinking", "Feedback Loops"),
            acceptedTags = listOf("architecture", "existing")
        )

        assertTrue(updated.contains("[[Systems Thinking]]"))
        assertTrue(updated.contains("Related: [[Feedback Loops]]"))
        assertTrue(updated.contains("#architecture"))
        assertEquals(1, Regex("""#existing\b""").findAll(updated).count())
    }

    @Test
    fun `CopilotKeyStore saves reads and clears BYOK API key cleanly without Base URL`() = runBlocking {
        val store = CopilotKeyStore(context)
        assertFalse(store.configFlow.value.hasStoredKey)

        val saved = store.saveConfiguration(
            provider = CopilotProvider.OPENAI,
            modelName = "gpt-4o",
            apiKeyInput = "sk-test-secret-1234"
        )
        assertTrue(saved.hasStoredKey)
        assertEquals(CopilotProvider.OPENAI, saved.provider)
        assertEquals("https://api.openai.com/v1", saved.baseUrl)
        assertEquals("sk-test-secret-1234", store.readApiKey())

        store.saveConfiguration(
            provider = CopilotProvider.OPENAI,
            modelName = "gpt-4o-mini",
            apiKeyInput = null
        )
        assertEquals("sk-test-secret-1234", store.readApiKey())
        assertEquals("gpt-4o-mini", store.configFlow.value.modelName)

        val cleared = store.clearApiKey()
        assertFalse(cleared.hasStoredKey)
        assertNull(store.readApiKey())
    }

    @Test
    fun `CopilotSessionStorage persists sessions in hidden dot-folder without polluting vault notes`() = runBlocking {
        val storage = CopilotSessionStorage(fileManager)
        val session = CopilotSession(
            id = "sess-1",
            title = "Architecture Q&A",
            attachedNoteIds = listOf("n1", "n2"),
            messages = listOf(
                CopilotMessage(
                    id = "m1",
                    role = CopilotMessageRole.USER,
                    content = "Summarize my two notes.",
                    contextTitles = listOf("Note A", "Note B"),
                    timestamp = 1000L
                ),
                CopilotMessage(
                    id = "m2",
                    role = CopilotMessageRole.ASSISTANT,
                    content = "Here is a synthesis referencing [[Note A]].",
                    contextTitles = listOf("Note A", "Note B"),
                    timestamp = 2000L
                )
            ),
            updatedAt = 2000L
        )

        storage.saveSession(session)
        val loaded = storage.listSessions()
        assertEquals(1, loaded.size)
        assertEquals("Architecture Q&A", loaded.first().title)
        assertEquals(listOf("n1", "n2"), loaded.first().attachedNoteIds)
        assertEquals(2, loaded.first().messages.size)
        assertTrue(fileManager.listAllMarkdownFiles().isEmpty())

        assertTrue(storage.deleteSession("sess-1"))
        assertTrue(storage.listSessions().isEmpty())
    }

    @Test
    fun `CopilotApiClient builds provider-specific headers and parses Gemini and OpenAI responses`() {
        val client = CopilotApiClient()

        val geminiReq = client.buildGeminiRequest(
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            modelName = "gemini-2.5-flash",
            apiKey = "AIzaTestKey",
            systemInstruction = "Be concise.",
            turns = listOf(CopilotTurn(CopilotMessageRole.USER, "Hello")),
            maxOutputTokens = 256
        )
        assertEquals("AIzaTestKey", geminiReq.header("x-goog-api-key"))
        assertFalse(geminiReq.url.toString().contains("AIzaTestKey"))
        assertTrue(geminiReq.url.toString().endsWith("/models/gemini-2.5-flash:generateContent"))

        val openAiReq = client.buildOpenAiRequest(
            baseUrl = "https://api.openai.com/v1",
            modelName = "gpt-4o-mini",
            apiKey = "sk-live-abc",
            systemInstruction = "Be concise.",
            turns = listOf(CopilotTurn(CopilotMessageRole.USER, "Hello")),
            maxOutputTokens = 256
        )
        assertEquals("Bearer sk-live-abc", openAiReq.header("Authorization"))
        assertTrue(openAiReq.url.toString().endsWith("/chat/completions"))

        val geminiSuccess = client.parseGeminiResponse(
            """{"candidates":[{"content":{"parts":[{"text":"Gemini reply with [[Alpha]]"}]}}]}"""
        )
        assertTrue(geminiSuccess is CopilotApiResult.Success)
        assertEquals("Gemini reply with [[Alpha]]", (geminiSuccess as CopilotApiResult.Success).text)

        val openAiSuccess = client.parseOpenAiResponse(
            """{"choices":[{"message":{"content":"OpenAI synthesis"}}]}"""
        )
        assertTrue(openAiSuccess is CopilotApiResult.Success)
        assertEquals("OpenAI synthesis", (openAiSuccess as CopilotApiResult.Success).text)

        val err = client.parseProviderError(401, """{"error":{"message":"Incorrect API key provided"}}""")
        assertEquals("Incorrect API key provided", err)
    }
}
