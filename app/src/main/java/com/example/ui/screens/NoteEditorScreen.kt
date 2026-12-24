package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subject
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BacklinkRow
import com.example.data.local.CssSnippetEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.parser.MarkdownParser
import com.example.data.storage.SnapshotEntry
import com.example.ui.components.MarkdownPreviewWebView
import com.example.ui.components.MarkdownSyntaxTransformation
import com.example.ui.components.OutlineBottomSheet
import com.example.ui.components.VersionHistoryBottomSheet
import com.example.ui.state.EditorMode
import com.example.ui.state.VaultUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    state: VaultUiState,
    outgoingLinks: List<NoteLinkEntity>,
    backlinks: List<BacklinkRow>,
    enabledSnippets: List<CssSnippetEntity>,
    isWideScreen: Boolean,
    onBack: () -> Unit,
    onModeChange: (EditorMode) -> Unit,
    onContentChange: (String) -> Unit,
    onWikiLinkClick: (String) -> Unit,
    onTagClick: (String) -> Unit,
    onCheckboxToggle: (Int) -> Unit,
    onOpenBacklinks: () -> Unit,
    onRequestRename: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenLocalGraph: () -> Unit,
    onExportMarkdown: () -> Unit,
    onRequestDelete: () -> Unit,
    onOpenQuickSwitcher: () -> Unit = {},
    onOpenCopilot: () -> Unit = {},
    onReadSnapshot: suspend (SnapshotEntry) -> String? = { null },
    onSaveManualSnapshot: () -> Unit = {},
    onRestoreSnapshot: (SnapshotEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeNote = state.activeNote ?: return
    var menuExpanded by remember { mutableStateOf(false) }
    var showOutlineSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    // Keep cursor selection synced nicely while avoiding clobbering mid-typing
    var textFieldValue by remember(activeNote.id) {
        mutableStateOf(
            TextFieldValue(
                text = state.activeNoteContent,
                selection = TextRange(state.activeNoteContent.length)
            )
        )
    }

    // Undo / Redo snapshot stacks (scoped per note)
    val undoStack = remember(activeNote.id) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(activeNote.id) { mutableStateListOf<TextFieldValue>() }
    var lastHistoryPushMs by remember(activeNote.id) { mutableLongStateOf(0L) }

    fun pushUndoSnapshot(snapshot: TextFieldValue, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (force || now - lastHistoryPushMs > 650L || undoStack.isEmpty()) {
            if (undoStack.lastOrNull()?.text != snapshot.text) {
                undoStack.add(snapshot)
                if (undoStack.size > 50) undoStack.removeAt(0)
            }
            lastHistoryPushMs = now
        }
    }

    fun applyUserEdit(rawUpdated: TextFieldValue, forceHistory: Boolean = false) {
        val previous = textFieldValue
        val updated = if (rawUpdated.text.length == previous.text.length + 1) {
            applySmartListEnter(previous, rawUpdated)
        } else rawUpdated

        if (updated.text != previous.text) {
            val newlineChanged = updated.text.count { it == '\n' } != previous.text.count { it == '\n' }
            pushUndoSnapshot(previous, force = forceHistory || newlineChanged)
            redoStack.clear()
        }
        textFieldValue = updated
        if (updated.text != previous.text) {
            onContentChange(updated.text)
        }
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        val restored = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(textFieldValue)
        textFieldValue = restored
        onContentChange(restored.text)
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        val restored = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(textFieldValue)
        textFieldValue = restored
        onContentChange(restored.text)
    }

    LaunchedEffect(state.activeNoteContent, activeNote.id) {
        if (state.activeNoteContent != textFieldValue.text) {
            val safeCursor = textFieldValue.selection.end.coerceIn(0, state.activeNoteContent.length)
            textFieldValue = textFieldValue.copy(
                text = state.activeNoteContent,
                selection = TextRange(safeCursor)
            )
        }
    }

    val resolvedNormalizedTitles = remember(state.notes) {
        state.notes.map { it.normalizedTitle }.toSet()
    }

    // Inline [[wikilink]] autocomplete suggestions
    val wikiQuery = remember(textFieldValue.text, textFieldValue.selection.end) {
        extractActiveWikiQuery(textFieldValue.text, textFieldValue.selection.end)
    }

    val autocompleteMatches = remember(wikiQuery, state.notes, activeNote.id) {
        if (wikiQuery == null) emptyList()
        else state.notes.filter {
            it.id != activeNote.id &&
                (wikiQuery.isBlank() || it.title.lowercase().contains(wikiQuery.lowercase()))
        }.take(6)
    }

    val syntaxHighlight = remember { MarkdownSyntaxTransformation() }

    fun applySnippet(prefix: String, suffix: String = "", placeholder: String = "") {
        val current = textFieldValue
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(start, current.text.length)
        val selected = current.text.substring(start, end)
        val inner = selected.ifEmpty { placeholder }
        val insertion = "$prefix$inner$suffix"
        val newText = current.text.replaceRange(start, end, insertion)
        val cursorPos = if (selected.isEmpty() && placeholder.isNotEmpty()) {
            start + prefix.length + placeholder.length
        } else {
            start + prefix.length + inner.length
        }
        pushUndoSnapshot(current, force = true)
        redoStack.clear()
        textFieldValue = TextFieldValue(newText, TextRange(cursorPos))
        onContentChange(newText)
    }

    fun insertAutocompleteNote(targetTitle: String) {
        val current = textFieldValue
        val cursor = current.selection.end.coerceIn(0, current.text.length)
        val before = current.text.substring(0, cursor)
        val openIdx = before.lastIndexOf("[[")
        if (openIdx >= 0) {
            pushUndoSnapshot(current, force = true)
            redoStack.clear()
            val replacement = "[[$targetTitle]]"
            val newText = current.text.replaceRange(openIdx, cursor, replacement)
            val newCursor = openIdx + replacement.length
            textFieldValue = TextFieldValue(newText, TextRange(newCursor))
            onContentChange(newText)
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
                Column(
                    modifier = Modifier
                        .clickable { onRequestRename() }
                        .testTag("editor_title_rename")
                ) {
                    Text(
                        text = activeNote.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ParchmentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (activeNote.folderPath.isNotEmpty()) append("${activeNote.folderPath} · ")
                            append(if (state.isSaving) "Saving…" else "${activeNote.wordCount} words")
                            if (enabledSnippets.isNotEmpty()) append(" · ${enabledSnippets.size} CSS")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isSaving) AmberPrimary else UmberMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to notes",
                        tint = ParchmentPrimary
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onOpenCopilot,
                    modifier = Modifier.testTag("editor_copilot_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_copilot),
                        tint = AmberPrimary
                    )
                }
                IconButton(
                    onClick = onOpenQuickSwitcher,
                    modifier = Modifier.testTag("editor_quick_switcher_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Quick switcher",
                        tint = TaupeSecondary
                    )
                }
                IconButton(
                    onClick = { showOutlineSheet = true },
                    modifier = Modifier.testTag("editor_outline_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Subject,
                        contentDescription = "Heading outline",
                        tint = TaupeSecondary
                    )
                }
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("editor_pin_button")
                ) {
                    Icon(
                        imageVector = if (activeNote.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.cd_pin_note),
                        tint = if (activeNote.isPinned) AmberPrimary else TaupeSecondary
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("editor_overflow_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More note actions",
                            tint = TaupeSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = EspressoCard
                    ) {
                        DropdownMenuItem(
                            text = { Text("Note Copilot", color = ParchmentPrimary) },
                            leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = AmberPrimary) },
                            onClick = {
                                menuExpanded = false
                                onOpenCopilot()
                            },
                            modifier = Modifier.testTag("editor_menu_copilot")
                        )
                        DropdownMenuItem(
                            text = { Text("Rename Note", color = ParchmentPrimary) },
                            leadingIcon = { Icon(Icons.Filled.Edit, null, tint = AmberPrimary) },
                            onClick = {
                                menuExpanded = false
                                onRequestRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Connections & Backlinks", color = ParchmentPrimary) },
                            leadingIcon = { Icon(Icons.Filled.Link, null, tint = AmberPrimary) },
                            onClick = {
                                menuExpanded = false
                                onOpenBacklinks()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("View in Local Graph", color = ParchmentPrimary) },
                            leadingIcon = { Icon(Icons.Filled.Hub, null, tint = CopperSecondary) },
                            onClick = {
                                menuExpanded = false
                                onOpenLocalGraph()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Version History", color = ParchmentPrimary) },
                            leadingIcon = { Icon(Icons.Filled.History, null, tint = AmberPrimary) },
                            onClick = {
                                menuExpanded = false
                                showHistorySheet = true
                            },
                            modifier = Modifier.testTag("editor_menu_history")
                        )
                        DropdownMenuItem(
                            text = { Text("Export .md File", color = ParchmentPrimary) },
                            leadingIcon = { Icon(Icons.Filled.FileDownload, null, tint = TaupeSecondary) },
                            onClick = {
                                menuExpanded = false
                                onExportMarkdown()
                            }
                        )
                        HorizontalDivider(color = EspressoHairline)
                        DropdownMenuItem(
                            text = { Text("Delete Note", color = TerracottaError) },
                            leadingIcon = { Icon(Icons.Filled.DeleteOutline, null, tint = TerracottaError) },
                            onClick = {
                                menuExpanded = false
                                onRequestDelete()
                            }
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EspressoCanvas)
        )

        // Write / Preview Mode Toggle + Backlinks Indicator Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(EspressoSidebar)
                    .border(1.dp, EspressoHairline, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ModePillButton(
                    label = stringResource(R.string.mode_write),
                    icon = Icons.Filled.Edit,
                    selected = state.editorMode == EditorMode.WRITE,
                    testTag = "editor_mode_write",
                    onClick = { onModeChange(EditorMode.WRITE) }
                )
                ModePillButton(
                    label = stringResource(R.string.mode_preview),
                    icon = Icons.Filled.Visibility,
                    selected = state.editorMode == EditorMode.PREVIEW,
                    testTag = "editor_mode_preview",
                    onClick = { onModeChange(EditorMode.PREVIEW) }
                )
                if (isWideScreen) {
                    ModePillButton(
                        label = stringResource(R.string.mode_split),
                        icon = Icons.Filled.Title,
                        selected = state.editorMode == EditorMode.SPLIT,
                        testTag = "editor_mode_split",
                        onClick = { onModeChange(EditorMode.SPLIT) }
                    )
                }
            }

            // Backlinks Pill Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EspressoCard)
                    .border(1.dp, EspressoHairline, RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenBacklinks)
                    .padding(horizontal = 12.dp)
                    .testTag("editor_backlinks_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Link,
                    contentDescription = stringResource(R.string.cd_backlinks),
                    tint = AmberPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${backlinks.size} in · ${outgoingLinks.size} out",
                    style = MaterialTheme.typography.labelMedium,
                    color = ParchmentPrimary
                )
            }
        }

        HorizontalDivider(color = EspressoHairline)

        // Editor Content Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Crossfade(targetState = state.editorMode, label = "editor_mode_transition") { mode ->
                when (mode) {
                    EditorMode.WRITE -> {
                        WritePane(
                            textFieldValue = textFieldValue,
                            syntaxHighlight = syntaxHighlight,
                            onValueChange = { updated -> applyUserEdit(updated) }
                        )
                    }
                    EditorMode.PREVIEW -> {
                        MarkdownPreviewWebView(
                            markdown = state.activeNoteContent,
                            resolvedNormalizedTitles = resolvedNormalizedTitles,
                            enabledSnippets = enabledSnippets,
                            onWikiLinkClick = onWikiLinkClick,
                            onTagClick = onTagClick,
                            onCheckboxToggle = onCheckboxToggle,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    EditorMode.SPLIT -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            WritePane(
                                textFieldValue = textFieldValue,
                                syntaxHighlight = syntaxHighlight,
                                onValueChange = { updated -> applyUserEdit(updated) },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            VerticalDivider(color = EspressoHairline)
                            MarkdownPreviewWebView(
                                markdown = state.activeNoteContent,
                                resolvedNormalizedTitles = resolvedNormalizedTitles,
                                enabledSnippets = enabledSnippets,
                                onWikiLinkClick = onWikiLinkClick,
                                onTagClick = onTagClick,
                                onCheckboxToggle = onCheckboxToggle,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }

        // [[Wikilink]] Inline Autocomplete Strip
        if (state.editorMode != EditorMode.PREVIEW && autocompleteMatches.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EspressoSidebar)
                    .border(width = 1.dp, color = EspressoHairline)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                items(autocompleteMatches, key = { "ac_${it.id}" }) { candidate ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmberContainer)
                            .border(1.dp, AmberPrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .clickable { insertAutocompleteNote(candidate.title) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "[[${candidate.title}]]",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberPrimary
                        )
                    }
                }
            }
        }

        // Formatting Toolbar (shown when Write or Split is active)
        if (state.editorMode != EditorMode.PREVIEW) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EspressoSidebar)
                    .border(width = 1.dp, color = EspressoHairline)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = { performUndo() },
                    enabled = undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("fmt_undo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) AmberPrimary else UmberMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { performRedo() },
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("fmt_redo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) AmberPrimary else UmberMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                VerticalDivider(color = EspressoHairline, modifier = Modifier.height(24.dp).padding(horizontal = 2.dp))
                ToolbarIconButton(Icons.Filled.Title, "Heading", "fmt_heading") {
                    applySnippet("## ")
                }
                ToolbarIconButton(Icons.Filled.FormatBold, "Bold", "fmt_bold") {
                    applySnippet("**", "**", "bold")
                }
                ToolbarIconButton(Icons.Filled.FormatItalic, "Italic", "fmt_italic") {
                    applySnippet("*", "*", "italic")
                }
                ToolbarIconButton(Icons.Filled.Link, "Wikilink", "fmt_wikilink") {
                    applySnippet("[[", "]]")
                }
                ToolbarIconButton(Icons.Filled.CheckBox, "Task Checkbox", "fmt_checkbox") {
                    applySnippet("- [ ] ")
                }
                ToolbarIconButton(Icons.AutoMirrored.Filled.FormatListBulleted, "Bullet List", "fmt_list") {
                    applySnippet("- ")
                }
                ToolbarIconButton(Icons.Filled.Code, "Inline Code", "fmt_code") {
                    applySnippet("`", "`", "code")
                }
                ToolbarIconButton(Icons.Filled.FormatQuote, "Blockquote", "fmt_quote") {
                    applySnippet("> ")
                }
                ToolbarIconButton(Icons.Outlined.Info, "Callout", "fmt_callout") {
                    applySnippet("> [!NOTE] Title\n> ")
                }
                ToolbarIconButton(Icons.Filled.Tag, "Tag", "fmt_tag") {
                    applySnippet("#")
                }
                ToolbarIconButton(Icons.Filled.HorizontalRule, "Divider", "fmt_divider") {
                    applySnippet("\n---\n")
                }
            }
        }
    }

    if (showOutlineSheet) {
        OutlineBottomSheet(
            noteTitle = activeNote.title,
            content = state.activeNoteContent,
            onJumpToHeading = { heading ->
                val safeOffset = heading.charOffset.coerceIn(0, textFieldValue.text.length)
                textFieldValue = textFieldValue.copy(selection = TextRange(safeOffset))
                if (state.editorMode == EditorMode.PREVIEW) {
                    onModeChange(EditorMode.WRITE)
                }
            },
            onDismiss = { showOutlineSheet = false }
        )
    }

    if (showHistorySheet) {
        VersionHistoryBottomSheet(
            noteTitle = activeNote.title,
            currentContent = state.activeNoteContent,
            snapshots = state.activeNoteSnapshots,
            onReadSnapshot = onReadSnapshot,
            onSaveManualSnapshot = onSaveManualSnapshot,
            onRestoreSnapshot = onRestoreSnapshot,
            onDismiss = { showHistorySheet = false }
        )
    }
}

