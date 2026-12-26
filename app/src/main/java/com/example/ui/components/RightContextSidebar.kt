package com.example.ui.components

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.copilot.CopilotNoteAction
import com.example.data.local.BacklinkRow
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.repository.UnlinkedMention
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RightContextSidebarContent(
    state: VaultUiState,
    allLinks: List<NoteLinkEntity>,
    activeSnippetsCount: Int,
    outgoingLinks: List<NoteLinkEntity>,
    backlinks: List<BacklinkRow>,
    unlinkedMentions: List<UnlinkedMention>,
    onClose: () -> Unit,
    onJumpToHeading: (OutlineHeading) -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onOpenNoteId: (String) -> Unit,
    onOpenOrCreateTitle: (String) -> Unit,
    onConvertUnlinked: (String) -> Unit,
    onSelectTag: (String) -> Unit,
    onOpenAssistantForNote: () -> Unit,
    onRunAssistantAction: (CopilotNoteAction) -> Unit,
    onSuggestLinksAndTags: () -> Unit,
    onOpenAssistantHub: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeNote = state.activeNote
    val isInEditor = state.destination == WorkspaceDestination.EDITOR && activeNote != null

    val headings = remember(state.activeNoteContent, isInEditor) {
        if (isInEditor) extractMarkdownOutline(state.activeNoteContent) else emptyList()
    }
    val activeNoteTags = remember(state.noteTagsMap, activeNote?.id) {
        activeNote?.let { state.noteTagsMap[it.id].orEmpty().toList().sorted() }.orEmpty()
    }
    val pinnedNotes = remember(state.notes) {
        state.notes.filter { it.isPinned }.take(6)
    }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(308.dp)
            .border(width = 0.75.dp, color = EspressoHairline.copy(alpha = 0.4f))
            .testTag("right_context_sidebar"),
        color = EspressoSidebar
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Soft Context Panel Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isInEditor) "Note" else "Vault",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = AmberPrimary
                    )
                    Text(
                        text = if (isInEditor && activeNote != null) activeNote.title else "${state.notes.size} notes · ${allLinks.size} links",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = ParchmentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("right_sidebar_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_context_sidebar),
                        tint = TaupeSecondary
                    )
                }
            }

            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(2.dp)) }

                if (isInEditor) {
                    // 1. Outline
                    item(key = "ctx_outline_header") {
                        ContextSectionTitle("Outline (${headings.size})")
                    }
                    if (headings.isEmpty()) {
                        item(key = "ctx_outline_empty") {
                            ContextHintText("No headings yet")
                        }
                    } else {
                        items(headings, key = { "ctx_h_${it.charOffset}_${it.text}" }) { heading ->
                            val indent = ((heading.level - 1).coerceAtMost(3) * 12).dp
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EspressoCard.copy(alpha = 0.65f))
                                    .clickable { onJumpToHeading(heading) }
                                    .padding(start = 12.dp + indent, end = 12.dp, top = 10.dp, bottom = 10.dp)
                                    .testTag("right_ctx_heading_${heading.level}")
                            ) {
                                Text(
                                    text = "H${heading.level}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (heading.level <= 2) AmberPrimary else CopperSecondary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = heading.text,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (heading.level == 1) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = ParchmentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    item { HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f)) }

                    // 2. Connections
                    item(key = "ctx_links_header") {
                        ContextSectionTitle("Connections (${backlinks.size + outgoingLinks.size})")
                    }
                    if (backlinks.isEmpty() && outgoingLinks.isEmpty() && unlinkedMentions.isEmpty()) {
                        item(key = "ctx_links_empty") {
                            ContextHintText("No linked notes yet")
                        }
                    } else {
                        items(backlinks, key = { "ctx_bl_${it.sourceNoteId}_${it.targetRawTitle}" }) { row ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EspressoCard.copy(alpha = 0.65f))
                                    .clickable { onOpenNoteId(row.sourceNoteId) }
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Link, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = row.sourceTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ParchmentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (row.contextSnippet.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = row.contextSnippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaupeSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        items(outgoingLinks, key = { "ctx_out_${it.id}" }) { link ->
                            val resolved = link.targetNoteId != null
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EspressoCard.copy(alpha = 0.65f))
                                    .clickable {
                                        if (resolved) onOpenNoteId(link.targetNoteId)
                                        else onOpenOrCreateTitle(link.targetRawTitle)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (resolved) Icons.AutoMirrored.Filled.ArrowForward else Icons.Filled.LinkOff,
                                    contentDescription = null,
                                    tint = if (resolved) CopperSecondary else TerracottaError,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = link.targetRawTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (resolved) ParchmentPrimary else TerracottaError,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!resolved) {
                                    Text(
                                        text = "Create",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TerracottaError
                                    )
                                }
                            }
                        }

                        items(unlinkedMentions, key = { "ctx_un_${it.noteId}" }) { mention ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EspressoCard.copy(alpha = 0.65f))
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mention.noteTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ParchmentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Unlinked mention",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = UmberMuted
                                    )
                                }
                                TextButton(onClick = { onConvertUnlinked(mention.noteId) }) {
                                    Icon(Icons.Filled.AddLink, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Link", color = AmberPrimary)
                                }
                            }
                        }
                    }

                    item { HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f)) }

                    // 3. Tags
                    item(key = "ctx_tags_header") {
                        ContextSectionTitle("Tags (${activeNoteTags.size})")
                    }
                    item(key = "ctx_tags_flow") {
                        if (activeNoteTags.isEmpty()) {
                            ContextHintText("No tags yet")
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeNoteTags.forEach { tag ->
                                    TagContextChip(tag = tag, onClick = { onSelectTag(tag) })
                                }
                            }
                        }
                    }

                    item { HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f)) }

                    // 4. ASSISTANT FOR THIS NOTE
                    item(key = "ctx_assistant_note") {
                        AssistantContextCard(
                            isReady = state.copilot.config.isReadyToRun,
                            providerLabel = state.copilot.config.provider.label,
                            modelName = state.copilot.config.modelName,
                            isNoteMode = true,
                            onSummarize = { onRunAssistantAction(CopilotNoteAction.SUMMARIZE) },
                            onSuggestLinks = onSuggestLinksAndTags,
                            onOpenAssistant = onOpenAssistantForNote,
                            onOpenSettings = onOpenSettings
                        )
                    }
                } else {
                    // OVERVIEW CONTEXT MODE (when browsing Notes / Graph / Tags / Settings)
                    item(key = "ctx_vault_pulse") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ContextSectionTitle("Overview")
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MiniStatTile("Notes", state.notes.size.toString(), Modifier.weight(1f))
                                MiniStatTile("Links", allLinks.size.toString(), Modifier.weight(1f))
                                MiniStatTile("Tags", state.tags.size.toString(), Modifier.weight(1f))
                                MiniStatTile("CSS", activeSnippetsCount.toString(), Modifier.weight(1f))
                            }
                        }
                    }

                    if (activeNote != null) {
                        item(key = "ctx_resume_note") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ContextSectionTitle("Last opened")
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AmberContainer.copy(alpha = 0.6f))
                                        .clickable { onOpenNote(activeNote) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("right_ctx_resume_active_note")
                                ) {
                                    Icon(Icons.Filled.History, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = activeNote.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AmberGlow,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    item { HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f)) }

                    item(key = "ctx_pinned_header") {
                        ContextSectionTitle("Pinned (${pinnedNotes.size})")
                    }
                    if (pinnedNotes.isEmpty()) {
                        item(key = "ctx_pinned_empty") {
                            ContextHintText("No pinned notes yet")
                        }
                    } else {
                        items(pinnedNotes, key = { "ctx_pin_${it.id}" }) { note ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EspressoCard.copy(alpha = 0.65f))
                                    .clickable { onOpenNote(note) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Filled.PushPin, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    item { HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f)) }

                    item(key = "ctx_overview_tags_header") {
                        ContextSectionTitle("Top tags")
                    }
                    item(key = "ctx_overview_tags") {
                        if (state.tags.isEmpty()) {
                            ContextHintText("No tags yet")
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                state.tags.take(10).forEach { tagCount ->
                                    TagContextChip(
                                        tag = "${tagCount.tag} (${tagCount.count})",
                                        onClick = { onSelectTag(tagCount.tag) }
                                    )
                                }
                            }
                        }
                    }

                    item { HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f)) }

                    item(key = "ctx_assistant_overview") {
                        AssistantContextCard(
                            isReady = state.copilot.config.isReadyToRun,
                            providerLabel = state.copilot.config.provider.label,
                            modelName = state.copilot.config.modelName,
                            isNoteMode = false,
                            onSummarize = {},
                            onSuggestLinks = {},
                            onOpenAssistant = onOpenAssistantHub,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ContextSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold
        ),
        color = UmberMuted
    )
}

