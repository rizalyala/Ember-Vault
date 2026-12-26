package com.example.data.copilot

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class CopilotTurn(
    val role: CopilotMessageRole,
    val content: String
)

sealed class CopilotApiResult {
    data class Success(val text: String) : CopilotApiResult()
    data class Error(val message: String, val isAuthError: Boolean = false) : CopilotApiResult()
}

sealed class AssistantModelsResult {
    data class Success(val models: List<AssistantModelOption>, val usedFallback: Boolean = false) : AssistantModelsResult()
    data class Error(val message: String, val isAuthError: Boolean = false) : AssistantModelsResult()
}

class CopilotApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun generateReply(
        config: CopilotConfig,
        apiKey: String?,
        systemInstruction: String,
        turns: List<CopilotTurn>,
        maxOutputTokens: Int = 2048
    ): CopilotApiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey?.trim().orEmpty()
        if (cleanKey.isEmpty()) {
            return@withContext CopilotApiResult.Error(
                message = "No API key configured for ${config.provider.label}.",
                isAuthError = true
            )
        }
        val cleanModel = config.modelName.trim()
        if (cleanModel.isEmpty()) {
            return@withContext CopilotApiResult.Error("Select a model in Assistant Settings first.")
        }

        val request = when (config.provider.protocol) {
            CopilotProtocol.GEMINI -> buildGeminiRequest(
                baseUrl = config.provider.defaultBaseUrl,
                modelName = cleanModel,
                apiKey = cleanKey,
                systemInstruction = systemInstruction,
                turns = turns,
                maxOutputTokens = maxOutputTokens
            )
            CopilotProtocol.OPENAI_COMPATIBLE -> buildOpenAiRequest(
                baseUrl = config.provider.defaultBaseUrl,
                modelName = cleanModel,
                apiKey = cleanKey,
                systemInstruction = systemInstruction,
                turns = turns,
                maxOutputTokens = maxOutputTokens
            )
        }

        executeCompletionRequest(request, config.provider.protocol)
    }

    suspend fun fetchAvailableModels(
        provider: CopilotProvider,
        apiKey: String?
    ): AssistantModelsResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey?.trim().orEmpty()
        if (cleanKey.isEmpty()) {
            return@withContext AssistantModelsResult.Error(
                message = "Paste your API key first to load models.",
                isAuthError = true
            )
        }

        // For OpenRouter, verify the API key explicitly via /auth/key first since /models is public
        if (provider == CopilotProvider.OPENROUTER) {
            val authReq = Request.Builder()
                .url("${provider.defaultBaseUrl}/key")
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()
            val authRes = executeRawGet(authReq)
            if (authRes.isFailure) {
                return@withContext AssistantModelsResult.Error(
                    authRes.exceptionOrNull()?.message ?: "Unable to verify OpenRouter key."
                )
            }
            val (code, body) = authRes.getOrThrow()
            if (code == 401 || code == 403) {
                return@withContext AssistantModelsResult.Error(
                    message = parseProviderError(code, body),
                    isAuthError = true
                )
            }
        }

        val request = buildListModelsRequest(provider, cleanKey)
        val rawResult = executeRawGet(request)
        if (rawResult.isFailure) {
            return@withContext AssistantModelsResult.Success(
                models = provider.curatedModels,
                usedFallback = true
            )
        }

        val (statusCode, body) = rawResult.getOrThrow()
        if (statusCode == 401 || statusCode == 403) {
            return@withContext AssistantModelsResult.Error(
                message = parseProviderError(statusCode, body),
                isAuthError = true
            )
        }
        if (statusCode !in 200..299) {
            return@withContext AssistantModelsResult.Success(
                models = provider.curatedModels,
                usedFallback = true
            )
        }

        val liveModels = parseModelsResponse(provider, body)
        if (liveModels.isEmpty()) {
            AssistantModelsResult.Success(models = provider.curatedModels, usedFallback = true)
        } else {
            AssistantModelsResult.Success(models = liveModels, usedFallback = false)
        }
    }

    internal fun buildListModelsRequest(provider: CopilotProvider, apiKey: String): Request {
        val builder = Request.Builder().get()
        return when (provider) {
            CopilotProvider.GEMINI -> builder
                .url("${provider.defaultBaseUrl}/models?pageSize=50")
                .addHeader("x-goog-api-key", apiKey)
                .build()
            CopilotProvider.OPENAI,
            CopilotProvider.OPENROUTER -> builder
                .url("${provider.defaultBaseUrl}/models")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("X-Title", "EmberVault")
                .build()
        }
    }

    internal fun parseModelsResponse(provider: CopilotProvider, body: String): List<AssistantModelOption> {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        return when (provider) {
            CopilotProvider.GEMINI -> {
                val arr = json.optJSONArray("models") ?: return emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val methods = item.optJSONArray("supportedGenerationMethods")
                        val supportsGenerate = (0 until (methods?.length() ?: 0)).any { idx ->
                            methods?.optString(idx) == "generateContent"
                        }
                        if (!supportsGenerate) continue
                        val rawName = item.optString("name").removePrefix("models/").trim()
                        if (rawName.isBlank() || rawName.contains("embedding", ignoreCase = true)) continue
                        val display = item.optString("displayName").trim().ifBlank { rawName }
                        add(AssistantModelOption(id = rawName, displayName = display, isLiveFetched = true))
                    }
                }
                    .distinctBy { it.id }
                    .sortedByDescending { geminiSortPriority(it.id) }
                    .take(20)
            }
            CopilotProvider.OPENAI -> {
                val arr = json.optJSONArray("data") ?: return emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val id = item.optString("id").trim()
                        if (id.isBlank()) continue
                        if (!isOpenAiChatModel(id)) continue
                        add(AssistantModelOption(id = id, displayName = formatOpenAiDisplayName(id), isLiveFetched = true))
                    }
                }
                    .distinctBy { it.id }
                    .sortedByDescending { openAiSortPriority(it.id) }
                    .take(20)
            }
            CopilotProvider.OPENROUTER -> {
                val arr = json.optJSONArray("data") ?: return emptyList()
                val preferredOrder = listOf(
                    "anthropic/claude-3.5-sonnet",
                    "anthropic/claude-3.7-sonnet",
                    "openai/gpt-4o-mini",
                    "openai/gpt-4o",
                    "google/gemini-2.5-flash",
                    "google/gemini-2.5-pro",
                    "deepseek/deepseek-chat",
                    "meta-llama/llama-3.3-70b-instruct"
                )
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val id = item.optString("id").trim()
                        if (id.isBlank()) continue
                        val name = item.optString("name").trim().ifBlank { id }
                        add(AssistantModelOption(id = id, displayName = name, isLiveFetched = true))
                    }
                }.distinctBy { it.id }

                val byId = parsed.associateBy { it.id }
                val prioritized = preferredOrder.mapNotNull { byId[it] }
                val remaining = parsed.filterNot { it.id in preferredOrder }.take(15)
                (prioritized + remaining).take(20)
            }
        }
    }

    private fun geminiSortPriority(id: String): Int {
        val low = id.lowercase(Locale.ROOT)
        return when {
            low.startsWith("gemini-2.5-flash") && !low.contains("lite") -> 100
            low.startsWith("gemini-2.5-pro") -> 95
            low.startsWith("gemini-2.5-flash-lite") -> 90
            low.startsWith("gemini-2.0-flash") -> 80
            low.contains("gemini-1.5-pro") -> 70
            low.contains("gemini-1.5-flash") -> 65
            low.startsWith("gemini-") -> 50
            else -> 10
        }
    }

    private fun isOpenAiChatModel(id: String): Boolean {
        val low = id.lowercase(Locale.ROOT)
        val blocked = listOf("embedding", "whisper", "tts", "dall-e", "moderation", "audio", "realtime", "transcribe", "search", "instruct", "image")
        if (blocked.any { low.contains(it) }) return false
        return low.startsWith("gpt-") || low.startsWith("o1") || low.startsWith("o3") || low.startsWith("o4") || low.startsWith("chatgpt-")
    }

    private fun openAiSortPriority(id: String): Int {
        val low = id.lowercase(Locale.ROOT)
        return when {
            low == "gpt-4o-mini" -> 100
            low == "gpt-4o" -> 95
            low.startsWith("gpt-4.1-mini") -> 90
            low.startsWith("gpt-4.1") -> 85
            low.startsWith("o4-mini") -> 80
            low.startsWith("o3") -> 75
            low.startsWith("gpt-4") -> 60
            else -> 30
        }
    }

    private fun formatOpenAiDisplayName(id: String): String {
        return id.replace("gpt-", "GPT-")
            .replace("-mini", " mini")
            .replace("-nano", " nano")
    }

    internal fun buildGeminiRequest(
        baseUrl: String,
        modelName: String,
        apiKey: String,
        systemInstruction: String,
        turns: List<CopilotTurn>,
        maxOutputTokens: Int
    ): Request {
        val encodedModel = URLEncoder.encode(modelName.removePrefix("models/"), "UTF-8")
        val endpoint = "$baseUrl/models/$encodedModel:generateContent"

        val contents = JSONArray()
        turns.forEach { turn ->
            contents.put(
                JSONObject().apply {
                    put("role", if (turn.role == CopilotMessageRole.ASSISTANT) "model" else "user")
                    put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", turn.content))
                    )
                }
            )
        }

        val payload = JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
            }
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.35)
                    put("maxOutputTokens", maxOutputTokens)
                }
            )
        }

        return Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    internal fun buildOpenAiRequest(
        baseUrl: String,
        modelName: String,
        apiKey: String,
        systemInstruction: String,
        turns: List<CopilotTurn>,
        maxOutputTokens: Int
    ): Request {
        val endpoint = "$baseUrl/chat/completions"

        val messages = JSONArray()
        if (systemInstruction.isNotBlank()) {
            messages.put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                }
            )
        }
        turns.forEach { turn ->
            messages.put(
                JSONObject().apply {
                    put("role", if (turn.role == CopilotMessageRole.ASSISTANT) "assistant" else "user")
                    put("content", turn.content)
                }
            )
        }

        val payload = JSONObject().apply {
            put("model", modelName)
            put("messages", messages)
            put("temperature", 0.35)
            put("max_tokens", maxOutputTokens)
        }

        return Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .addHeader("X-Title", "EmberVault")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private suspend fun executeRawGet(request: Request): Result<Pair<Int, String>> =
        suspendCancellableCoroutine { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!cont.isCancelled) {
                        cont.resume(Result.failure(e))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val body = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                        cont.resume(Result.success(res.code to body))
                    }
                }
            })
        }

    private suspend fun executeCompletionRequest(request: Request, protocol: CopilotProtocol): CopilotApiResult =
        suspendCancellableCoroutine { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isCancelled) return
                    val msg = if (call.isCanceled()) {
                        "Generation stopped."
                    } else {
                        "Network error: ${e.message ?: "Unable to reach endpoint"}"
                    }
                    cont.resume(CopilotApiResult.Error(msg))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val bodyStr = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                        if (!res.isSuccessful) {
                            val parsedErr = parseProviderError(res.code, bodyStr)
                            val isAuth = res.code == 401 || res.code == 403
                            cont.resume(CopilotApiResult.Error(parsedErr, isAuthError = isAuth))
                            return
                        }
                        val parsed = when (protocol) {
                            CopilotProtocol.GEMINI -> parseGeminiResponse(bodyStr)
                            CopilotProtocol.OPENAI_COMPATIBLE -> parseOpenAiResponse(bodyStr)
                        }
                        cont.resume(parsed)
                    }
                }
            })
        }

    internal fun parseGeminiResponse(body: String): CopilotApiResult {
        val json = runCatching { JSONObject(body) }.getOrNull()
            ?: return CopilotApiResult.Error("Invalid JSON response from Gemini.")
        val candidates = json.optJSONArray("candidates")
        val firstCandidate = candidates?.optJSONObject(0)
            ?: return CopilotApiResult.Error("Provider returned no candidates.")
        val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts")
        val sb = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (partText.isNotEmpty()) sb.append(partText)
            }
        }
        val text = sb.toString().trim()
        return if (text.isNotEmpty()) {
            CopilotApiResult.Success(text)
        } else {
            val finishReason = firstCandidate.optString("finishReason", "empty")
            CopilotApiResult.Error("Provider returned an empty response ($finishReason).")
        }
    }

    internal fun parseOpenAiResponse(body: String): CopilotApiResult {
        val json = runCatching { JSONObject(body) }.getOrNull()
            ?: return CopilotApiResult.Error("Invalid JSON response from provider.")
        val choices = json.optJSONArray("choices")
        val first = choices?.optJSONObject(0)
            ?: return CopilotApiResult.Error("Provider returned no choices.")
        val message = first.optJSONObject("message")
        val contentObj = message?.opt("content")
        val text = when (contentObj) {
            is String -> contentObj.trim()
            is JSONArray -> buildString {
                for (i in 0 until contentObj.length()) {
                    val part = contentObj.optJSONObject(i)?.optString("text").orEmpty()
                    if (part.isNotEmpty()) append(part)
                }
            }.trim()
            else -> ""
        }
        return if (text.isNotEmpty()) {
            CopilotApiResult.Success(text)
        } else {
            CopilotApiResult.Error("Provider returned an empty completion.")
        }
    }

    internal fun parseProviderError(code: Int, body: String): String {
        val jsonMsg = runCatching {
            val obj = JSONObject(body)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()

        return when (code) {
            401, 403 -> jsonMsg ?: "Authentication failed (HTTP $code). Check your API key in Settings."
            404 -> jsonMsg ?: "Model not found (HTTP 404). Pick another model in Assistant Settings."
            429 -> jsonMsg ?: "Rate limit or quota reached (HTTP 429). Try again shortly."
            else -> jsonMsg ?: "Provider returned HTTP $code."
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