@Composable
private fun WritePane(
    textFieldValue: TextFieldValue,
    syntaxHighlight: MarkdownSyntaxTransformation,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        if (textFieldValue.text.isEmpty()) {
            Text(
                text = "Start writing in Markdown…\nUse [[Note Title]] for bidirectional links and #tags to organize.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 14.5.sp,
                    lineHeight = 23.sp
                ),
                color = UmberMuted
            )
        }
        BasicTextField(
            value = textFieldValue,
            onValueChange = onValueChange,
            visualTransformation = syntaxHighlight,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.5.sp,
                lineHeight = 23.sp,
                color = ParchmentPrimary
            ),
            cursorBrush = SolidColor(AmberPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("markdown_editor_input")
        )
    }
}

@Composable
private fun ModePillButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) AmberPrimary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) OnAmber else TaupeSecondary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) OnAmber else TaupeSecondary
        )
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    description: String,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = ParchmentPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun extractActiveWikiQuery(text: String, cursor: Int): String? {
    val safeCursor = cursor.coerceIn(0, text.length)
    val prefix = text.substring(0, safeCursor)
    val lastOpen = prefix.lastIndexOf("[[")
    if (lastOpen < 0) return null
    val afterOpen = prefix.substring(lastOpen + 2)
    if (afterOpen.contains("]]") || afterOpen.contains("\n") || afterOpen.contains("|")) return null
    return afterOpen
}

