package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Tune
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
import com.example.ui.components.DockedTopBar
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.PlusJakartaSansFontFamily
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
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showFilterTray by remember { mutableStateOf(false) }

    val hasActiveFilter = state.activeFolderFilter != null || state.activeTagFilter != null
    val isSearchVisible = showSearchBar || state.searchQuery.isNotEmpty()
    val isFilterVisible = showFilterTray || hasActiveFilter

    val sortOrder = state.appPreferences.noteSortOrder
    val viewMode = state.appPreferences.noteViewMode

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        DockedTopBar(
            leading = if (showMenuButton) {
                {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("notes_open_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = palette.inkPrimary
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
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.notes.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.primaryInk,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.primaryContainer)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            },
            actions = {
                if (state.notes.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            if (showSearchBar && state.searchQuery.isNotEmpty()) {
                                onSearchChange("")
                            }
                            showSearchBar = !showSearchBar
                        },
                        modifier = Modifier.testTag("notes_toggle_search_button")
                    ) {
                        Icon(
                            imageVector = if (isSearchVisible) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = if (isSearchVisible) palette.primary else palette.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showFilterTray = !showFilterTray },
                            modifier = Modifier.testTag("notes_toggle_filter_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Filter and sort notes",
                                tint = if (isFilterVisible) palette.primary else palette.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (hasActiveFilter && !showFilterTray) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 11.dp, end = 11.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary)
                            )
                        }
                    }
                }
            }
        )

        // Docked collapsible search bar (never overlaps scrolled notes)
        AnimatedVisibility(
            visible = state.notes.isNotEmpty() && isSearchVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.canvas)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.sidebar)
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(12.dp))
                        .padding(start = 12.dp, end = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = palette.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = "Search notes…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.inkPrimary),
                            cursorBrush = SolidColor(palette.primary),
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
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = palette.hairline.copy(alpha = 0.6f))
            }
        }

        // Docked collapsible filter / sort / layout tray
        AnimatedVisibility(
            visible = state.notes.isNotEmpty() && isFilterVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.canvas)
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.folders.isNotEmpty() || state.tags.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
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
                                        selectedContainerColor = palette.primaryContainer,
                                        selectedLabelColor = palette.primaryInk,
                                        containerColor = palette.sidebar,
                                        labelColor = palette.inkSecondary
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
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    label = { Text(folder.substringAfterLast('/')) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primaryContainer,
                                        selectedLabelColor = palette.primaryInk,
                                        selectedLeadingIconColor = palette.primary,
                                        containerColor = palette.sidebar,
                                        labelColor = palette.inkSecondary,
                                        iconColor = palette.secondary
                                    ),
                                    border = null
                                )
                            }
                            items(state.tags.take(8), key = { "tchip_${it.tag}" }) { tagCount ->
                                val isSelected = state.activeTagFilter == tagCount.tag
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectTagFilter(if (isSelected) null else tagCount.tag) },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text("#${tagCount.tag}") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primaryContainer,
                                        selectedLabelColor = palette.primaryInk,
                                        containerColor = palette.sidebar,
                                        labelColor = palette.secondary
                                    ),
                                    border = null
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.sidebar)
                                    .border(0.75.dp, palette.hairline, RoundedCornerShape(10.dp))
                                    .clickable { sortMenuExpanded = true }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("notes_sort_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.cd_notes_sort),
                                    tint = palette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = sortOrder.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = palette.inkPrimary,
                                    maxLines = 1
                                )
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
                                                color = if (selected) palette.primary else palette.inkPrimary,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = palette.primary,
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

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (hasActiveFilter) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = palette.primary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onSelectFolderFilter(null)
                                            onSelectTagFilter(null)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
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
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = palette.hairline.copy(alpha = 0.6f))
            }
        }

        // Clean, unobstructed scrollable note viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp)
            ) {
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
                                tint = palette.inkMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_search_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.inkPrimary
                            )
                            Text(
                                text = stringResource(R.string.empty_search_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                // Pinned Section
                if (pinnedNotes.isNotEmpty()) {
                    item(key = "pinned_header") {
                        Text(
                            text = "Pinned",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = palette.primary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)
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
                                        thickness = 0.75.dp,
                                        color = palette.hairline.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // All / Recent Notes
                if (regularNotes.isNotEmpty()) {
                    if (pinnedNotes.isNotEmpty()) {
                        item(key = "recent_header") {
                            Text(
                                text = "Notes",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp
                                ),
                                color = palette.inkMuted,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)
                            )
                        }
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
                                        thickness = 0.75.dp,
                                        color = palette.hairline.copy(alpha = 0.5f),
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
    val palette = EmberTheme.palette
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
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact && note.excerpt.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = note.excerpt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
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
                    tint = if (note.isPinned) palette.primary else palette.inkMuted.copy(alpha = 0.45f),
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
                color = palette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            tags.take(2).forEach { tag ->
                Text(
                    text = "#$tag",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.secondaryContainer.copy(alpha = 0.65f))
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
        shape = RoundedCornerShape(14.dp),
        color = palette.sidebar,
        border = BorderStroke(
            0.75.dp,
            if (note.isPinned) palette.primary.copy(alpha = 0.5f) else palette.hairline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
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
                    color = palette.inkPrimary,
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
                        tint = if (note.isPinned) palette.primary else palette.inkMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (!compact && note.excerpt.isNotBlank()) {
                Text(
                    text = note.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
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
                    color = palette.inkMuted,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false)
                )
                tags.take(1).forEach { tag ->
                    Text(
                        text = "#$tag",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.secondaryContainer.copy(alpha = 0.65f))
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
    val palette = EmberTheme.palette
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 56.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.primaryContainer)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Article,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Your notes live here",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.inkPrimary
            )
            Text(
                text = "Simple Markdown notes stored privately on your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onCreateFirstNote,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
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
            OutlinedButton(
                onClick = onOpenDailyNote,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, palette.hairline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onboarding_daily_note_button")
            ) {
                Icon(Icons.Filled.Today, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Daily Note", color = palette.inkPrimary)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onImportMarkdown,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, palette.hairline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onboarding_import_md_button")
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import .md", color = palette.inkPrimary)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, palette.hairline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onboarding_sync_folder_button")
            ) {
                Icon(Icons.Filled.Sync, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sync folder", color = palette.inkPrimary)
            }
        }
    }
}
