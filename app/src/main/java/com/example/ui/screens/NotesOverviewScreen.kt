package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesOverviewScreen(
    state: VaultUiState,
    allLinks: List<NoteLinkEntity>,
    activeSnippetsCount: Int,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectNote: (NoteEntity) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onNavigate: (WorkspaceDestination) -> Unit,
    onOpenDailyNote: () -> Unit,
    onClearTagFilter: () -> Unit,
    onSelectTagFilter: (String?) -> Unit,
    onSelectFolderFilter: (String?) -> Unit,
    onOpenQuickSwitcher: () -> Unit = {},
    onCreateFirstNote: () -> Unit = {},
    onImportMarkdown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val linkCountByNote = remember(allLinks) {
        val counts = mutableMapOf<String, Int>()
        allLinks.forEach { link ->
            counts[link.sourceNoteId] = (counts[link.sourceNoteId] ?: 0) + 1
            link.targetNoteId?.let { target ->
                counts[target] = (counts[target] ?: 0) + 1
            }
        }
        counts
    }

    val filteredNotes = remember(state.notes, state.searchQuery, state.activeTagFilter, state.activeFolderFilter, state.noteTagsMap) {
        val q = state.searchQuery.trim().lowercase()
        state.notes.filter { note ->
            val matchesTag = state.activeTagFilter == null ||
                state.noteTagsMap[note.id].orEmpty().contains(state.activeTagFilter)
            val matchesFolder = state.activeFolderFilter == null ||
                note.folderPath == state.activeFolderFilter ||
                note.folderPath.startsWith("${state.activeFolderFilter}/")
            val matchesSearch = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.excerpt.lowercase().contains(q) ||
                note.folderPath.lowercase().contains(q)
            matchesTag && matchesFolder && matchesSearch
        }
    }

    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val regularNotes = remember(filteredNotes) { filteredNotes.filterNot { it.isPinned } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = ParchmentPrimary
                )
            },
            navigationIcon = {
                if (showMenuButton) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("notes_open_drawer_button")
                    ) {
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
                    onClick = onOpenQuickSwitcher,
                    modifier = Modifier.testTag("notes_quick_switcher_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Quick switcher",
                        tint = ParchmentPrimary
                    )
                }
                IconButton(
                    onClick = { onNavigate(WorkspaceDestination.SNIPPETS) },
                    modifier = Modifier.testTag("notes_top_snippets_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = stringResource(R.string.nav_snippets),
                        tint = TaupeSecondary
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EspressoCanvas)
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(top = 0.dp, bottom = 116.dp)
            ) {
                // Full-bleed flat editorial parchment hero strip
                item(key = "hero_editorial_strip") {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                                .background(EspressoCanvas)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_parchment_constellation_1798080990692),
                                contentDescription = stringResource(R.string.cd_vault_emblem),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                EspressoCanvas.copy(alpha = 0.92f),
                                                EspressoCanvas.copy(alpha = 0.55f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Notes & Connections",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = ParchmentPrimary
                                    )
                                    Text(
                                        text = "${state.notes.size} notes  ·  ${allLinks.size} links  ·  $activeSnippetsCount CSS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TaupeSecondary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickHeroPill(
                                        label = "Daily",
                                        icon = Icons.Filled.Today,
                                        accent = true,
                                        testTag = "hero_daily_pill",
                                        onClick = onOpenDailyNote
                                    )
                                    QuickHeroPill(
                                        label = "Graph",
                                        icon = Icons.Filled.Hub,
                                        accent = false,
                                        testTag = "hero_graph_pill",
                                        onClick = { onNavigate(WorkspaceDestination.GRAPH) }
                                    )
                                    QuickHeroPill(
                                        label = "CSS",
                                        icon = Icons.Filled.Palette,
                                        accent = false,
                                        testTag = "hero_css_pill",
                                        onClick = { onNavigate(WorkspaceDestination.SNIPPETS) }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = EspressoHairline, thickness = 1.dp)
                    }
                }

                // Active filter strip or flat tonal filter tabs
                if (state.activeTagFilter != null || state.activeFolderFilter != null || state.searchQuery.isNotBlank()) {
                    item(key = "active_filter_banner") {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AmberContainer.copy(alpha = 0.5f))
                                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = buildString {
                                        append("Filtered: ")
                                        state.activeFolderFilter?.let { append("$it ") }
                                        state.activeTagFilter?.let { append("#$it ") }
                                        if (state.searchQuery.isNotBlank()) append("\"${state.searchQuery}\"")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        onClearTagFilter()
                                        onSelectFolderFilter(null)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear filters",
                                        tint = AmberPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = EspressoHairline)
                        }
                    }
                } else if (state.folders.isNotEmpty() || state.tags.isNotEmpty()) {
                    item(key = "filter_chips_row") {
                        Column {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item {
                                    val isSelected = state.activeFolderFilter == null && state.activeTagFilter == null
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            onSelectFolderFilter(null)
                                            onSelectTagFilter(null)
                                        },
                                        label = { Text("All (${state.notes.size})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberContainer,
                                            selectedLabelColor = AmberGlow,
                                            containerColor = EspressoSidebar,
                                            labelColor = TaupeSecondary
                                        ),
                                        border = null
                                    )
                                }
                                items(state.folders, key = { "fchip_$it" }) { folder ->
                                    val isSelected = state.activeFolderFilter == folder
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectFolderFilter(if (isSelected) null else folder) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Folder,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = { Text(folder.substringAfterLast('/')) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberContainer,
                                            selectedLabelColor = AmberGlow,
                                            selectedLeadingIconColor = AmberPrimary,
                                            containerColor = EspressoSidebar,
                                            labelColor = TaupeSecondary,
                                            iconColor = CopperSecondary
                                        ),
                                        border = null
                                    )
                                }
                                items(state.tags.take(6), key = { "tchip_${it.tag}" }) { tagCount ->
                                    val isSelected = state.activeTagFilter == tagCount.tag
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectTagFilter(if (isSelected) null else tagCount.tag) },
                                        label = { Text("#${tagCount.tag}") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberContainer,
                                            selectedLabelColor = AmberGlow,
                                            containerColor = EspressoSidebar,
                                            labelColor = CopperSecondary
                                        ),
                                        border = null
                                    )
                                }
                            }
                            HorizontalDivider(color = EspressoHairline)
                        }
                    }
                }

                // Empty State (onboarding guide when vault is empty vs filter empty message)
                if (state.notes.isEmpty()) {
                    item(key = "empty_vault_onboarding") {
                        EmptyVaultOnboarding(
                            onCreateFirstNote = onCreateFirstNote,
                            onOpenDailyNote = onOpenDailyNote,
                            onImportMarkdown = onImportMarkdown,
                            onOpenSync = { onNavigate(WorkspaceDestination.SYNC) }
                        )
                    }
                } else if (filteredNotes.isEmpty()) {
                    item(key = "empty_notes_state") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 56.dp, horizontal = 24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Article,
                                contentDescription = null,
                                tint = UmberMuted,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_search_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = ParchmentPrimary
                            )
                            Text(
                                text = stringResource(R.string.empty_search_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TaupeSecondary
                            )
                        }
                    }
                }

                // Pinned Section (borderless divider list)
                if (pinnedNotes.isNotEmpty()) {
                    item(key = "pinned_header") {
                        Text(
                            text = "PINNED",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                letterSpacing = 1.2.sp
                            ),
                            color = AmberPrimary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp)
                        )
                    }
                    itemsIndexed(pinnedNotes, key = { _, it -> "pin_${it.id}" }) { index, note ->
                        Column {
                            NoteOverviewRow(
                                note = note,
                                tags = state.noteTagsMap[note.id].orEmpty().toList().sorted(),
                                connectionsCount = linkCountByNote[note.id] ?: 0,
                                onClick = { onSelectNote(note) },
                                onTogglePin = { onTogglePin(note) },
                                onTagClick = { onSelectTagFilter(it) }
                            )
                            if (index < pinnedNotes.lastIndex || regularNotes.isNotEmpty()) {
                                HorizontalDivider(
                                    color = EspressoHairline,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                    }
                }

                // Recent / All Notes (borderless divider list)
                if (regularNotes.isNotEmpty()) {
                    item(key = "recent_header") {
                        Text(
                            text = if (pinnedNotes.isNotEmpty()) "RECENT" else "ALL NOTES",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                letterSpacing = 1.2.sp
                            ),
                            color = UmberMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp)
                        )
                    }
                    itemsIndexed(regularNotes, key = { _, it -> "note_${it.id}" }) { index, note ->
                        Column {
                            NoteOverviewRow(
                                note = note,
                                tags = state.noteTagsMap[note.id].orEmpty().toList().sorted(),
                                connectionsCount = linkCountByNote[note.id] ?: 0,
                                onClick = { onSelectNote(note) },
                                onTogglePin = { onTogglePin(note) },
                                onTagClick = { onSelectTagFilter(it) }
                            )
                            if (index < regularNotes.lastIndex) {
                                HorizontalDivider(
                                    color = EspressoHairline,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickHeroPill(
    label: String,
    icon: ImageVector,
    accent: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (accent) AmberPrimary else EspressoCard.copy(alpha = 0.92f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (accent) OnAmber else ParchmentPrimary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (accent) OnAmber else ParchmentPrimary
        )
    }
}

@Composable
private fun NoteOverviewRow(
    note: NoteEntity,
    tags: List<String>,
    connectionsCount: Int,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onTagClick: (String) -> Unit
) {
    val dateLabel = remember(note.modifiedAt) {
        SimpleDateFormat("MMM d", Locale.US).format(Date(note.modifiedAt))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)
            .testTag("note_card_${note.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = ParchmentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (note.folderPath.isNotEmpty()) {
                    Text(
                        text = note.folderPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = CopperSecondary,
                        maxLines = 1
                    )
                }
            }
            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.testTag("pin_note_${note.id}")
            ) {
                Icon(
                    imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = stringResource(R.string.cd_pin_note),
                    tint = if (note.isPinned) AmberPrimary else UmberMuted.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (note.excerpt.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = note.excerpt,
                style = MaterialTheme.typography.bodyMedium,
                color = TaupeSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp)
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp)
        ) {
            Text(
                text = "$dateLabel · ${note.wordCount}w · $connectionsCount links",
                style = MaterialTheme.typography.labelSmall,
                color = UmberMuted,
                modifier = Modifier.weight(1f)
            )
            tags.take(2).forEach { tag ->
                Text(
                    text = "#$tag",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberGlow,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(AmberContainer.copy(alpha = 0.65f))
                        .clickable { onTagClick(tag) }
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyVaultOnboarding(
    onCreateFirstNote: () -> Unit,
    onOpenDailyNote: () -> Unit,
    onImportMarkdown: () -> Unit,
    onOpenSync: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "START YOUR VAULT",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                letterSpacing = 1.2.sp
            ),
            color = AmberPrimary
        )
        Text(
            text = "A blank sheet of parchment, saved locally as plain Markdown.",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = ParchmentPrimary
        )
        Text(
            text = "Your notes live directly on this device with zero cloud lock-in. Create your first note, import existing .md files, or connect a local sync folder.",
            style = MaterialTheme.typography.bodyMedium,
            color = TaupeSecondary
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) {
            Button(
                onClick = onCreateFirstNote,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = OnAmber
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_create_note_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Note")
            }
            OutlinedButton(
                onClick = onOpenDailyNote,
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_daily_note_button")
            ) {
                Icon(Icons.Filled.Today, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Daily Note", color = ParchmentPrimary)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onImportMarkdown,
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_import_md_button")
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import .md", color = ParchmentPrimary)
            }
            OutlinedButton(
                onClick = onOpenSync,
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_sync_folder_button")
            ) {
                Icon(Icons.Filled.Sync, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sync Folder", color = ParchmentPrimary)
            }
        }

        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = EspressoHairline)
        OnboardingTipRow(
            syntax = "[[Note]]",
            description = "Link any two notes together to build automatic backlinks and populate the Graph."
        )
        HorizontalDivider(color = EspressoHairline)
        OnboardingTipRow(
            syntax = "#topic",
            description = "Add inline or YAML frontmatter tags to filter notes across folders instantly."
        )
        HorizontalDivider(color = EspressoHairline)
        OnboardingTipRow(
            syntax = "Find",
            description = "Tap Search in the bottom pill bar to jump by title, full text, or quick commands."
        )
    }
}

@Composable
private fun OnboardingTipRow(
    syntax: String,
    description: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = syntax,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = AmberGlow,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(AmberContainer.copy(alpha = 0.7f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = TaupeSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}
