package com.example.ui.viewmodel

import com.example.data.copilot.AssistantModelsResult
import com.example.data.copilot.CopilotApiClient
import com.example.data.copilot.CopilotApiResult
import com.example.data.copilot.CopilotApplyMode
import com.example.data.copilot.CopilotConnectionStatus
import com.example.data.copilot.CopilotDraftActionResult
import com.example.data.copilot.CopilotKeyStore
import com.example.data.copilot.CopilotMessage
import com.example.data.copilot.CopilotMessageRole
import com.example.data.copilot.CopilotNoteAction
import com.example.data.copilot.CopilotPromptBuilder
import com.example.data.copilot.CopilotProvider
import com.example.data.copilot.CopilotSession
import com.example.data.copilot.CopilotSessionStorage
import com.example.data.copilot.CopilotTurn
import com.example.data.local.NoteEntity
import com.example.data.parser.MarkdownParser
import com.example.data.repository.VaultRepository
import com.example.data.storage.HistoryManager
import com.example.data.storage.SnapshotReason
import com.example.ui.state.EditorMode
import com.example.ui.state.VaultUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class CopilotCoordinator(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<VaultUiState>,
    private val keyStore: CopilotKeyStore,
    private val apiClient: CopilotApiClient,
    private val sessionStorage: CopilotSessionStorage,
    private val vaultRepo: VaultRepository,
    private val historyManager: HistoryManager,
    private val flushPendingSaveNow: suspend () -> Unit,
    private val onNoteContentApplied: suspend (NoteEntity, String) -> Unit,
    private val onOpenNote: (NoteEntity, EditorMode) -> Unit,
    private val postMessage: (String) -> Unit
) {
    private var generationJob: Job? = null

    fun start() {
        scope.launch {
            val savedSessions = sessionStorage.listSessions()
            val firstSession = savedSessions.firstOrNull()
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        sessions = savedSessions,
                        activeSessionId = firstSession?.id,
                        hubAttachedNoteIds = firstSession?.attachedNoteIds.orEmpty()
                    )
                )
            }
        }
        scope.launch {
            keyStore.configFlow.collect { config ->
                uiState.update { state ->
                    val currentModels = state.copilot.availableModels
                    val refreshedModels = if (currentModels.any { it.id == config.modelName } &&
                        currentModels.any { it.isLiveFetched }
                    ) {
                        currentModels
                    } else {
                        config.provider.curatedModels
                    }
                    state.copy(
                        copilot = state.copilot.copy(
                            config = config,
                            availableModels = refreshedModels
                        )
                    )
                }
            }
        }
    }

    fun openEditorSheet() {
        uiState.update { state ->
            state.copy(
                copilot = state.copilot.copy(
                    showEditorSheet = true,
                    errorMessage = null
                )
            )
        }
    }

    fun dismissEditorSheet() {
        uiState.update { state ->
            state.copy(copilot = state.copilot.copy(showEditorSheet = false))
        }
    }

    fun resetSheetForNoteChange() {
        uiState.update { state ->
            state.copy(
                copilot = state.copilot.copy(
                    draftActionResult = null,
                    linkTagSuggestions = null,
                    sheetMessages = emptyList(),
                    sheetIncludeActiveNote = true,
                    sheetAttachedNoteIds = emptyList(),
                    errorMessage = null
                )
            )
        }
    }

    fun toggleSheetIncludeActiveNote(include: Boolean) {
        uiState.update { state ->
            state.copy(copilot = state.copilot.copy(sheetIncludeActiveNote = include))
        }
    }

    fun toggleSheetAttachedNote(noteId: String) {
        uiState.update { state ->
            val current = state.copilot.sheetAttachedNoteIds
            val updated = if (noteId in current) current - noteId else current + noteId
            state.copy(copilot = state.copilot.copy(sheetAttachedNoteIds = updated))
        }
    }

    fun clearSheetConversation() {
        uiState.update { state ->
            state.copy(
                copilot = state.copilot.copy(
                    sheetMessages = emptyList(),
                    draftActionResult = null,
                    linkTagSuggestions = null,
                    errorMessage = null
                )
            )
        }
    }

    fun toggleHubAttachedNote(noteId: String) {
        uiState.update { state ->
            val current = state.copilot.hubAttachedNoteIds
            val updated = if (noteId in current) current - noteId else current + noteId
            state.copy(copilot = state.copilot.copy(hubAttachedNoteIds = updated))
        }
        persistActiveHubAttachments()
    }

    fun setHubAttachedNotes(noteIds: List<String>) {
        uiState.update { state ->
            state.copy(copilot = state.copilot.copy(hubAttachedNoteIds = noteIds.distinct()))
        }
        persistActiveHubAttachments()
    }

    private fun persistActiveHubAttachments() {
        val copilot = uiState.value.copilot
        val activeId = copilot.activeSessionId ?: return
        val session = copilot.sessions.firstOrNull { it.id == activeId } ?: return
        val updated = session.copy(
            attachedNoteIds = copilot.hubAttachedNoteIds,
            updatedAt = System.currentTimeMillis()
        )
        scope.launch {
            sessionStorage.saveSession(updated)
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        sessions = state.copilot.sessions.map { if (it.id == updated.id) updated else it }
                    )
                )
            }
        }
    }

    fun startNewSession() {
        val newSession = CopilotSession(
            id = UUID.randomUUID().toString(),
            title = "New Assistant Thread",
            attachedNoteIds = emptyList(),
            messages = emptyList()
        )
        scope.launch {
            sessionStorage.saveSession(newSession)
            val updatedSessions = listOf(newSession) + uiState.value.copilot.sessions
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        sessions = updatedSessions,
                        activeSessionId = newSession.id,
                        hubAttachedNoteIds = emptyList(),
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun selectSession(sessionId: String) {
        val found = uiState.value.copilot.sessions.firstOrNull { it.id == sessionId } ?: return
        val validIds = uiState.value.notes.map { it.id }.toSet()
        uiState.update { state ->
            state.copy(
                copilot = state.copilot.copy(
                    activeSessionId = found.id,
                    hubAttachedNoteIds = found.attachedNoteIds.filter { it in validIds },
                    errorMessage = null
                )
            )
        }
    }

    fun deleteSession(sessionId: String) {
        scope.launch {
            sessionStorage.deleteSession(sessionId)
            val remaining = uiState.value.copilot.sessions.filterNot { it.id == sessionId }
            val nextActive = if (uiState.value.copilot.activeSessionId == sessionId) {
                remaining.firstOrNull()
            } else {
                remaining.firstOrNull { it.id == uiState.value.copilot.activeSessionId }
            }
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        sessions = remaining,
                        activeSessionId = nextActive?.id,
                        hubAttachedNoteIds = nextActive?.attachedNoteIds.orEmpty()
                    )
                )
            }
        }
    }

    fun saveConfiguration(
        provider: CopilotProvider,
        modelName: String,
        apiKeyInput: String?
    ) {
        scope.launch {
            keyStore.saveConfiguration(
                provider = provider,
                modelName = modelName,
                apiKeyInput = apiKeyInput
            )
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        connectionStatus = CopilotConnectionStatus.Idle,
                        errorMessage = null
                    )
                )
            }
            postMessage("Saved ${provider.label} Assistant settings")
        }
    }

    fun clearApiKey() {
        scope.launch {
            keyStore.clearApiKey()
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        connectionStatus = CopilotConnectionStatus.Idle,
                        availableModels = state.copilot.config.provider.curatedModels
                    )
                )
            }
            postMessage("Cleared saved Assistant API key")
        }
    }

    fun verifyKeyAndLoadModels(
        provider: CopilotProvider,
        pendingKeyInput: String?,
        preferredModelName: String?
    ) {
        generationJob?.cancel()
        generationJob = scope.launch {
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        isFetchingModels = true,
                        connectionStatus = CopilotConnectionStatus.Testing,
                        errorMessage = null
                    )
                )
            }

            val trimmedInput = pendingKeyInput?.trim().orEmpty()
            val effectiveKey = trimmedInput.ifEmpty { keyStore.readApiKey().orEmpty() }
            if (effectiveKey.isEmpty()) {
                uiState.update { state ->
                    state.copy(
                        copilot = state.copilot.copy(
                            isFetchingModels = false,
                            connectionStatus = CopilotConnectionStatus.Failed("Paste your API key first to load models.")
                        )
                    )
                }
                return@launch
            }

            when (val res = apiClient.fetchAvailableModels(provider, effectiveKey)) {
                is AssistantModelsResult.Success -> {
                    val chosenModel = preferredModelName?.takeIf { candidate ->
                        res.models.any { it.id == candidate }
                    } ?: res.models.firstOrNull()?.id ?: provider.defaultModel

                    keyStore.saveConfiguration(
                        provider = provider,
                        modelName = chosenModel,
                        apiKeyInput = trimmedInput.takeIf { it.isNotEmpty() }
                    )

                    val summary = if (res.usedFallback) {
                        "Key saved · ${res.models.size} curated models ready"
                    } else {
                        "Verified · ${res.models.size} live models loaded"
                    }
                    uiState.update { state ->
                        state.copy(
                            copilot = state.copilot.copy(
                                isFetchingModels = false,
                                availableModels = res.models,
                                connectionStatus = CopilotConnectionStatus.Connected(summary)
                            )
                        )
                    }
                }
                is AssistantModelsResult.Error -> {
                    uiState.update { state ->
                        state.copy(
                            copilot = state.copilot.copy(
                                isFetchingModels = false,
                                connectionStatus = CopilotConnectionStatus.Failed(res.message)
                            )
                        )
                    }
                }
            }
        }
    }

    fun sendChatPrompt(prompt: String, fromEditorSheet: Boolean) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        generationJob?.cancel()
        generationJob = scope.launch {
            flushPendingSaveNow()
            val stateSnapshot = uiState.value
            val config = stateSnapshot.copilot.config
            val apiKey = keyStore.readApiKey()

            val contextPairs = collectScopedNotes(stateSnapshot, fromEditorSheet)
            val scopedContext = CopilotPromptBuilder.buildScopedContext(contextPairs)
            val systemInstruction = CopilotPromptBuilder.buildChatSystemInstruction(scopedContext)

            val userMsg = CopilotMessage(
                role = CopilotMessageRole.USER,
                content = cleanPrompt,
                contextTitles = scopedContext.includedTitles
            )

            val targetSession = if (!fromEditorSheet) {
                ensureHubSession(stateSnapshot, userMsg)
            } else null

            uiState.update { current ->
                if (fromEditorSheet) {
                    current.copy(
                        copilot = current.copilot.copy(
                            sheetMessages = current.copilot.sheetMessages + userMsg,
                            isGenerating = true,
                            errorMessage = null
                        )
                    )
                } else {
                    val updatedSession = targetSession!!.copy(
                        messages = targetSession.messages + userMsg,
                        attachedNoteIds = current.copilot.hubAttachedNoteIds,
                        updatedAt = System.currentTimeMillis()
                    )
                    current.copy(
                        copilot = current.copilot.copy(
                            sessions = upsertSessionList(current.copilot.sessions, updatedSession),
                            activeSessionId = updatedSession.id,
                            isGenerating = true,
                            errorMessage = null
                        )
                    )
                }
            }

            if (!fromEditorSheet && targetSession != null) {
                val updated = uiState.value.copilot.sessions.firstOrNull { it.id == targetSession.id }
                if (updated != null) sessionStorage.saveSession(updated)
            }

            val priorMessages = if (fromEditorSheet) {
                uiState.value.copilot.sheetMessages.dropLast(1)
            } else {
                uiState.value.copilot.sessions
                    .firstOrNull { it.id == targetSession?.id }
                    ?.messages?.dropLast(1)
                    .orEmpty()
            }

            val turns = buildList {
                priorMessages.takeLast(8).forEach { msg ->
                    add(CopilotTurn(msg.role, msg.content))
                }
                add(
                    CopilotTurn(
                        CopilotMessageRole.USER,
                        CopilotPromptBuilder.buildUserPromptWithContext(cleanPrompt, scopedContext)
                    )
                )
            }

            when (val result = apiClient.generateReply(config, apiKey, systemInstruction, turns)) {
                is CopilotApiResult.Success -> {
                    val assistantMsg = CopilotMessage(
                        role = CopilotMessageRole.ASSISTANT,
                        content = result.text,
                        contextTitles = scopedContext.includedTitles
                    )
                    if (fromEditorSheet) {
                        uiState.update { current ->
                            current.copy(
                                copilot = current.copilot.copy(
                                    sheetMessages = current.copilot.sheetMessages + assistantMsg,
                                    isGenerating = false
                                )
                            )
                        }
                    } else if (targetSession != null) {
                        val existing = uiState.value.copilot.sessions.firstOrNull { it.id == targetSession.id }
                            ?: targetSession
                        val updatedSession = existing.copy(
                            messages = existing.messages + assistantMsg,
                            updatedAt = System.currentTimeMillis()
                        )
                        sessionStorage.saveSession(updatedSession)
                        uiState.update { current ->
                            current.copy(
                                copilot = current.copilot.copy(
                                    sessions = upsertSessionList(current.copilot.sessions, updatedSession),
                                    isGenerating = false
                                )
                            )
                        }
                    }
                }
                is CopilotApiResult.Error -> {
                    uiState.update { current ->
                        current.copy(
                            copilot = current.copilot.copy(
                                isGenerating = false,
                                errorMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun runNoteAction(action: CopilotNoteAction) {
        val activeNote = uiState.value.activeNote ?: return
        generationJob?.cancel()
        generationJob = scope.launch {
            flushPendingSaveNow()
            val currentContent = uiState.value.activeNoteContent
            if (currentContent.isBlank()) {
                uiState.update { state ->
                    state.copy(
                        copilot = state.copilot.copy(
                            errorMessage = "Write a few lines in \"${activeNote.title}\" first before running ${action.label}."
                        )
                    )
                }
                return@launch
            }
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        isGenerating = true,
                        draftActionResult = null,
                        errorMessage = null
                    )
                )
            }
            val config = uiState.value.copilot.config
            val apiKey = keyStore.readApiKey()
            val (sys, userPrompt) = CopilotPromptBuilder.buildNoteActionPrompt(
                action = action,
                noteTitle = activeNote.title,
                noteContent = currentContent
            )
            when (
                val res = apiClient.generateReply(
                    config = config,
                    apiKey = apiKey,
                    systemInstruction = sys,
                    turns = listOf(CopilotTurn(CopilotMessageRole.USER, userPrompt))
                )
            ) {
                is CopilotApiResult.Success -> {
                    val cleaned = CopilotPromptBuilder.sanitizeSingleTurnResponse(res.text)
                    uiState.update { state ->
                        state.copy(
                            copilot = state.copilot.copy(
                                isGenerating = false,
                                draftActionResult = CopilotDraftActionResult(
                                    action = action,
                                    sourceNoteId = activeNote.id,
                                    sourceNoteTitle = activeNote.title,
                                    generatedMarkdown = cleaned
                                )
                            )
                        )
                    }
                }
                is CopilotApiResult.Error -> {
                    uiState.update { state ->
                        state.copy(
                            copilot = state.copilot.copy(
                                isGenerating = false,
                                errorMessage = res.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun requestLinkAndTagSuggestions() {
        val activeNote = uiState.value.activeNote ?: return
        generationJob?.cancel()
        generationJob = scope.launch {
            flushPendingSaveNow()
            val snapshotState = uiState.value
            val currentContent = snapshotState.activeNoteContent
            if (currentContent.isBlank()) {
                uiState.update { state ->
                    state.copy(
                        copilot = state.copilot.copy(
                            errorMessage = "Add some text to \"${activeNote.title}\" before requesting link & tag suggestions."
                        )
                    )
                }
                return@launch
            }
            uiState.update { state ->
                state.copy(
                    copilot = state.copilot.copy(
                        isGenerating = true,
                        linkTagSuggestions = null,
                        errorMessage = null
                    )
                )
            }

            val parsedActive = MarkdownParser.parse(currentContent)
            val alreadyLinkedNorm = parsedActive.links.map { it.normalizedTitle }.toSet()
            val alreadyTaggedNorm = parsedActive.tags.map { it.lowercase() }.toSet()
            val vaultTitles = snapshotState.notes.map { it.title }
            val vaultTitlesNorm = snapshotState.notes.map { it.normalizedTitle }.toSet()
            val vaultTags = snapshotState.tags.map { it.tag }
            val vaultTagsSet = vaultTags.map { it.lowercase() }.toSet()

            val (sys, userPrompt) = CopilotPromptBuilder.buildLinkTagSuggestionPrompt(
                noteTitle = activeNote.title,
                noteContent = currentContent,
                vaultTitles = vaultTitles,
                vaultTags = vaultTags,
                existingLinksNormalized = alreadyLinkedNorm,
                existingNoteTags = alreadyTaggedNorm
            )

            val config = snapshotState.copilot.config
            val apiKey = keyStore.readApiKey()
            when (
                val res = apiClient.generateReply(
                    config = config,
                    apiKey = apiKey,
                    systemInstruction = sys,
                    turns = listOf(CopilotTurn(CopilotMessageRole.USER, userPrompt)),
                    maxOutputTokens = 768
                )
            ) {
                is CopilotApiResult.Success -> {
                    val suggestions = CopilotPromptBuilder.parseLinkTagSuggestions(
                        rawResponse = res.text,
                        sourceNoteId = activeNote.id,
                        sourceNoteTitle = activeNote.title,
                        existingVaultTitlesNormalized = vaultTitlesNorm,
                        existingVaultTags = vaultTagsSet,
                        alreadyLinkedNormalized = alreadyLinkedNorm,
                        alreadyTaggedNormalized = alreadyTaggedNorm
                    )
                    val emptyMsg = if (suggestions.links.isEmpty() && suggestions.tags.isEmpty()) {
                        "No new [[wikilinks]] or #tags to suggest for this note."
                    } else null
                    uiState.update { state ->
                        state.copy(
                            copilot = state.copilot.copy(
                                isGenerating = false,
                                linkTagSuggestions = suggestions.takeIf { it.links.isNotEmpty() || it.tags.isNotEmpty() },
                                errorMessage = emptyMsg
                            )
                        )
                    }
                }
                is CopilotApiResult.Error -> {
                    uiState.update { state ->
                        state.copy(
                            copilot = state.copilot.copy(
                                isGenerating = false,
                                errorMessage = res.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun applyDraftAction(mode: CopilotApplyMode) {
        val draft = uiState.value.copilot.draftActionResult ?: return
        val activeNote = uiState.value.activeNote ?: return
        if (activeNote.id != draft.sourceNoteId) return

        scope.launch {
            flushPendingSaveNow()
            val currentContent = uiState.value.activeNoteContent
            historyManager.recordSnapshot(
                noteId = activeNote.id,
                content = currentContent,
                reason = SnapshotReason.PRE_COPILOT,
                force = true
            )
            val newContent = when (mode) {
                CopilotApplyMode.APPEND -> {
                    val prefix = if (currentContent.isBlank()) "" else currentContent.trimEnd() + "\n\n"
                    val header = if (draft.action == CopilotNoteAction.SUMMARIZE) "## Assistant Summary\n" else ""
                    "$prefix$header${draft.generatedMarkdown}\n"
                }
                CopilotApplyMode.REPLACE -> draft.generatedMarkdown + "\n"
            }
            onNoteContentApplied(activeNote, newContent)
            uiState.update { state ->
                state.copy(copilot = state.copilot.copy(draftActionResult = null))
            }
            postMessage(
                if (mode == CopilotApplyMode.REPLACE) {
                    "Replaced note (Pre-Assistant snapshot saved)"
                } else {
                    "Inserted ${draft.action.label.lowercase()} into \"${activeNote.title}\""
                }
            )
        }
    }

    fun applySuggestedLinksAndTags(
        selectedLinks: List<String>,
        selectedTags: List<String>,
        createMissingLinkedNotes: Boolean
    ) {
        val activeNote = uiState.value.activeNote ?: return
        if (selectedLinks.isEmpty() && selectedTags.isEmpty()) return

        scope.launch {
            flushPendingSaveNow()
            val currentContent = uiState.value.activeNoteContent
            historyManager.recordSnapshot(
                noteId = activeNote.id,
                content = currentContent,
                reason = SnapshotReason.PRE_COPILOT,
                force = true
            )

            if (createMissingLinkedNotes) {
                selectedLinks.forEach { linkTitle ->
                    if (vaultRepo.findNoteByTitle(linkTitle) == null) {
                        vaultRepo.createNote(
                            rawTitle = linkTitle,
                            folderPath = activeNote.folderPath,
                            initialContent = "# $linkTitle\n\nLinked from [[${activeNote.title}]].\n"
                        )
                    }
                }
            }

            val updatedContent = CopilotPromptBuilder.applyAcceptedLinksAndTags(
                content = currentContent,
                acceptedLinks = selectedLinks,
                acceptedTags = selectedTags
            )
            onNoteContentApplied(activeNote, updatedContent)
            uiState.update { state ->
                state.copy(copilot = state.copilot.copy(linkTagSuggestions = null))
            }
            postMessage("Applied ${selectedLinks.size} link(s) and ${selectedTags.size} tag(s)")
        }
    }

    fun saveReplyAsNote(markdown: String, suggestedTitle: String? = null) {
        if (markdown.isBlank()) return
        scope.launch {
            val cleanTitle = MarkdownParser.sanitizeFileName(
                suggestedTitle?.takeIf { it.isNotBlank() }
                    ?: markdown.lines()
                        .firstOrNull { it.isNotBlank() }
                        ?.removePrefix("#")?.trim()
                        ?.take(48)
                    ?: "Assistant Note"
            )
            val created = vaultRepo.createNote(
                rawTitle = cleanTitle,
                folderPath = "Inbox",
                initialContent = markdown.trimEnd() + "\n"
            )
            historyManager.recordSnapshot(created.id, markdown, SnapshotReason.AUTO, force = true)
            onOpenNote(created, EditorMode.PREVIEW)
            postMessage("Saved Assistant note \"${created.title}\" to Inbox")
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        uiState.update { state ->
            state.copy(
                copilot = state.copilot.copy(
                    isGenerating = false,
                    isFetchingModels = false,
                    connectionStatus = if (state.copilot.connectionStatus is CopilotConnectionStatus.Testing) {
                        CopilotConnectionStatus.Idle
                    } else state.copilot.connectionStatus
                )
            )
        }
    }

    fun dismissDraftAction() {
        uiState.update { state ->
            state.copy(copilot = state.copilot.copy(draftActionResult = null))
        }
    }

    fun dismissLinkTagSuggestions() {
        uiState.update { state ->
            state.copy(copilot = state.copilot.copy(linkTagSuggestions = null))
        }
    }

    fun clearError() {
        uiState.update { state ->
            state.copy(copilot = state.copilot.copy(errorMessage = null))
        }
    }

    private suspend fun collectScopedNotes(
        state: VaultUiState,
        fromEditorSheet: Boolean
    ): List<Pair<String, String>> {
        val notesById = state.notes.associateBy { it.id }
        val result = linkedMapOf<String, Pair<String, String>>()

        if (fromEditorSheet) {
            val active = state.activeNote
            if (active != null && state.copilot.sheetIncludeActiveNote) {
                result[active.id] = active.title to state.activeNoteContent
            }
            state.copilot.sheetAttachedNoteIds.forEach { id ->
                if (id !in result) {
                    val n = notesById[id]
                    if (n != null) {
                        result[id] = n.title to vaultRepo.readNoteContent(n.relativePath)
                    }
                }
            }
        } else {
            state.copilot.hubAttachedNoteIds.forEach { id ->
                val n = notesById[id]
                if (n != null) {
                    val content = if (state.activeNote?.id == id) {
                        state.activeNoteContent
                    } else {
                        vaultRepo.readNoteContent(n.relativePath)
                    }
                    result[id] = n.title to content
                }
            }
        }
        return result.values.toList()
    }

    private fun ensureHubSession(state: VaultUiState, firstMessage: CopilotMessage): CopilotSession {
        val activeId = state.copilot.activeSessionId
        val existing = state.copilot.sessions.firstOrNull { it.id == activeId }
        if (existing != null) {
            val updatedTitle = if (existing.messages.isEmpty()) {
                firstMessage.content.lines().firstOrNull().orEmpty().take(40).ifBlank { "Assistant Thread" }
            } else {
                existing.title
            }
            return existing.copy(title = updatedTitle)
        }
        return CopilotSession(
            id = UUID.randomUUID().toString(),
            title = firstMessage.content.lines().firstOrNull().orEmpty().take(40).ifBlank { "Assistant Thread" },
            attachedNoteIds = state.copilot.hubAttachedNoteIds,
            messages = emptyList()
        )
    }

    private fun upsertSessionList(list: List<CopilotSession>, updated: CopilotSession): List<CopilotSession> {
        val filtered = list.filterNot { it.id == updated.id }
        return listOf(updated) + filtered
    }
}
