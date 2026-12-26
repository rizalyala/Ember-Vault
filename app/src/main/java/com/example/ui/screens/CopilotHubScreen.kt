package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.copilot.CopilotContextNote
import com.example.data.copilot.CopilotProvider
import com.example.ui.components.CopilotComposerBar
import com.example.ui.components.CopilotContextPickerDialog
import com.example.ui.components.CopilotContextStrip
import com.example.ui.components.CopilotErrorCard
import com.example.ui.components.CopilotMessageBubble
import com.example.ui.components.CopilotProviderSettingsDialog
import com.example.ui.components.CopilotSetupBanner
import com.example.ui.state.VaultUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopilotHubScreen(
    state: VaultUiState,
    showMenuButton: Boolean,
    isRightSidebarOpen: Boolean = false,
    onOpenDrawer: () -> Unit,
    onToggleRightSidebar: () -> Unit = {},
    onNewSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onToggleAttachedNote: (String) -> Unit,
    onSetAttachedNotes: (List<String>) -> Unit,
    onSendPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onCitationClick: (String) -> Unit,
    onSaveReplyAsNote: (String) -> Unit,
    onSaveConfiguration: (
        provider: CopilotProvider,
        modelName: String,
        apiKeyInput: String?
    ) -> Unit,
    onVerifyAndLoadModels: (
        provider: CopilotProvider,
        apiKeyInput: String?,
        preferredModelName: String?
    ) -> Unit,
    onClearKey: () -> Unit,
    onClearError: () -> Unit,
    onCopiedToast: () -> Unit,
    modifier: Modifier = Modifier
) {
    val assistant = state.copilot
    val activeSession = remember(assistant.sessions, assistant.activeSessionId) {
        assistant.sessions.firstOrNull { it.id == assistant.activeSessionId }
    }
    var promptText by remember { mutableStateOf("") }
    var showAttachPicker by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val attachedContextNotes = remember(assistant.hubAttachedNoteIds, state.notes) {
        val byId = state.notes.associateBy { it.id }
        assistant.hubAttachedNoteIds.mapNotNull { id ->
            byId[id]?.let { note ->
                CopilotContextNote(
                    noteId = note.id,
                    title = note.title,
                    relativePath = note.relativePath,
                    charCount = (note.wordCount * 6).coerceAtLeast(note.excerpt.length)
                )
            }
        }
    }

    val messages = activeSession?.messages.orEmpty()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
            .navigationBarsPadding()
            .imePadding()
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "Vault Assistant",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ParchmentPrimary
                    )
                    Text(
                        text = "${assistant.config.provider.label} · ${assistant.config.modelName}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TaupeSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            navigationIcon = {
                if (showMenuButton) {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = ParchmentPrimary
                        )
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = onNewSession,
                    modifier = Modifier.testTag("copilot_hub_new_thread_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddComment,
                        contentDescription = "New Assistant thread",
                        tint = AmberPrimary
                    )
                }
                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier.testTag("copilot_hub_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Assistant API key and model settings",
                        tint = TaupeSecondary
                    )
                }
                IconButton(
                    onClick = onToggleRightSidebar,
                    modifier = Modifier.testTag("copilot_hub_toggle_context_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewSidebar,
                        contentDescription = stringResource(R.string.cd_open_context_sidebar),
                        tint = if (isRightSidebarOpen) AmberPrimary else TaupeSecondary
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EspressoCanvas)
        )

        if (assistant.isGenerating) {
            LinearProgressIndicator(
                color = AmberPrimary,
                trackColor = EspressoCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        if (assistant.sessions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EspressoSidebar)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                assistant.sessions.forEach { session ->
                    val selected = session.id == assistant.activeSessionId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) AmberContainer else EspressoCard)
                            .border(
                                1.dp,
                                if (selected) AmberPrimary.copy(alpha = 0.4f) else EspressoHairline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { onSelectSession(session.id) }
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) AmberGlow else TaupeSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 160.dp)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onDeleteSession(session.id) }
                                .padding(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Delete thread",
                                tint = UmberMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = EspressoHairline)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))

                if (!assistant.config.isReadyToRun) {
                    CopilotSetupBanner(
                        onOpenSettings = { showSettingsDialog = true },
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                assistant.errorMessage?.let { err ->
                    CopilotErrorCard(
                        message = err,
                        onOpenSettings = { showSettingsDialog = true },
                        onDismiss = onClearError,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                CopilotContextStrip(
                    contextNotes = attachedContextNotes,
                    activeNoteIncluded = null,
                    activeNoteTitle = null,
                    onToggleActiveNote = null,
                    onRemoveAttachedNote = onToggleAttachedNote,
                    onOpenAttachPicker = { showAttachPicker = true }
                )

                Spacer(Modifier.height(10.dp))

                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = AmberPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Private, Context-Scoped Assistant",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ParchmentPrimary
                            )
                            Text(
                                text = "Attach specific vault notes above to synthesize, compare ideas, or ask questions. Unselected notes stay 100% offline on your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TaupeSecondary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            CopilotMessageBubble(
                                message = msg,
                                onCitationClick = onCitationClick,
                                onSaveAsNote = onSaveReplyAsNote,
                                onCopied = onCopiedToast
                            )
                        }
                    }
                }

                CopilotComposerBar(
                    promptText = promptText,
                    onPromptChange = { promptText = it },
                    isGenerating = assistant.isGenerating,
                    enabled = assistant.config.isReadyToRun,
                    placeholder = if (attachedContextNotes.isEmpty()) {
                        "Ask Assistant (or attach notes above)…"
                    } else {
                        "Ask across ${attachedContextNotes.size} attached note(s)…"
                    },
                    onSend = {
                        val toSend = promptText
                        promptText = ""
                        onSendPrompt(toSend)
                    },
                    onStop = onStopGeneration,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
                )
            }
        }
    }

    if (showAttachPicker) {
        CopilotContextPickerDialog(
            allNotes = state.notes,
            selectedNoteIds = assistant.hubAttachedNoteIds,
            onConfirmSelection = onSetAttachedNotes,
            onDismiss = { showAttachPicker = false }
        )
    }

    if (showSettingsDialog) {
        CopilotProviderSettingsDialog(
            config = assistant.config,
            availableModels = assistant.availableModels,
            isFetchingModels = assistant.isFetchingModels,
            connectionStatus = assistant.connectionStatus,
            onSave = onSaveConfiguration,
            onVerifyAndLoadModels = onVerifyAndLoadModels,
            onClearKey = onClearKey,
            onDismiss = { showSettingsDialog = false }
        )
    }
}
