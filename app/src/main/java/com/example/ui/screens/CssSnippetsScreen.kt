package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CssSnippetEntity
import com.example.ui.components.FLOATING_TOP_BAR_CONTENT_PADDING
import com.example.ui.components.FloatingTopBarOverlay
import com.example.ui.components.rememberFloatingBarScrollController
import com.example.ui.components.MarkdownPreviewWebView
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

private val SAMPLE_PREVIEW_MARKDOWN = """
    # Heading preview
    Calm reading with **bold**, *italic*, `code`, and [[Linked Note]] alongside #focus.

    > Quiet notes, styled gently with CSS snippets.

    | Element | Role |
    | --- | --- |
    | `th` | Table header |
    | `.tag-pill` | Tag badge |
""".trimIndent()

private data class CssQuickInsert(
    val label: String,
    val snippet: String
)

private val CSS_QUICK_INSERTS = listOf(
    CssQuickInsert("Heading", "h1 { color: var(--accent-amber); }"),
    CssQuickInsert("Quote", "blockquote { border-left: 3px solid var(--accent-amber); }"),
    CssQuickInsert("Code block", "pre { background: var(--bg-surface); border-radius: 10px; }"),
    CssQuickInsert("Inline code", "code { color: var(--accent-copper); background: var(--bg-surface); }"),
    CssQuickInsert("Table", "table { border: 1px solid var(--border-subtle); }"),
    CssQuickInsert("Table head", "th { background: var(--bg-surface); color: var(--text-primary); }"),
    CssQuickInsert("Tag pill", ".tag-pill { color: var(--accent-copper); background: var(--bg-surface); }"),
    CssQuickInsert("Wikilink", ".wikilink { color: var(--accent-sage); }")
)

@Composable
fun CssSnippetsScreen(
    snippets: List<CssSnippetEntity>,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleSnippet: (CssSnippetEntity, Boolean) -> Unit,
    onCreateSnippet: (name: String, description: String, css: String) -> Unit,
    onSaveSnippet: (CssSnippetEntity) -> Unit,
    onDuplicateSnippet: (CssSnippetEntity) -> Unit,
    onDeleteSnippet: (CssSnippetEntity) -> Unit,
    onMoveSnippet: (CssSnippetEntity, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingSnippet by remember { mutableStateOf<CssSnippetEntity?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var previewExpanded by remember { mutableStateOf(true) }

    if (editingSnippet != null || isCreatingNew) {
        SnippetEditorPane(
            initial = editingSnippet,
            onBack = {
                editingSnippet = null
                isCreatingNew = false
            },
            onSave = { name, desc, css ->
                val target = editingSnippet
                if (target != null) {
                    onSaveSnippet(target.copy(name = name, description = desc, cssContent = css))
                } else {
                    onCreateSnippet(name, desc, css)
                }
                editingSnippet = null
                isCreatingNew = false
            }
        )
        return
    }

    val activeSnippets = remember(snippets) { snippets.filter { it.isEnabled } }
    val listState = rememberLazyListState()
    val barController = rememberFloatingBarScrollController(listState)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .nestedScroll(barController.nestedScrollConnection),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = FLOATING_TOP_BAR_CONTENT_PADDING, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Collapsible soft rounded Live Preview card
                item(key = "live_preview_card") {
                    CollapsiblePreviewCard(
                        title = "Live preview",
                        subtitle = if (activeSnippets.isEmpty()) "Base theme" else "${activeSnippets.size} applied",
                        expanded = previewExpanded,
                        previewHeightDp = 172,
                        enabledSnippets = activeSnippets,
                        onToggle = { previewExpanded = !previewExpanded },
                        headerTestTag = "snippets_preview_toggle"
                    )
                }

                // Section header
                item(key = "snippets_list_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Snippets",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = UmberMuted
                        )
                        if (snippets.size > 1) {
                            Text(
                                text = "Applied top to bottom",
                                style = MaterialTheme.typography.labelSmall,
                                color = UmberMuted
                            )
                        }
                    }
                }

                if (snippets.isEmpty()) {
                    item(key = "snippets_empty_state") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(EspressoSidebar)
                                .padding(horizontal = 24.dp, vertical = 32.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(AmberContainer.copy(alpha = 0.8f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Palette,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = "No CSS snippets yet",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ParchmentPrimary
                            )
                            Text(
                                text = "Customize fonts, quotes, tables, and colors in Reading view.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TaupeSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { isCreatingNew = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberPrimary,
                                    contentColor = OnAmber
                                )
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New snippet")
                            }
                        }
                    }
                } else {
                    itemsIndexed(snippets, key = { _, s -> s.id }) { idx, snippet ->
                        SnippetCard(
                            snippet = snippet,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < snippets.lastIndex,
                            onToggle = { enabled -> onToggleSnippet(snippet, enabled) },
                            onEdit = { editingSnippet = snippet },
                            onDuplicate = { onDuplicateSnippet(snippet) },
                            onDelete = { onDeleteSnippet(snippet) },
                            onMoveUp = { onMoveSnippet(snippet, true) },
                            onMoveDown = { onMoveSnippet(snippet, false) }
                        )
                    }
                }
            }
        }

        FloatingTopBarOverlay(
            visible = barController.isVisible,
            isScrolled = barController.isScrolled,
            leading = if (showMenuButton) {
                {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = ParchmentPrimary
                        )
                    }
                }
            } else null,
            title = {
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = "CSS snippets",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ParchmentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (activeSnippets.size) {
                            0 -> "Default theme"
                            1 -> "1 active"
                            else -> "${activeSnippets.size} active"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = UmberMuted,
                        maxLines = 1
                    )
                }
            },
            actions = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(AmberContainer.copy(alpha = 0.9f))
                        .clickable { isCreatingNew = true }
                        .padding(horizontal = 14.dp)
                        .testTag("add_css_snippet_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Create CSS snippet",
                        tint = AmberPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "New",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ParchmentPrimary
                    )
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun CollapsiblePreviewCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    previewHeightDp: Int,
    enabledSnippets: List<CssSnippetEntity>,
    onToggle: () -> Unit,
    headerTestTag: String,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        label = "css_preview_chevron"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EspressoSidebar)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag(headerTestTag)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (enabledSnippets.isNotEmpty()) SageSuccess else UmberMuted.copy(alpha = 0.5f))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = ParchmentPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = UmberMuted
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse preview" else "Expand preview",
                tint = TaupeSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(rotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f))
                MarkdownPreviewWebView(
                    markdown = SAMPLE_PREVIEW_MARKDOWN,
                    resolvedNormalizedTitles = setOf("linked note"),
                    enabledSnippets = enabledSnippets,
                    onWikiLinkClick = {},
                    onTagClick = {},
                    onCheckboxToggle = {},
                    compactPreview = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeightDp.dp)
                )
            }
        }
    }
}

