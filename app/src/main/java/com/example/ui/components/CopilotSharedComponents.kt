package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.copilot.CopilotConfig
import com.example.data.copilot.CopilotConnectionStatus
import com.example.data.copilot.CopilotContextNote
import com.example.data.copilot.CopilotMessage
import com.example.data.copilot.CopilotMessageRole
import com.example.data.copilot.CopilotProvider
import com.example.data.local.NoteEntity
import com.example.data.parser.MarkdownParser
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
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

@Composable
fun copilotFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AmberPrimary,
    unfocusedBorderColor = EspressoHairline,
    focusedLabelColor = AmberPrimary,
    unfocusedLabelColor = TaupeSecondary,
    focusedTextColor = ParchmentPrimary,
    unfocusedTextColor = ParchmentPrimary,
    cursorColor = AmberPrimary
)

@Composable
fun CopilotSetupBanner(
    config: CopilotConfig,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EspressoCard)
            .border(1.dp, EspressoHairline, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Key, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
            Text(
                text = "Bring Your Own API Key",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = ParchmentPrimary
            )
        }
        Text(
            text = "Add your ${config.provider.label} or OpenAI-compatible API key to chat with selected notes, summarize drafts, and suggest [[wikilinks]]. Your key is encrypted locally on-device.",
            style = MaterialTheme.typography.bodySmall,
            color = TaupeSecondary
        )
        Button(
            onClick = onOpenSettings,
            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("copilot_open_key_setup_button")
        ) {
            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Configure Provider & Key")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopilotContextStrip(
    contextNotes: List<CopilotContextNote>,
    activeNoteIncluded: Boolean?,
    activeNoteTitle: String?,
    onToggleActiveNote: ((Boolean) -> Unit)?,
    onRemoveAttachedNote: (String) -> Unit,
    onOpenAttachPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalChars = contextNotes.sumOf { it.charCount }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EspressoCanvas)
            .border(1.dp, EspressoHairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (contextNotes.isEmpty()) {
                    "PRIVACY CONTEXT · NO NOTES ATTACHED"
                } else {
                    "SENDING ${contextNotes.size} NOTE(S) · ~${formatCharBudget(totalChars)}"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp
                ),
                color = if (contextNotes.isEmpty()) UmberMuted else SageSuccess
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (activeNoteTitle != null && activeNoteIncluded != null && onToggleActiveNote != null) {
                FilterChip(
                    selected = activeNoteIncluded,
                    onClick = { onToggleActiveNote(!activeNoteIncluded) },
                    label = {
                        Text(
                            text = if (activeNoteIncluded) "Active: $activeNoteTitle" else "+ Include $activeNoteTitle",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberContainer,
                        selectedLabelColor = AmberGlow,
                        containerColor = EspressoCard,
                        labelColor = TaupeSecondary
                    ),
                    border = null,
                    modifier = Modifier.testTag("copilot_toggle_active_context_chip")
                )
            }

            contextNotes
                .filter { it.title != activeNoteTitle || onToggleActiveNote == null }
                .forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(AmberContainer)
                            .clickable { onRemoveAttachedNote(item.noteId) }
                            .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove ${item.title} from Copilot context",
                            tint = AmberGlow,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

            FilterChip(
                selected = false,
                onClick = onOpenAttachPicker,
                leadingIcon = {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Attach Note") },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = EspressoCard,
                    labelColor = ParchmentPrimary,
                    iconColor = AmberPrimary
                ),
                border = null,
                modifier = Modifier.testTag("copilot_attach_note_button")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopilotMessageBubble(
    message: CopilotMessage,
    onCitationClick: (String) -> Unit,
    onSaveAsNote: (String) -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val isUser = message.role == CopilotMessageRole.USER
    val citedTitles = remember(message.content, isUser) {
        if (isUser) emptyList()
        else MarkdownParser.parse(message.content).links.map { it.rawTitle }.distinct()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isUser) EspressoCard else EspressoElevated)
            .border(1.dp, EspressoHairline, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!isUser) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = AmberPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (isUser) "You" else "Copilot",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isUser) TaupeSecondary else AmberPrimary
                )
            }
            if (!isUser) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(message.content))
                            onCopied()
                        },
                        modifier = Modifier.testTag("copilot_copy_reply_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy Copilot reply",
                            tint = TaupeSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { onSaveAsNote(message.content) },
                        modifier = Modifier.testTag("copilot_save_reply_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.NoteAdd,
                            contentDescription = "Save Copilot reply as note",
                            tint = AmberPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        if (isUser && message.contextTitles.isNotEmpty()) {
            Text(
                text = "Context: ${message.contextTitles.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = UmberMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = message.content,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            color = ParchmentPrimary
        )

        if (citedTitles.isNotEmpty()) {
            HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(vertical = 2.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                citedTitles.forEach { title ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CopperContainer)
                            .clickable { onCitationClick(title) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "[[$title]]",
                            style = MaterialTheme.typography.labelMedium,
                            color = CopperSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CopilotComposerBar(
    promptText: String,
    onPromptChange: (String) -> Unit,
    isGenerating: Boolean,
    enabled: Boolean,
    placeholder: String,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EspressoElevated)
            .border(1.dp, EspressoHairline, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Box(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
            if (promptText.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = UmberMuted
                )
            }
            BasicTextField(
                value = promptText,
                onValueChange = onPromptChange,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = ParchmentPrimary),
                cursorBrush = SolidColor(AmberPrimary),
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copilot_prompt_input")
            )
        }
        if (isGenerating) {
            IconButton(
                onClick = onStop,
                modifier = Modifier.testTag("copilot_stop_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Stop,
                    contentDescription = stringResource(R.string.cd_copilot_stop),
                    tint = TerracottaError
                )
            }
        } else {
            IconButton(
                onClick = onSend,
                enabled = enabled && promptText.isNotBlank(),
                modifier = Modifier.testTag("copilot_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.cd_copilot_send),
                    tint = if (enabled && promptText.isNotBlank()) AmberPrimary else UmberMuted.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
fun CopilotErrorCard(
    message: String,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TerracottaContainer)
            .border(1.dp, TerracottaError.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = TerracottaError, modifier = Modifier.size(18.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = TaupeSecondary, modifier = Modifier.size(16.dp))
            }
        }
        TextButton(onClick = onOpenSettings) {
            Text("Check Provider & Key Settings", color = TerracottaError)
        }
    }
}

@Composable
fun CopilotContextPickerDialog(
    allNotes: List<NoteEntity>,
    selectedNoteIds: List<String>,
    excludeNoteId: String? = null,
    onConfirmSelection: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val draftSelection = remember(selectedNoteIds) {
        mutableStateListOf<String>().apply { addAll(selectedNoteIds) }
    }
    val candidates = remember(allNotes, query, excludeNoteId) {
        val q = query.trim().lowercase()
        allNotes.filter { note ->
            note.id != excludeNoteId && (
                q.isEmpty() ||
                    note.title.lowercase().contains(q) ||
                    note.folderPath.lowercase().contains(q)
                )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoElevated,
        title = {
            Column {
                Text(
                    text = "Attach Context Notes",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary
                )
                Text(
                    text = "Only checked notes are shared with your AI provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TaupeSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter notes…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = UmberMuted) },
                    singleLine = true,
                    colors = copilotFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    items(candidates, key = { it.id }) { note ->
                        val checked = note.id in draftSelection
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (checked) draftSelection.remove(note.id)
                                    else draftSelection.add(note.id)
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (note.id !in draftSelection) draftSelection.add(note.id)
                                    } else {
                                        draftSelection.remove(note.id)
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = AmberPrimary,
                                    checkmarkColor = OnAmber,
                                    uncheckedColor = UmberMuted
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ParchmentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (note.folderPath.isNotEmpty()) append("${note.folderPath} · ")
                                        append("${note.wordCount} words")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = UmberMuted
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmSelection(draftSelection.toList())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                modifier = Modifier.testTag("copilot_picker_confirm_button")
            ) {
                Text("Attach (${draftSelection.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopilotProviderSettingsDialog(
    config: CopilotConfig,
    connectionStatus: CopilotConnectionStatus,
    onSave: (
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
    onDismiss: () -> Unit
) {
    var selectedProvider by remember(config.provider) { mutableStateOf(config.provider) }
    var baseUrl by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }
    var modelName by remember(config.modelName) { mutableStateOf(config.modelName) }
    var apiKeyInput by remember { mutableStateOf("") }
    var revealKey by remember { mutableStateOf(false) }
    var allowLocalHttp by remember(config.allowInsecureLocalHttp) { mutableStateOf(config.allowInsecureLocalHttp) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoElevated,
        title = {
            Column {
                Text(
                    text = "Copilot BYOK Settings",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary
                )
                Text(
                    text = "Keys are encrypted locally via Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TaupeSecondary
                )
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 420.dp)
            ) {
                item {
                    Text("PROVIDER", style = MaterialTheme.typography.labelSmall, color = UmberMuted)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CopilotProvider.entries.forEach { p ->
                            FilterChip(
                                selected = selectedProvider == p,
                                onClick = {
                                    selectedProvider = p
                                    baseUrl = p.defaultBaseUrl
                                    modelName = p.defaultModel
                                    if (p == CopilotProvider.CUSTOM) allowLocalHttp = true
                                },
                                label = { Text(p.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberContainer,
                                    selectedLabelColor = AmberGlow,
                                    containerColor = EspressoCanvas,
                                    labelColor = TaupeSecondary
                                ),
                                border = null,
                                modifier = Modifier.testTag("copilot_provider_${p.name}")
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        colors = copilotFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("copilot_base_url_input")
                    )
                }

                item {
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        colors = copilotFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("copilot_model_input")
                    )
                }

                item {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = {
                            Text(
                                if (config.hasStoredKey) "API Key (leave blank to keep existing)"
                                else "API Key (${selectedProvider.keyHint})"
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { revealKey = !revealKey }) {
                                Icon(
                                    imageVector = if (revealKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (revealKey) "Hide API key" else "Reveal API key",
                                    tint = TaupeSecondary
                                )
                            }
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        colors = copilotFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("copilot_api_key_input")
                    )
                    if (config.hasStoredKey) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            Text(
                                text = "Encrypted key saved on device",
                                style = MaterialTheme.typography.labelSmall,
                                color = SageSuccess
                            )
                            TextButton(onClick = {
                                apiKeyInput = ""
                                onClearKey()
                            }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = TerracottaError, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear Key", color = TerracottaError)
                            }
                        }
                    }
                }

                if (selectedProvider == CopilotProvider.CUSTOM) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow Local HTTP", style = MaterialTheme.typography.bodySmall, color = ParchmentPrimary)
                                Text(
                                    "Permits http:// for localhost or LAN Ollama servers.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = UmberMuted
                                )
                            }
                            Switch(
                                checked = allowLocalHttp,
                                onCheckedChange = { allowLocalHttp = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = OnAmber, checkedTrackColor = AmberPrimary)
                            )
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            onTestConnection(
                                selectedProvider,
                                baseUrl,
                                modelName,
                                apiKeyInput.takeIf { it.isNotBlank() },
                                allowLocalHttp
                            )
                        },
                        enabled = connectionStatus !is CopilotConnectionStatus.Testing,
                        modifier = Modifier.fillMaxWidth().testTag("copilot_test_connection_button")
                    ) {
                        if (connectionStatus is CopilotConnectionStatus.Testing) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = AmberPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Testing connection…", color = ParchmentPrimary)
                        } else {
                            Text("Test Connection", color = ParchmentPrimary)
                        }
                    }

                    AnimatedVisibility(visible = connectionStatus !is CopilotConnectionStatus.Idle && connectionStatus !is CopilotConnectionStatus.Testing) {
                        when (connectionStatus) {
                            is CopilotConnectionStatus.Connected -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SageContainer)
                                        .padding(10.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(16.dp))
                                    Text(connectionStatus.summary, style = MaterialTheme.typography.labelMedium, color = SageSuccess)
                                }
                            }
                            is CopilotConnectionStatus.Failed -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(TerracottaContainer)
                                        .padding(10.dp)
                                ) {
                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = TerracottaError, modifier = Modifier.size(16.dp))
                                    Text(connectionStatus.message, style = MaterialTheme.typography.labelSmall, color = TerracottaError)
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedProvider,
                        baseUrl,
                        modelName,
                        apiKeyInput.takeIf { it.isNotBlank() },
                        allowLocalHttp
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                modifier = Modifier.testTag("copilot_save_settings_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TaupeSecondary)
            }
        }
    )
}

private fun formatCharBudget(chars: Int): String {
    return if (chars >= 1000) String.format(java.util.Locale.US, "%.1fk chars", chars / 1000f)
    else "$chars chars"
}
