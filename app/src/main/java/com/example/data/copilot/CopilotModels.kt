package com.example.data.copilot

import java.util.UUID

enum class CopilotProtocol {
    GEMINI,
    OPENAI_COMPATIBLE
}

enum class CopilotProvider(
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val protocol: CopilotProtocol,
    val keyHint: String,
    val supportsBlankKey: Boolean = false
) {
    GEMINI(
        label = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        protocol = CopilotProtocol.GEMINI,
        keyHint = "AIza…"
    ),
    OPENAI(
        label = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        protocol = CopilotProtocol.OPENAI_COMPATIBLE,
        keyHint = "sk-…"
    ),
    OPENROUTER(
        label = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "anthropic/claude-3.5-sonnet",
        protocol = CopilotProtocol.OPENAI_COMPATIBLE,
        keyHint = "sk-or-…"
    ),
    CUSTOM(
        label = "Custom / Local",
        defaultBaseUrl = "http://10.0.2.2:11434/v1",
        defaultModel = "llama3.2",
        protocol = CopilotProtocol.OPENAI_COMPATIBLE,
        keyHint = "API key (optional for local Ollama)",
        supportsBlankKey = true
    )
}

enum class CopilotNoteAction(val label: String, val subtitle: String) {
    SUMMARIZE("Summarize", "Key takeaways & bullet digest"),
    REWRITE("Rewrite", "Polish clarity & editorial flow"),
    EXPAND("Expand", "Flesh out sections & details")
}

enum class CopilotMessageRole {
    USER,
    ASSISTANT
}

enum class CopilotApplyMode {
    APPEND,
    REPLACE
}

data class CopilotConfig(
    val provider: CopilotProvider = CopilotProvider.GEMINI,
    val baseUrl: String = CopilotProvider.GEMINI.defaultBaseUrl,
    val modelName: String = CopilotProvider.GEMINI.defaultModel,
    val hasStoredKey: Boolean = false,
    val allowInsecureLocalHttp: Boolean = false
) {
    val isReadyToRun: Boolean
        get() = baseUrl.isNotBlank() && modelName.isNotBlank() && (hasStoredKey || provider.supportsBlankKey)
}

data class CopilotContextNote(
    val noteId: String,
    val title: String,
    val relativePath: String,
    val charCount: Int
)

data class CopilotMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: CopilotMessageRole,
    val content: String,
    val contextTitles: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)

data class CopilotSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Copilot Thread",
    val attachedNoteIds: List<String> = emptyList(),
    val messages: List<CopilotMessage> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class CopilotDraftActionResult(
    val action: CopilotNoteAction,
    val sourceNoteId: String,
    val sourceNoteTitle: String,
    val generatedMarkdown: String
)

data class SuggestedWikiLink(
    val targetTitle: String,
    val existsInVault: Boolean,
    val reason: String
)

data class SuggestedTag(
    val tag: String,
    val existsInVault: Boolean
)

data class CopilotLinkTagSuggestions(
    val sourceNoteId: String,
    val sourceNoteTitle: String,
    val links: List<SuggestedWikiLink>,
    val tags: List<SuggestedTag>
)

sealed class CopilotConnectionStatus {
    data object Idle : CopilotConnectionStatus()
    data object Testing : CopilotConnectionStatus()
    data class Connected(val summary: String) : CopilotConnectionStatus()
    data class Failed(val message: String) : CopilotConnectionStatus()
}

data class CopilotUiState(
    val config: CopilotConfig = CopilotConfig(),
    val sessions: List<CopilotSession> = emptyList(),
    val activeSessionId: String? = null,
    val hubAttachedNoteIds: List<String> = emptyList(),
    val sheetIncludeActiveNote: Boolean = true,
    val sheetAttachedNoteIds: List<String> = emptyList(),
    val sheetMessages: List<CopilotMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val draftActionResult: CopilotDraftActionResult? = null,
    val linkTagSuggestions: CopilotLinkTagSuggestions? = null,
    val connectionStatus: CopilotConnectionStatus = CopilotConnectionStatus.Idle,
    val showEditorSheet: Boolean = false
)
