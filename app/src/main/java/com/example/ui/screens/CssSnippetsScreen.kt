package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CssSnippetEntity
import com.example.ui.components.MarkdownPreviewWebView
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

private val SAMPLE_PREVIEW_MARKDOWN = """
    # Heading One Preview
    Warm prose with **bold**, *italic*, `inline code`, and [[Sample Link]] alongside #design.

    > Quietly reading notes on sunlit cream parchment.

    ```css
    h1 { color: #A84A1A; }
    ```

    | Token | Role |
    | --- | --- |
    | `th` | Table header accent |
    | `.tag-pill` | Tag badge color |
""".trimIndent()

private val CSS_QUICK_TOKENS = listOf(
    "table { border: 1px solid #E2D7C7; }",
    "th { background: #F4E3D4; color: #8C3B13; }",
    "td { color: #211B16; }",
    "pre { background: #F4EFE6; border-color: #E2D7C7; }",
    "pre code { color: #211B16; }",
    "code { color: #A84A1A; background: #F1EBE1; }",
    ".tag-pill { color: #8C3B13; background: #F4E3D4; }",
    ".wikilink { color: #3F6A4A; }"
)

@OptIn(ExperimentalMaterial3Api::class)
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "CSS Snippets",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ParchmentPrimary
                        )
                        Text(
                            text = "${snippets.count { it.isEnabled }} of ${snippets.size} active in Preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = UmberMuted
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EspressoCanvas)
            )

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                    // Pinned live combined preview strip
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "ACTIVE SNIPPETS PREVIEW",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                letterSpacing = 1.1.sp
                            ),
                            color = AmberPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EspressoSidebar)
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                        HorizontalDivider(color = EspressoHairline)
                        MarkdownPreviewWebView(
                            markdown = SAMPLE_PREVIEW_MARKDOWN,
                            resolvedNormalizedTitles = setOf("sample link"),
                            enabledSnippets = snippets.filter { it.isEnabled },
                            onWikiLinkClick = {},
                            onTagClick = {},
                            onCheckboxToggle = {},
                            compactPreview = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(184.dp)
                        )
                        HorizontalDivider(color = EspressoHairline)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 124.dp)
                    ) {
                        item {
                            Text(
                                text = "Snippets stack top-to-bottom after the warm parchment base theme. Toggle styles or tap Edit to customize CSS live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TaupeSecondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                            HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(horizontal = 20.dp))
                        }

                        itemsIndexed(snippets, key = { _, s -> s.id }) { idx, snippet ->
                            Column {
                                SnippetLibraryRow(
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
                                if (idx < snippets.lastIndex) {
                                    HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(horizontal = 20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { isCreatingNew = true },
            containerColor = AmberPrimary,
            contentColor = OnAmber,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 92.dp)
                .testTag("add_css_snippet_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Create CSS snippet")
        }
    }
}

@Composable
private fun SnippetLibraryRow(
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
            .background(if (snippet.isEnabled) AmberContainer.copy(alpha = 0.22f) else EspressoCanvas)
            .clickable(onClick = onEdit)
            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)
            .testTag("snippet_card_${snippet.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = snippet.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = ParchmentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = snippet.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TaupeSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = snippet.fileName,
                    style = MaterialTheme.typography.labelSmall,
                    color = UmberMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = snippet.isEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OnAmber,
                    checkedTrackColor = AmberPrimary,
                    uncheckedThumbColor = TaupeSecondary,
                    uncheckedTrackColor = EspressoSidebar
                ),
                modifier = Modifier.testTag("snippet_toggle_${snippet.id}")
            )
        }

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
                        tint = if (canMoveUp) TaupeSecondary else UmberMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(
                        Icons.Filled.ArrowDownward,
                        contentDescription = "Move snippet down",
                        tint = if (canMoveDown) TaupeSecondary else UmberMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit CSS", tint = AmberPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicate) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate snippet", tint = TaupeSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete snippet", tint = TerracottaError, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnippetEditorPane(
    initial: CssSnippetEntity?,
    onBack: () -> Unit,
    onSave: (name: String, description: String, css: String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var description by remember(initial) { mutableStateOf(initial?.description ?: "") }
    var cssText by remember(initial) {
        mutableStateOf(
            initial?.cssContent ?: """
                /* Customize EmberVault Preview */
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
        unfocusedBorderColor = EspressoHairline,
        focusedLabelColor = AmberPrimary,
        unfocusedLabelColor = TaupeSecondary,
        focusedTextColor = ParchmentPrimary,
        unfocusedTextColor = ParchmentPrimary,
        cursorColor = AmberPrimary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoCanvas)
            .navigationBarsPadding()
            .imePadding()
    ) {
        TopAppBar(
            title = {
                Text(
                    text = if (initial == null) "New CSS Snippet" else "Edit Snippet",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ParchmentPrimary)
                }
            },
            actions = {
                Button(
                    onClick = { onSave(name.ifBlank { "Custom Snippet" }, description, cssText) },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                    modifier = Modifier.padding(end = 8.dp).testTag("save_css_snippet_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EspressoCanvas)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Snippet Name") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f).testTag("snippet_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Short note") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            // Quick variable insert chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CSS_QUICK_TOKENS) { token ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmberContainer.copy(alpha = 0.55f))
                            .border(1.dp, EspressoHairline, RoundedCornerShape(8.dp))
                            .clickable { cssText = "$cssText\n$token" }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(token, style = MaterialTheme.typography.labelSmall, color = AmberGlow)
                    }
                }
            }

            // Monospace CSS Editor
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EspressoSidebar)
                    .border(1.dp, EspressoHairline, RoundedCornerShape(14.dp))
                    .padding(14.dp)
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

            // Live Sample Markdown Preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, EspressoHairline, RoundedCornerShape(14.dp))
            ) {
                Text(
                    text = "LIVE PREVIEW",
                    style = MaterialTheme.typography.labelMedium,
                    color = CopperSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EspressoSidebar)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
                HorizontalDivider(color = EspressoHairline)
                MarkdownPreviewWebView(
                    markdown = SAMPLE_PREVIEW_MARKDOWN,
                    resolvedNormalizedTitles = setOf("sample link"),
                    enabledSnippets = previewEntity,
                    onWikiLinkClick = {},
                    onTagClick = {},
                    onCheckboxToggle = {},
                    compactPreview = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