@Composable
private fun SnippetCard(
    snippet: CssSnippetEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (snippet.isEnabled) AmberContainer.copy(alpha = 0.28f) else EspressoSidebar)
            .clickable(onClick = onEdit)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 4.dp)
            .testTag("snippet_card_${snippet.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = snippet.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = ParchmentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (snippet.description.isNotBlank()) {
                    Text(
                        text = snippet.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TaupeSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = snippet.fileName,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = UmberMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = snippet.isEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OnAmber,
                    checkedTrackColor = AmberPrimary,
                    uncheckedThumbColor = TaupeSecondary,
                    uncheckedTrackColor = EspressoCard
                ),
                modifier = Modifier.testTag("snippet_toggle_${snippet.id}")
            )
        }

        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = EspressoHairline.copy(alpha = 0.35f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(
                        Icons.Filled.ArrowUpward,
                        contentDescription = "Move snippet up",
                        tint = if (canMoveUp) TaupeSecondary else UmberMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(
                        Icons.Filled.ArrowDownward,
                        contentDescription = "Move snippet down",
                        tint = if (canMoveDown) TaupeSecondary else UmberMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Edit CSS",
                        tint = AmberPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onDuplicate) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = "Duplicate snippet",
                        tint = TaupeSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete snippet",
                        tint = TerracottaError.copy(alpha = 0.85f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SnippetEditorPane(
    initial: CssSnippetEntity?,
    onBack: () -> Unit,
    onSave: (name: String, description: String, css: String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var description by remember(initial) { mutableStateOf(initial?.description ?: "") }
    var previewExpanded by remember { mutableStateOf(true) }
    var cssText by remember(initial) {
        mutableStateOf(
            initial?.cssContent ?: """
                /* Customize Reading View */
                h1 {
                  color: var(--accent-amber);
                }
            """.trimIndent()
        )
    }

    val previewEntity = remember(name, cssText) {
        listOf(
            CssSnippetEntity(
                id = "live_preview",
                name = name.ifBlank { "Draft" },
                description = description,
                fileName = "draft.css",
                cssContent = cssText,
                isEnabled = true,
                sortOrder = 0,
                updatedAt = 0L
            )
        )
    }

    BackHandler(onBack = onBack)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AmberPrimary,
        unfocusedBorderColor = EspressoHairline.copy(alpha = 0.45f),
        focusedContainerColor = EspressoSidebar,
        unfocusedContainerColor = EspressoSidebar,
        focusedLabelColor = AmberPrimary,
        unfocusedLabelColor = TaupeSecondary,
        focusedTextColor = ParchmentPrimary,
        unfocusedTextColor = ParchmentPrimary,
        cursorColor = AmberPrimary
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoCanvas)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(start = 16.dp, end = 16.dp, top = FLOATING_TOP_BAR_CONTENT_PADDING, bottom = 10.dp)
        ) {
            // Soft stacked inputs for comfortable typing on phones
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("snippet_name_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Short note") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Friendly quick-insert pills
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CSS_QUICK_INSERTS, key = { it.label }) { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(AmberContainer.copy(alpha = 0.65f))
                            .clickable { cssText = "${cssText.trimEnd()}\n${item.snippet}" }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGlow
                        )
                    }
                }
            }

            // Soft tonal monospace CSS Editor
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EspressoSidebar)
                    .padding(16.dp)
            ) {
                BasicTextField(
                    value = cssText,
                    onValueChange = { cssText = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = ParchmentPrimary
                    ),
                    cursorBrush = SolidColor(AmberPrimary),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("snippet_css_editor_input")
                )
            }

            // Collapsible Live Preview Card
            CollapsiblePreviewCard(
                title = "Live preview",
                subtitle = "Draft",
                expanded = previewExpanded,
                previewHeightDp = 164,
                enabledSnippets = previewEntity,
                onToggle = { previewExpanded = !previewExpanded },
                headerTestTag = "snippet_editor_preview_toggle"
            )
            Spacer(Modifier.height(6.dp))
        }

        FloatingTopBarOverlay(
            visible = true,
            isScrolled = false,
            leading = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ParchmentPrimary)
                }
            },
            title = {
                Text(
                    text = if (initial == null) "New snippet" else "Edit snippet",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = {
                Button(
                    onClick = { onSave(name.ifBlank { "Custom Snippet" }, description, cssText) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .padding(horizontal = 2.dp)
                        .testTag("save_css_snippet_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save")
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
