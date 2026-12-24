package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.copilot.CopilotApplyMode
import com.example.data.copilot.CopilotContextNote
import com.example.data.copilot.CopilotDraftActionResult
import com.example.data.copilot.CopilotLinkTagSuggestions
import com.example.data.copilot.CopilotNoteAction
import com.example.data.copilot.CopilotProvider
import com.example.ui.state.VaultUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CopilotBottomSheet(
    state: VaultUiState,
    onToggleIncludeActiveNote: (Boolean) -> Unit,
    onToggleAttachedNote: (String) -> Unit,
    onSetAttachedNotes: (List<String>) -> Unit,
    onRunNoteAction: (CopilotNoteAction) -> Unit,
    onSuggestLinksAndTags: () -> Unit,
    onApplyDraftAction: (CopilotApplyMode) -> Unit,
    onDismissDraftAction: () -> Unit,
    onApplySuggestions: (links: List<String>, tags: List<String>, createMissingNotes: Boolean) -> Unit,
    onDismissSuggestions: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onClearConversation: () -> Unit,
    onCitationClick: (String) -> Unit,
    onSaveReplyAsNote: (String) -> Unit,
    onSaveConfiguration: (
        provider: CopilotProvider,
        baseUrl: String,
        modelName: String,
        apiKeyInput: String?,
        allowInsecureLocalHttp: Boolean
    ) -> Unit,
    onTestConnection: (
        provider: CopilotProvider,
        baseUrl: String,
        modelName: String,
        apiKeyInput: String?,
        allowInsecureLocalHttp: Boolean
    ) -> Unit,
    onClearKey: () -> Unit,
    onClearError: () -> Unit,
    onCopiedToast: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeNote = state.activeNote ?: return
    val copilot = state.copilot
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promptText by remember { mutableStateOf("") }
    var showAttachPicker by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val contextNotes = remember(
        activeNote.id,
        state.activeNoteContent,
        copilot.sheetIncludeActiveNote,
        copilot.sheetAttachedNoteIds,
        state.notes
    ) {
        buildList {
            if (copilot.sheetIncludeActiveNote) {
                add(
                    CopilotContextNote(
                        noteId = activeNote.id,
                        title = activeNote.title,
                        relativePath = activeNote.relativePath,
                        charCount = state.activeNoteContent.length
                    )
                )
            }
            val notesById = state.notes.associateBy { it.id }
            copilot.sheetAttachedNoteIds.forEach { id ->
                if (id != activeNote.id) {
                    notesById[id]?.let { n ->
                        add(
                            CopilotContextNote(
                                noteId = n.id,
                                title = n.title,
                                relativePath = n.relativePath,
                                charCount = (n.wordCount * 6).coerceAtLeast(n.excerpt.length)
                            )
                        )
                    }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EspressoSidebar,
        contentColor = ParchmentPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Sheet Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = AmberPrimary)
                    Column {
                        Text(
                            text = "Note Copilot",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ParchmentPrimary
                        )
                        Text(
                            text = "${copilot.config.provider.label} · ${copilot.config.modelName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TaupeSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (copilot.sheetMessages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearConversation,
                            modifier = Modifier.testTag("copilot_sheet_clear_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear chat", tint = TaupeSecondary)
                        }
                    }
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.testTag("copilot_sheet_settings_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Copilot provider settings", tint = AmberPrimary)
                    }
                }
            }

            if (copilot.isGenerating) {
                LinearProgressIndicator(
                    color = AmberPrimary,
                    trackColor = EspressoCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            // Scrollable Body
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (!copilot.config.isReadyToRun) {
                    CopilotSetupBanner(
                        config = copilot.config,
                        onOpenSettings = { showSettingsDialog = true }
                    )
                }

                copilot.errorMessage?.let { err ->
                    CopilotErrorCard(
                        message = err,
                        onOpenSettings = { showSettingsDialog = true },
                        onDismiss = onClearError
                    )
                }

                CopilotContextStrip(
                    contextNotes = contextNotes,
                    activeNoteIncluded = copilot.sheetIncludeActiveNote,
                    activeNoteTitle = activeNote.title,
                    onToggleActiveNote = onToggleIncludeActiveNote,
                    onRemoveAttachedNote = { id -> onToggleAttachedNote(id) },
                    onOpenAttachPicker = { showAttachPicker = true }
                )

                // Quick Writing & Graph Actions
                Text(
                    text = "NOTE ACTIONS",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = UmberMuted
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    CopilotNoteAction.entries.forEach { action ->
                        FilterChip(
                            selected = copilot.draftActionResult?.action == action,
                            onClick = { onRunNoteAction(action) },
                            enabled = !copilot.isGenerating && copilot.config.isReadyToRun,
                            leadingIcon = {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text(action.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberContainer,
                                selectedLabelColor = AmberGlow,
                                containerColor = EspressoElevated,
                                labelColor = ParchmentPrimary,
                                iconColor = AmberPrimary
                            ),
                            border = null,
                            modifier = Modifier.testTag("copilot_action_${action.name}")
                        )
                    }
                    FilterChip(
                        selected = copilot.linkTagSuggestions != null,
                        onClick = onSuggestLinksAndTags,
                        enabled = !copilot.isGenerating && copilot.config.isReadyToRun,
                        leadingIcon = {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = { Text("Suggest Links & Tags") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CopperContainer,
                            selectedLabelColor = CopperSecondary,
                            containerColor = EspressoElevated,
                            labelColor = ParchmentPrimary,
                            iconColor = CopperSecondary
                        ),
                        border = null,
                        modifier = Modifier.testTag("copilot_action_suggest_links")
                    )
                }

                // Draft Action Preview Card (Summarize / Rewrite / Expand)
                AnimatedVisibility(visible = copilot.draftActionResult != null) {
                    copilot.draftActionResult?.let { draft ->
                        DraftActionPreviewCard(
                            draft = draft,
                            onInsertAppend = { onApplyDraftAction(CopilotApplyMode.APPEND) },
                            onReplaceNote = { onApplyDraftAction(CopilotApplyMode.REPLACE) },
                            onDismiss = onDismissDraftAction
                        )
                    }
                }

                // Link & Tag Suggestions Card
                AnimatedVisibility(visible = copilot.linkTagSuggestions != null) {
                    copilot.linkTagSuggestions?.let { suggestions ->
                        LinkTagSuggestionCard(
                            suggestions = suggestions,
                            onApply = onApplySuggestions,
                            onDismiss = onDismissSuggestions
                        )
                    }
                }

                // In-Note Q&A Thread
                if (copilot.sheetMessages.isNotEmpty()) {
                    HorizontalDivider(color = EspressoHairline)
                    Text(
                        text = "NOTE Q&A",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = UmberMuted
                    )
                    copilot.sheetMessages.forEach { msg ->
                        CopilotMessageBubble(
                            message = msg,
                            onCitationClick = { title ->
                                onDismiss()
                                onCitationClick(title)
                            },
                            onSaveAsNote = { text ->
                                onDismiss()
                                onSaveReplyAsNote(text)
                            },
                            onCopied = onCopiedToast
                        )
                    }
                }
            }

            // Composer Bar
            CopilotComposerBar(
                promptText = promptText,
                onPromptChange = { promptText = it },
                isGenerating = copilot.isGenerating,
                enabled = copilot.config.isReadyToRun,
                placeholder = if (copilot.config.isReadyToRun) {
                    "Ask about \"${activeNote.title}\"…"
                } else {
                    "Configure API key above first…"
                },
                onSend = {
                    val toSend = promptText
                    promptText = ""
                    onSendPrompt(toSend)
                },
                onStop = onStopGeneration
            )
        }
    }

    if (showAttachPicker) {
        CopilotContextPickerDialog(
            allNotes = state.notes,
            selectedNoteIds = copilot.sheetAttachedNoteIds,
            excludeNoteId = activeNote.id,
            onConfirmSelection = onSetAttachedNotes,
            onDismiss = { showAttachPicker = false }
        )
    }

    if (showSettingsDialog) {
        CopilotProviderSettingsDialog(
            config = copilot.config,
            connectionStatus = copilot.connectionStatus,
            onSave = onSaveConfiguration,
            onTestConnection = onTestConnection,
            onClearKey = onClearKey,
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
private fun DraftActionPreviewCard(
    draft: CopilotDraftActionResult,
    onInsertAppend: () -> Unit,
    onReplaceNote: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EspressoElevated)
            .border(1.dp, AmberPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("copilot_draft_preview_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${draft.action.label} Preview",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = AmberPrimary
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss preview", tint = TaupeSecondary, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            text = draft.generatedMarkdown,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
            color = ParchmentPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(EspressoCanvas)
                .padding(10.dp)
        )
        Text(
            text = "Applying automatically saves a Pre-Copilot snapshot to Version History.",
            style = MaterialTheme.typography.labelSmall,
            color = UmberMuted
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onInsertAppend,
                modifier = Modifier.weight(1f).testTag("copilot_apply_append_button")
            ) {
                Text("Insert at End", color = ParchmentPrimary)
            }
            Button(
                onClick = onReplaceNote,
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                modifier = Modifier.weight(1f).testTag("copilot_apply_replace_button")
            ) {
                Text("Replace Note")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkTagSuggestionCard(
    suggestions: CopilotLinkTagSuggestions,
    onApply: (links: List<String>, tags: List<String>, createMissingNotes: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedLinks = remember(suggestions) {
        mutableStateListOf<String>().apply {
            addAll(suggestions.links.map { it.targetTitle })
        }
    }
    val selectedTags = remember(suggestions) {
        mutableStateListOf<String>().apply {
            addAll(suggestions.tags.map { it.tag })
        }
    }
    var createMissingNotes by remember(suggestions) { mutableStateOf(false) }
    val hasNewLinks = suggestions.links.any { !it.existsInVault && it.targetTitle in selectedLinks }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EspressoElevated)
            .border(1.dp, CopperSecondary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("copilot_suggestions_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Suggested Links & Tags",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = CopperSecondary
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss suggestions", tint = TaupeSecondary, modifier = Modifier.size(16.dp))
            }
        }

        if (suggestions.links.isNotEmpty()) {
            Text("WIKILINKS", style = MaterialTheme.typography.labelSmall, color = UmberMuted)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.links.forEach { item ->
                    val checked = item.targetTitle in selectedLinks
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (checked) AmberContainer.copy(alpha = 0.55f) else EspressoCanvas)
                            .clickable {
                                if (checked) selectedLinks.remove(item.targetTitle)
                                else selectedLinks.add(item.targetTitle)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked) {
                                    if (item.targetTitle !in selectedLinks) selectedLinks.add(item.targetTitle)
                                } else {
                                    selectedLinks.remove(item.targetTitle)
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = AmberPrimary, checkmarkColor = OnAmber)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "[[${item.targetTitle}]]",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ParchmentPrimary
                                )
                                Text(
                                    text = if (item.existsInVault) "In Vault" else "New",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.existsInVault) SageSuccess else CopperSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (item.existsInVault) SageContainer else CopperContainer)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (item.reason.isNotBlank()) {
                                Text(
                                    text = item.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TaupeSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (suggestions.tags.isNotEmpty()) {
            Text("TAGS", style = MaterialTheme.typography.labelSmall, color = UmberMuted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.tags.forEach { tagItem ->
                    val selected = tagItem.tag in selectedTags
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected) selectedTags.remove(tagItem.tag)
                            else selectedTags.add(tagItem.tag)
                        },
                        label = {
                            Text(
                                text = "#${tagItem.tag}" + if (tagItem.existsInVault) "" else " (new)"
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberContainer,
                            selectedLabelColor = AmberGlow,
                            containerColor = EspressoCanvas,
                            labelColor = TaupeSecondary
                        ),
                        border = null
                    )
                }
            }
        }

        if (hasNewLinks) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { createMissingNotes = !createMissingNotes }
                    .padding(vertical = 2.dp)
            ) {
                Checkbox(
                    checked = createMissingNotes,
                    onCheckedChange = { createMissingNotes = it },
                    colors = CheckboxDefaults.colors(checkedColor = AmberPrimary, checkmarkColor = OnAmber)
                )
                Text(
                    text = "Also create stub .md notes for \"New\" links",
                    style = MaterialTheme.typography.bodySmall,
                    color = TaupeSecondary
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text("Cancel", color = TaupeSecondary)
            }
            Button(
                onClick = {
                    onApply(selectedLinks.toList(), selectedTags.toList(), createMissingNotes)
                },
                enabled = selectedLinks.isNotEmpty() || selectedTags.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                modifier = Modifier.weight(1.5f).testTag("copilot_apply_suggestions_button")
            ) {
                Text("Apply (${selectedLinks.size + selectedTags.size})")
            }
        }
    }
}