internal fun applySmartListEnter(previous: TextFieldValue, updated: TextFieldValue): TextFieldValue {
    val insertPos = (updated.selection.end - 1).coerceIn(0, updated.text.lastIndex)
    if (updated.text.getOrNull(insertPos) != '\n') return updated

    val beforeNewline = updated.text.substring(0, insertPos)
    val lineStart = beforeNewline.lastIndexOf('\n') + 1
    val currentLine = beforeNewline.substring(lineStart)

    // Task checkbox (- [ ] / - [x])
    val taskMatch = Regex("""^(\s*[-*+]\s+\[[ xX]\]\s+)(.*)$""").find(currentLine)
    if (taskMatch != null) {
        val body = taskMatch.groupValues[2]
        return if (body.isBlank()) {
            // Empty task item -> clear prefix and stay on plain line
            val cleared = updated.text.removeRange(lineStart, insertPos)
            TextFieldValue(cleared, TextRange(lineStart + 1))
        } else {
            val indent = Regex("""^\s*[-*+]""").find(currentLine)?.value ?: "-"
            val nextPrefix = "$indent [ ] "
            val newText = updated.text.replaceRange(insertPos + 1, insertPos + 1, nextPrefix)
            TextFieldValue(newText, TextRange(insertPos + 1 + nextPrefix.length))
        }
    }

    // Bullet list (- , * , + )
    val bulletMatch = Regex("""^(\s*[-*+]\s+)(.*)$""").find(currentLine)
    if (bulletMatch != null) {
        val prefix = bulletMatch.groupValues[1]
        val body = bulletMatch.groupValues[2]
        return if (body.isBlank()) {
            val cleared = updated.text.removeRange(lineStart, insertPos)
            TextFieldValue(cleared, TextRange(lineStart + 1))
        } else {
            val newText = updated.text.replaceRange(insertPos + 1, insertPos + 1, prefix)
            TextFieldValue(newText, TextRange(insertPos + 1 + prefix.length))
        }
    }

    // Ordered list (1. -> 2. )
    val orderedMatch = Regex("""^(\s*)(\d+)\.\s+(.*)$""").find(currentLine)
    if (orderedMatch != null) {
        val indent = orderedMatch.groupValues[1]
        val num = orderedMatch.groupValues[2].toIntOrNull() ?: 1
        val body = orderedMatch.groupValues[3]
        return if (body.isBlank()) {
            val cleared = updated.text.removeRange(lineStart, insertPos)
            TextFieldValue(cleared, TextRange(lineStart + 1))
        } else {
            val nextPrefix = "$indent${num + 1}. "
            val newText = updated.text.replaceRange(insertPos + 1, insertPos + 1, nextPrefix)
            TextFieldValue(newText, TextRange(insertPos + 1 + nextPrefix.length))
        }
    }

    // Blockquote (> )
    val quoteMatch = Regex("""^(\s*>\s+)(.*)$""").find(currentLine)
    if (quoteMatch != null && !quoteMatch.groupValues[2].startsWith("[!")) {
        val prefix = quoteMatch.groupValues[1]
        val body = quoteMatch.groupValues[2]
        return if (body.isBlank()) {
            val cleared = updated.text.removeRange(lineStart, insertPos)
            TextFieldValue(cleared, TextRange(lineStart + 1))
        } else {
            val newText = updated.text.replaceRange(insertPos + 1, insertPos + 1, prefix)
            TextFieldValue(newText, TextRange(insertPos + 1 + prefix.length))
        }
    }

    return updated
}
