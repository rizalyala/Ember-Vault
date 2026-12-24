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
        if (cleanKey.isEmpty() && !config.provider.supportsBlankKey) {
            return@withContext CopilotApiResult.Error(
                message = "No API key configured for ${config.provider.label}.",
                isAuthError = true
            )
        }
        val validation = CopilotPromptBuilder.validateEndpointUrl(
            rawUrl = config.baseUrl,
            allowLocalHttp = config.allowInsecureLocalHttp || config.provider == CopilotProvider.CUSTOM
        )
        val validBaseUrl = when (validation) {
            is EndpointValidation.Valid -> validation.normalizedBaseUrl
            is EndpointValidation.Invalid -> return@withContext CopilotApiResult.Error(validation.reason)
        }
        val cleanModel = config.modelName.trim()
        if (cleanModel.isEmpty()) {
            return@withContext CopilotApiResult.Error("Model name cannot be empty.")
        }

        val request = when (config.provider.protocol) {
            CopilotProtocol.GEMINI -> buildGeminiRequest(
                baseUrl = validBaseUrl,
                modelName = cleanModel,
                apiKey = cleanKey,
                systemInstruction = systemInstruction,
                turns = turns,
                maxOutputTokens = maxOutputTokens
            )
            CopilotProtocol.OPENAI_COMPATIBLE -> buildOpenAiRequest(
                baseUrl = validBaseUrl,
                modelName = cleanModel,
                apiKey = cleanKey,
                systemInstruction = systemInstruction,
                turns = turns,
                maxOutputTokens = maxOutputTokens
            )
        }

        executeRequest(request, config.provider.protocol)
    }

    suspend fun testConnection(config: CopilotConfig, apiKey: String?): CopilotApiResult {
        return generateReply(
            config = config,
            apiKey = apiKey,
            systemInstruction = "Respond concisely.",
            turns = listOf(CopilotTurn(CopilotMessageRole.USER, "Reply with OK.")),
            maxOutputTokens = 24
        )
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
        val endpoint = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }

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

        val builder = Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .addHeader("X-Title", "EmberVault")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))

        if (apiKey.isNotBlank()) {
            builder.addHeader("Authorization", "Bearer $apiKey")
        }
        return builder.build()
    }

    private suspend fun executeRequest(request: Request, protocol: CopilotProtocol): CopilotApiResult =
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
            404 -> jsonMsg ?: "Model or endpoint not found (HTTP 404). Verify model ID and base URL."
            429 -> jsonMsg ?: "Rate limit or quota reached (HTTP 429). Try again shortly."
            else -> jsonMsg ?: "Provider returned HTTP $code."
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