@Composable
private fun ContextHintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = UmberMuted
    )
}

@Composable
private fun MiniStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(EspressoCard.copy(alpha = 0.65f))
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = ParchmentPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = UmberMuted
        )
    }
}

@Composable
private fun TagContextChip(
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .background(AmberContainer.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(Icons.Filled.Tag, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(13.dp))
        Text(
            text = tag,
            style = MaterialTheme.typography.labelMedium,
            color = AmberGlow
        )
    }
}

@Composable
private fun AssistantContextCard(
    isReady: Boolean,
    providerLabel: String,
    modelName: String,
    isNoteMode: Boolean,
    onSummarize: () -> Unit,
    onSuggestLinks: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EspressoCard.copy(alpha = 0.7f))
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                Text(
                    text = "Assistant",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentPrimary
                )
            }
            Text(
                text = if (isReady) providerLabel else "Setup",
                style = MaterialTheme.typography.labelSmall,
                color = if (isReady) SageSuccess else AmberPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isReady) SageContainer else AmberContainer)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }

        if (isReady) {
            Text(
                text = modelName,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = UmberMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isNoteMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onSummarize,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("right_ctx_assistant_summarize")
                    ) {
                        Icon(Icons.Filled.Summarize, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Summarize", color = ParchmentPrimary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onSuggestLinks,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("right_ctx_assistant_links")
                    ) {
                        Icon(Icons.Filled.AddLink, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Links", color = ParchmentPrimary, maxLines = 1)
                    }
                }
            }
            Button(
                onClick = onOpenAssistant,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                modifier = Modifier.fillMaxWidth().testTag("right_ctx_open_assistant")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isNoteMode) "Open Note Assistant" else "Open Assistant")
            }
        } else {
            Text(
                text = "Add your API key in Settings to summarize and link notes.",
                style = MaterialTheme.typography.bodySmall,
                color = TaupeSecondary
            )
            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                modifier = Modifier.fillMaxWidth().testTag("right_ctx_assistant_settings")
            ) {
                Text("Add API Key")
            }
        }
    }
}
