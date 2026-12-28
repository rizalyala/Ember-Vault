package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.storage.NoteSortOrder
import com.example.data.storage.NoteViewMode
import com.example.ui.components.FLOATING_TOP_BAR_CONTENT_PADDING
import com.example.ui.components.FloatingTopBarOverlay
import com.example.ui.components.rememberFloatingBarScrollController
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.EspressoCanvas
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

@Composable
fun NotesOverviewScreen(
    state: VaultUiState,
    allLinks: List<NoteLinkEntity>,
    showMenuButton: Boolean,
    isRightSidebarOpen: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleRightSidebar: () -> Unit,
    onSelectNote: (NoteEntity) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onSearchChange: (String) -> Unit,
    onNavigate: (WorkspaceDestination) -> Unit,
    onOpenDailyNote: () -> Unit,
    onClearTagFilter: () -> Unit,
    onSelectTagFilter: (String?) -> Unit,
    onSelectFolderFilter: (String?) -> Unit,
    onCreateFirstNote: () -> Unit = {},
    onImportMarkdown: () -> Unit = {},
    onSortOrderChange: (NoteSortOrder) -> Unit = {},
    onViewModeChange: (NoteViewMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    val listState = rememberLazyListState()
    val barController = rememberFloatingBarScrollController(listState)
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val sortOrder = state.appPreferences.noteSortOrder
    val viewMode = state.appPreferences.noteViewMode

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

    val filteredNotes = remember(
        state.notes,
        state.searchQuery,
        state.activeTagFilter,
        state.activeFolderFilter,
        state.noteTagsMap,
        sortOrder
    ) {
        val q = state.searchQuery.trim().lowercase()
        val matched = state.notes.filter { note ->
            val matchesTag = state.activeTagFilter == null ||
                state.noteTagsMap[note.id].orEmpty().contains(state.activeTagFilter)
            val matchesFolder = state.activeFolderFilter == null ||
                note.folderPath == state.activeFolderFilter ||
                note.folderPath.startsWith("${state.activeFolderFilter}/")
            val matchesSearch = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.excerpt.lowercase().contains(q) ||
                note.folderPath.lowercase().contains(q) ||
                state.noteTagsMap[note.id].orEmpty().any { it.lowercase().contains(q.removePrefix("#")) }
            matchesTag && matchesFolder && matchesSearch
        }
        when (sortOrder) {
            NoteSortOrder.MODIFIED_DESC -> matched.sortedByDescending { it.modifiedAt }
            NoteSortOrder.MODIFIED_ASC -> matched.sortedBy { it.modifiedAt }
            NoteSortOrder.TITLE_ASC -> matched.sortedBy { it.title.lowercase(Locale.ROOT) }
            NoteSortOrder.TITLE_DESC -> matched.sortedByDescending { it.title.lowercase(Locale.ROOT) }
            NoteSortOrder.WORD_COUNT_DESC -> matched.sortedWith(
                compareByDescending<NoteEntity> { it.wordCount }.thenByDescending { it.modifiedAt }
            )
        }
    }

    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val regularNotes = remember(filteredNotes) { filteredNotes.filterNot { it.isPinned } }
    val pinnedRows = remember(pinnedNotes) { pinnedNotes.chunked(2) }
    val regularRows = remember(regularNotes) { regularNotes.chunked(2) }
    val compactRows = state.appPreferences.compactNoteRows

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .nestedScroll(barController.nestedScrollConnection),
                contentPadding = PaddingValues(top = FLOATING_TOP_BAR_CONTENT_PADDING, bottom = 116.dp)
            ) {
                // Soft translucent search pill matching the floating toolbar style
                if (state.notes.isNotEmpty()) {
                    item(key = "inline_search_bar") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.elevated.copy(alpha = if (palette.isDark) 0.72f else 0.80f))
                                .border(
                                    width = 0.75.dp,
                                    color = palette.hairline.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .padding(start = 16.dp, end = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                tint = UmberMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (state.searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search notes…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = UmberMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = state.searchQuery,
                                    onValueChange = onSearchChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = ParchmentPrimary),
                                    cursorBrush = SolidColor(AmberPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("notes_inline_search_input")
                                )
                            }
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchChange("") },
                                    modifier = Modifier.testTag("notes_inline_search_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = TaupeSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Clean tonal filter chips (keep 1-tap folder & tag switching always available)
                if (state.folders.isNotEmpty() || state.tags.isNotEmpty()) {
                    item(key = "filter_chips_row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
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
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text("All") },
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
                                    shape = RoundedCornerShape(999.dp),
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
                                    shape = RoundedCornerShape(999.dp),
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
                    }
                }

                // Empty State (onboarding guide when vault is empty vs filter empty message)
                if (state.notes.isEmpty()) {
                    item(key = "empty_vault_onboarding") {
                        EmptyVaultOnboarding(
                            onCreateFirstNote = onCreateFirstNote,
                            onOpenDailyNote = onOpenDailyNote,
                            onImportMarkdown = onImportMarkdown,
                            onOpenSettings = { onNavigate(WorkspaceDestination.SETTINGS) }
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
                                imageVector = Icons.AutoMirrored.Outlined.Article,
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

                // Sort dropdown pill + Grid/List toggle
                if (state.notes.isNotEmpty() && filteredNotes.isNotEmpty()) {
                    item(key = "sort_and_view_row") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        ) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.elevated.copy(alpha = if (palette.isDark) 0.72f else 0.84f),
                                    border = androidx.compose.foundation.BorderStroke(
                                        0.75.dp,
                                        palette.hairline.copy(alpha = 0.75f)
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { sortMenuExpanded = true }
                                        .testTag("notes_sort_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                                            contentDescription = stringResource(R.string.cd_notes_sort),
                                            tint = AmberPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = sortOrder.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                            color = ParchmentPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false },
                                    containerColor = palette.elevated
                                ) {
                                    NoteSortOrder.entries.forEach { option ->
                                        val selected = option == sortOrder
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    color = if (selected) AmberPrimary else ParchmentPrimary,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            },
                                            trailingIcon = if (selected) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = null,
                                                        tint = AmberPrimary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else null,
                                            onClick = {
                                                sortMenuExpanded = false
                                                onSortOrderChange(option)
                                            },
                                            modifier = Modifier.testTag("notes_sort_option_${option.name}")
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.elevated.copy(alpha = if (palette.isDark) 0.72f else 0.84f),
                                border = androidx.compose.foundation.BorderStroke(
                                    0.75.dp,
                                    palette.hairline.copy(alpha = 0.75f)
                                )
                            ) {
                                IconButton(
                                    onClick = {
                                        onViewModeChange(
                                            if (viewMode == NoteViewMode.LIST) NoteViewMode.GRID else NoteViewMode.LIST
                                        )
                                    },
                                    modifier = Modifier.testTag("notes_view_mode_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (viewMode == NoteViewMode.LIST) {
                                            Icons.Outlined.GridView
                                        } else {
                                            Icons.AutoMirrored.Rounded.ViewList
                                        },
                                        contentDescription = stringResource(
                                            if (viewMode == NoteViewMode.LIST) R.string.cd_notes_view_grid
                                            else R.string.cd_notes_view_list
                                        ),
                                        tint = TaupeSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Pinned Section
                if (pinnedNotes.isNotEmpty()) {
                    item(key = "pinned_header") {
                        Text(
                            text = "Pinned",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = AmberPrimary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp)
                        )
                    }
                    if (viewMode == NoteViewMode.GRID) {
                        itemsIndexed(pinnedRows, key = { idx, pair -> "pingrid_${idx}_${pair.first().id}" }) { _, rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                            ) {
                                rowItems.forEach { note ->
                                    NoteGridCard(
                                        note = note,
                                        tags = state.noteTagsMap[note.id].orEmpty().toList().sorted(),
                                        compact = compactRows,
                                        onClick = { onSelectNote(note) },
                                        onTogglePin = { onTogglePin(note) },
                                        onTagClick = { onSelectTagFilter(it) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        itemsIndexed(pinnedNotes, key = { _, it -> "pin_${it.id}" }) { index, note ->
                            Column {
                                NoteOverviewRow(
                                    note = note,
                                    tags = state.noteTagsMap[note.id].orEmpty().toList().sorted(),
                                    compact = compactRows,
                                    onClick = { onSelectNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onTagClick = { onSelectTagFilter(it) }
                                )
                                if (index < pinnedNotes.lastIndex || regularNotes.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = EspressoHairline.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent / All Notes
                if (regularNotes.isNotEmpty()) {
                    item(key = "recent_header") {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = UmberMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)
                        )
                    }
                    if (viewMode == NoteViewMode.GRID) {
                        itemsIndexed(regularRows, key = { idx, pair -> "notegrid_${idx}_${pair.first().id}" }) { _, rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                            ) {
                                rowItems.forEach { note ->
                                    NoteGridCard(
                                        note = note,
                                        tags = state.noteTagsMap[note.id].orEmpty().toList().sorted(),
                                        compact = compactRows,
                                        onClick = { onSelectNote(note) },
                                        onTogglePin = { onTogglePin(note) },
                                        onTagClick = { onSelectTagFilter(it) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        itemsIndexed(regularNotes, key = { _, it -> "note_${it.id}" }) { index, note ->
                            Column {
                                NoteOverviewRow(
                                    note = note,
                                    tags = state.noteTagsMap[note.id].orEmpty().toList().sorted(),
                                    compact = compactRows,
                                    onClick = { onSelectNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onTagClick = { onSelectTagFilter(it) }
                                )
                                if (index < regularNotes.lastIndex) {
                                    HorizontalDivider(
                                        color = EspressoHairline.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingTopBarOverlay(
            visible = barController.isVisible,
            isScrolled = barController.isScrolled,
            leading = if (showMenuButton) {
                {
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
            } else null,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = ParchmentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.notes.size == 1) "1" else "${state.notes.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AmberGlow,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AmberContainer.copy(alpha = 0.85f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { onNavigate(WorkspaceDestination.SETTINGS) },
                    modifier = Modifier.testTag("notes_top_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.nav_settings),
                        tint = TaupeSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleRightSidebar,
                    modifier = Modifier.testTag("notes_toggle_context_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewSidebar,
                        contentDescription = stringResource(R.string.cd_open_context_sidebar),
                        tint = if (isRightSidebarOpen) AmberPrimary else TaupeSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun NoteOverviewRow(
    note: NoteEntity,
    tags: List<String>,
    compact: Boolean,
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
            .padding(
                start = 20.dp,
                end = 8.dp,
                top = if (compact) 8.dp else 13.dp,
                bottom = if (compact) 8.dp else 13.dp
            )
            .testTag("note_card_${note.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = ParchmentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact && note.excerpt.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = note.excerpt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaupeSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 6.dp)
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
                    tint = if (note.isPinned) AmberPrimary else UmberMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp)
        ) {
            Text(
                text = if (note.folderPath.isNotEmpty()) {
                    "$dateLabel · ${note.folderPath.substringAfterLast('/')}"
                } else {
                    dateLabel
                },
                style = MaterialTheme.typography.labelSmall,
                color = UmberMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            tags.take(2).forEach { tag ->
                Text(
                    text = "#$tag",
                    style = MaterialTheme.typography.labelSmall,
                    color = CopperSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(CopperContainer.copy(alpha = 0.55f))
                        .clickable { onTagClick(tag) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun NoteGridCard(
    note: NoteEntity,
    tags: List<String>,
    compact: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    val dateLabel = remember(note.modifiedAt) {
        SimpleDateFormat("MMM d", Locale.US).format(Date(note.modifiedAt))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.elevated.copy(alpha = if (palette.isDark) 0.85f else 0.96f),
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            if (note.isPinned) AmberPrimary.copy(alpha = 0.45f) else palette.hairline.copy(alpha = 0.8f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("note_grid_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = ParchmentPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp)
                )
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("grid_pin_note_${note.id}")
                ) {
                    Icon(
                        imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.cd_pin_note),
                        tint = if (note.isPinned) AmberPrimary else UmberMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (!compact && note.excerpt.isNotBlank()) {
                Text(
                    text = note.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    color = TaupeSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp, top = 2.dp, bottom = 8.dp)
                )
            } else {
                Spacer(Modifier.height(6.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = UmberMuted,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false)
                )
                tags.take(1).forEach { tag ->
                    Text(
                        text = "#$tag",
                        style = MaterialTheme.typography.labelSmall,
                        color = CopperSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(CopperContainer.copy(alpha = 0.55f))
                            .clickable { onTagClick(tag) }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultOnboarding(
    onCreateFirstNote: () -> Unit,
    onOpenDailyNote: () -> Unit,
    onImportMarkdown: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(AmberContainer.copy(alpha = 0.8f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Article,
                contentDescription = null,
                tint = AmberPrimary,
                modifier = Modifier.size(30.dp)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Your notes live here",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = ParchmentPrimary
            )
            Text(
                text = "Simple Markdown notes stored privately on your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = TaupeSecondary
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onCreateFirstNote,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = OnAmber
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onboarding_create_note_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Note")
            }
            Button(
                onClick = onOpenDailyNote,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EspressoSidebar,
                    contentColor = ParchmentPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onboarding_daily_note_button")
            ) {
                Icon(Icons.Filled.Today, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Daily Note")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onImportMarkdown,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onboarding_import_md_button")
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import .md", color = ParchmentPrimary)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onboarding_sync_folder_button")
            ) {
                Icon(Icons.Filled.Sync, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sync folder", color = ParchmentPrimary)
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tip: type [[Note]] to link ideas or #tag to organize.",
            style = MaterialTheme.typography.labelMedium,
            color = UmberMuted,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(EspressoSidebar.copy(alpha = 0.75f))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
