package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.storage.FileTreeRow
import com.example.data.storage.FolderTreeEngine
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted
import kotlin.math.roundToInt

private sealed class DragPayload {
    data class NoteItem(val note: NoteEntity) : DragPayload()
    data class FolderItem(val folderPath: String, val name: String) : DragPayload()

    val isNested: Boolean
        get() = when (this) {
            is NoteItem -> note.folderPath.isNotEmpty()
            is FolderItem -> FolderTreeEngine.parentPath(folderPath).isNotEmpty()
        }

    val title: String
        get() = when (this) {
            is NoteItem -> note.title
            is FolderItem -> name
        }
}

private sealed class DropTargetResult {
    data object None : DropTargetResult()
    data class Valid(val targetParentPath: String) : DropTargetResult()
    data class BlockedCycle(val folderPath: String) : DropTargetResult()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SidebarDrawerContent(
    state: VaultUiState,
    onNavigate: (WorkspaceDestination) -> Unit,
    onSelectNote: (NoteEntity) -> Unit,
    onSearchChange: (String) -> Unit,
    onRequestNewFolder: () -> Unit,
    onRequestNewNote: () -> Unit,
    onMoveNoteToFolder: (NoteEntity, String) -> Unit = { _, _ -> },
    onMoveFolderToParent: (String, String) -> Unit = { _, _ -> },
    onRequestNewNoteInFolder: (String) -> Unit = {},
    onRequestNewSubfolder: (String) -> Unit = {},
    onRequestMoveFolderDialog: (String) -> Unit = {},
    onRequestRenameFolder: (String) -> Unit = {},
    onRequestDeleteFolder: (String, Int) -> Unit = { _, _ -> },
    onRequestMoveNoteDialog: (NoteEntity) -> Unit = {},
    onDuplicateNote: (NoteEntity) -> Unit = {},
    onRequestDeleteNote: (NoteEntity) -> Unit = {},
    onRequestBatchMoveNotes: (Set<String>) -> Unit = {},
    onRequestBatchDeleteNotes: (Set<String>) -> Unit = {},
    onOpenVaultSwitcher: () -> Unit = {},
    folderExpandRequest: Pair<String, Long>? = null,
    clearSelectionToken: Long = 0L,
    modifier: Modifier = Modifier
) {
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }
    val folderBounds = remember { mutableStateMapOf<String, Rect>() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var drawerRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootDropBounds by remember { mutableStateOf<Rect?>(null) }
    var activeDrag by remember { mutableStateOf<DragPayload?>(null) }
    var dragPointerInRoot by remember { mutableStateOf(Offset.Zero) }
    var dropTargetResult by remember { mutableStateOf<DropTargetResult>(DropTargetResult.None) }

    var folderMenuTarget by remember { mutableStateOf<String?>(null) }
    var noteMenuTargetId by remember { mutableStateOf<String?>(null) }

    var isSelectMode by remember { mutableStateOf(false) }
    var selectedNoteIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler(enabled = isSelectMode) {
        isSelectMode = false
        selectedNoteIds = emptySet()
    }

    // Automatically expand a parent folder (and its ancestors) after creating a subfolder
    LaunchedEffect(folderExpandRequest) {
        val req = folderExpandRequest ?: return@LaunchedEffect
        val path = FolderTreeEngine.normalizePath(req.first)
        if (path.isNotEmpty()) {
            FolderTreeEngine.ancestorPaths(path).forEach { expandedFolders[it] = true }
            expandedFolders[path] = true
        }
    }

    // Clear selection when a batch move or delete completes externally
    LaunchedEffect(clearSelectionToken) {
        if (clearSelectionToken > 0L) {
            isSelectMode = false
            selectedNoteIds = emptySet()
        }
    }

    // Drop stale IDs from selection if notes were removed
    val existingNoteIds = remember(state.notes) { state.notes.map { it.id }.toSet() }
    LaunchedEffect(existingNoteIds) {
        val pruned = selectedNoteIds.intersect(existingNoteIds)
        if (pruned.size != selectedNoteIds.size) {
            selectedNoteIds = pruned
        }
    }

    val filteredNotes = remember(state.notes, state.searchQuery) {
        val q = state.searchQuery.trim().lowercase()
        if (q.isEmpty()) state.notes
        else state.notes.filter { note ->
            note.title.lowercase().contains(q) ||
                note.excerpt.lowercase().contains(q) ||
                note.folderPath.lowercase().contains(q) ||
                state.noteTagsMap[note.id].orEmpty().any { it.contains(q.removePrefix("#")) }
        }
    }

    val allFolderPaths = remember(state.notes, state.folders) {
        FolderTreeEngine.allExpandableFolderPaths(state.notes, state.folders)
    }

    // Build snapshot map so Compose tracks expansion changes cleanly
    val expansionSnapshot = remember(allFolderPaths, expandedFolders.toMap()) {
        allFolderPaths.associateWith { expandedFolders[it] ?: true }
    }

    val visibleRows = remember(filteredNotes, state.folders, expansionSnapshot, state.searchQuery) {
        FolderTreeEngine.buildVisibleRows(
            notes = filteredNotes,
            folders = state.folders,
            expandedMap = expansionSnapshot,
            searchQuery = state.searchQuery
        )
    }

    val visibleFolderPaths = remember(visibleRows) {
        visibleRows.filterIsInstance<FileTreeRow.FolderRow>().map { it.path }
    }

    val anyFolderExpanded = remember(allFolderPaths, expansionSnapshot) {
        allFolderPaths.any { expansionSnapshot[it] ?: true }
    }

    fun resolveDropTarget(payload: DragPayload, pointerInRoot: Offset): DropTargetResult {
        if (payload.isNested && rootDropBounds?.contains(pointerInRoot) == true) {
            return DropTargetResult.Valid("")
        }
        val hitFolder = visibleFolderPaths.firstOrNull { folder ->
            folderBounds[folder]?.contains(pointerInRoot) == true
        } ?: return DropTargetResult.None

        return when (payload) {
            is DragPayload.NoteItem -> {
                if (hitFolder == payload.note.folderPath) DropTargetResult.None
                else DropTargetResult.Valid(hitFolder)
            }
            is DragPayload.FolderItem -> {
                when {
                    FolderTreeEngine.isSameOrDescendant(hitFolder, payload.folderPath) ->
                        DropTargetResult.BlockedCycle(hitFolder)
                    hitFolder == FolderTreeEngine.parentPath(payload.folderPath) ->
                        DropTargetResult.None
                    else -> DropTargetResult.Valid(hitFolder)
                }
            }
        }
    }

    fun finishDrag() {
        val payload = activeDrag
        val target = dropTargetResult
        activeDrag = null
        dropTargetResult = DropTargetResult.None
        if (payload != null && target is DropTargetResult.Valid) {
            when (payload) {
                is DragPayload.NoteItem -> {
                    if (target.targetParentPath != payload.note.folderPath) {
                        onMoveNoteToFolder(payload.note, target.targetParentPath)
                    }
                }
                is DragPayload.FolderItem -> {
                    if (FolderTreeEngine.canMoveFolder(payload.folderPath, target.targetParentPath)) {
                        onMoveFolderToParent(payload.folderPath, target.targetParentPath)
                    }
                }
            }
        }
    }

    fun exitSelectMode() {
        isSelectMode = false
        selectedNoteIds = emptySet()
    }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(296.dp)
            .border(width = 0.75.dp, color = EspressoHairline.copy(alpha = 0.4f)),
        color = EspressoSidebar
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { drawerRootOrigin = it.positionInRoot() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Soft Vault Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    UtekuBrandLogo(
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("drawer_brand_logo")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ParchmentPrimary
                        )
                        Text(
                            text = if (state.syncSettings.folderName != null) {
                                "Synced · ${state.syncSettings.folderName}"
                            } else {
                                "Saved on device"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.syncSettings.folderUri != null) SageSuccess else UmberMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { onNavigate(WorkspaceDestination.SETTINGS) }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.syncSettings.folderUri != null) SageSuccess else UmberMuted.copy(alpha = 0.45f))
                    )
                }

                HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f))

                // 4 Primary Navigation Destinations
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    DrawerNavItem(
                        label = stringResource(R.string.nav_notes),
                        icon = if (state.destination == WorkspaceDestination.NOTES || state.destination == WorkspaceDestination.EDITOR) {
                            Icons.AutoMirrored.Filled.LibraryBooks
                        } else Icons.AutoMirrored.Outlined.LibraryBooks,
                        selected = state.destination == WorkspaceDestination.NOTES || state.destination == WorkspaceDestination.EDITOR,
                        badge = state.notes.size.toString(),
                        testTag = "drawer_nav_notes",
                        onClick = { onNavigate(WorkspaceDestination.NOTES) }
                    )
                    DrawerNavItem(
                        label = stringResource(R.string.nav_graph),
                        icon = if (state.destination == WorkspaceDestination.GRAPH) Icons.Filled.Hub else Icons.Outlined.Hub,
                        selected = state.destination == WorkspaceDestination.GRAPH,
                        testTag = "drawer_nav_graph",
                        onClick = { onNavigate(WorkspaceDestination.GRAPH) }
                    )
                    DrawerNavItem(
                        label = stringResource(R.string.nav_tags),
                        icon = if (state.destination == WorkspaceDestination.TAGS) Icons.Filled.Tag else Icons.Outlined.Tag,
                        selected = state.destination == WorkspaceDestination.TAGS,
                        badge = state.tags.size.takeIf { it > 0 }?.toString(),
                        testTag = "drawer_nav_tags",
                        onClick = { onNavigate(WorkspaceDestination.TAGS) }
                    )
                    DrawerNavItem(
                        label = stringResource(R.string.nav_settings),
                        icon = if (state.destination == WorkspaceDestination.SETTINGS || state.destination == WorkspaceDestination.SYNC) {
                            Icons.Filled.Settings
                        } else Icons.Outlined.Settings,
                        selected = state.destination == WorkspaceDestination.SETTINGS || state.destination == WorkspaceDestination.SYNC,
                        testTag = "drawer_nav_settings",
                        onClick = { onNavigate(WorkspaceDestination.SETTINGS) }
                    )
                }

                HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))

                // Soft Pill Sidebar Search Input
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(EspressoCard.copy(alpha = 0.8f))
                        .padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = UmberMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = "Find a note…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UmberMuted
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
                                .testTag("sidebar_search_input")
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("sidebar_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = TaupeSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Vault Explorer Section Header with Expand/Collapse All, Multi-Select, New Folder, New Note
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            isSelectMode -> "${selectedNoteIds.size} selected"
                            activeDrag != null -> "Drop on a folder"
                            else -> "Files"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            isSelectMode -> AmberGlow
                            activeDrag != null -> AmberPrimary
                            else -> UmberMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isSelectMode) {
                        IconButton(
                            onClick = { exitSelectMode() },
                            modifier = Modifier.testTag("sidebar_exit_select_mode")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_exit_select_mode),
                                tint = TaupeSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (allFolderPaths.isNotEmpty() && state.searchQuery.isBlank()) {
                                IconButton(
                                    onClick = {
                                        val nextExpanded = !anyFolderExpanded
                                        allFolderPaths.forEach { path ->
                                            expandedFolders[path] = nextExpanded
                                        }
                                    },
                                    modifier = Modifier.testTag("sidebar_expand_collapse_all_button")
                                ) {
                                    Icon(
                                        imageVector = if (anyFolderExpanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
                                        contentDescription = stringResource(
                                            if (anyFolderExpanded) R.string.cd_collapse_all_folders
                                            else R.string.cd_expand_all_folders
                                        ),
                                        tint = TaupeSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (filteredNotes.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        isSelectMode = true
                                        selectedNoteIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("sidebar_select_mode_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Checklist,
                                        contentDescription = stringResource(R.string.cd_select_files),
                                        tint = TaupeSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onRequestNewFolder,
                                modifier = Modifier.testTag("sidebar_new_folder_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CreateNewFolder,
                                    contentDescription = "Create new folder",
                                    tint = TaupeSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onRequestNewNote,
                                modifier = Modifier.testTag("sidebar_new_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.cd_new_note),
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Fixed Root Drop Zone (outside LazyColumn so dragging never shifts rows)
                val currentDrag = activeDrag
                AnimatedVisibility(visible = currentDrag != null && currentDrag.isNested) {
                    val isRootHovered = (dropTargetResult as? DropTargetResult.Valid)?.targetParentPath == ""
                    DisposableEffect(Unit) {
                        onDispose { rootDropBounds = null }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .height(48.dp)
                            .onGloballyPositioned { rootDropBounds = it.boundsInRoot() }
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isRootHovered) AmberContainer else EspressoCard.copy(alpha = 0.7f))
                            .border(
                                width = if (isRootHovered) 1.5.dp else 1.dp,
                                color = if (isRootHovered) AmberPrimary else EspressoHairline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .testTag("sidebar_root_drop_zone")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                            contentDescription = null,
                            tint = if (isRootHovered) AmberGlow else TaupeSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.move_to_root_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isRootHovered) AmberGlow else TaupeSecondary
                        )
                    }
                }

                // True Collapsible Nested Tree (folders first A-Z, then notes A-Z at every level)
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    items(visibleRows, key = { it.key }) { row ->
                        when (row) {
                            is FileTreeRow.FolderRow -> {
                                val isHovered = (dropTargetResult as? DropTargetResult.Valid)?.targetParentPath == row.path
                                val isBlocked = (dropTargetResult as? DropTargetResult.BlockedCycle)?.folderPath == row.path
                                val isFolderDragging = (activeDrag as? DragPayload.FolderItem)?.folderPath == row.path
                                val folderSelState = when {
                                    row.descendantNoteIds.isEmpty() -> ToggleableState.Off
                                    row.descendantNoteIds.all { selectedNoteIds.contains(it) } -> ToggleableState.On
                                    row.descendantNoteIds.any { selectedNoteIds.contains(it) } -> ToggleableState.Indeterminate
                                    else -> ToggleableState.Off
                                }
                                DisposableEffect(row.path) {
                                    onDispose { folderBounds.remove(row.path) }
                                }
                                SidebarFolderRow(
                                    row = row,
                                    isDragging = isFolderDragging,
                                    isDropHovered = isHovered,
                                    isDropBlocked = isBlocked,
                                    isSelectMode = isSelectMode,
                                    selectionState = folderSelState,
                                    isMenuOpen = folderMenuTarget == row.path,
                                    onBoundsChanged = { folderBounds[row.path] = it },
                                    onToggleExpand = { expandedFolders[row.path] = !row.isExpanded },
                                    onToggleSelectSubtree = {
                                        val allSelected = row.descendantNoteIds.isNotEmpty() &&
                                            row.descendantNoteIds.all { selectedNoteIds.contains(it) }
                                        selectedNoteIds = if (allSelected) {
                                            selectedNoteIds - row.descendantNoteIds
                                        } else {
                                            selectedNoteIds + row.descendantNoteIds
                                        }
                                    },
                                    onOpenMenu = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        folderMenuTarget = row.path
                                    },
                                    onDismissMenu = { folderMenuTarget = null },
                                    onNewNoteHere = {
                                        folderMenuTarget = null
                                        onRequestNewNoteInFolder(row.path)
                                    },
                                    onNewSubfolder = {
                                        folderMenuTarget = null
                                        onRequestNewSubfolder(row.path)
                                    },
                                    onMoveFolder = {
                                        folderMenuTarget = null
                                        onRequestMoveFolderDialog(row.path)
                                    },
                                    onRenameFolder = {
                                        folderMenuTarget = null
                                        onRequestRenameFolder(row.path)
                                    },
                                    onDeleteFolder = {
                                        folderMenuTarget = null
                                        onRequestDeleteFolder(row.path, row.recursiveNoteCount)
                                    },
                                    onDragStart = { startInRoot ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val payload = DragPayload.FolderItem(row.path, row.name)
                                        activeDrag = payload
                                        dragPointerInRoot = startInRoot
                                        dropTargetResult = resolveDropTarget(payload, startInRoot)
                                    },
                                    onDragMove = { pointerInRoot ->
                                        dragPointerInRoot = pointerInRoot
                                        activeDrag?.let { payload ->
                                            dropTargetResult = resolveDropTarget(payload, pointerInRoot)
                                        }
                                    },
                                    onDragEnd = { finishDrag() },
                                    onDragCancel = {
                                        activeDrag = null
                                        dropTargetResult = DropTargetResult.None
                                    }
                                )
                            }

                            is FileTreeRow.NoteRow -> {
                                val note = row.note
                                val isNoteDragging = (activeDrag as? DragPayload.NoteItem)?.note?.id == note.id
                                SidebarNoteRow(
                                    note = note,
                                    depth = row.depth,
                                    isActive = state.destination == WorkspaceDestination.EDITOR && state.activeNote?.id == note.id,
                                    isDragging = isNoteDragging,
                                    isSelectMode = isSelectMode,
                                    isSelected = selectedNoteIds.contains(note.id),
                                    isMenuOpen = noteMenuTargetId == note.id,
                                    onOpenMenu = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        noteMenuTargetId = note.id
                                    },
                                    onDismissMenu = { noteMenuTargetId = null },
                                    onMoveToFolderRequest = {
                                        noteMenuTargetId = null
                                        onRequestMoveNoteDialog(note)
                                    },
                                    onDuplicateRequest = {
                                        noteMenuTargetId = null
                                        onDuplicateNote(note)
                                    },
                                    onDeleteRequest = {
                                        noteMenuTargetId = null
                                        onRequestDeleteNote(note)
                                    },
                                    onToggleSelect = {
                                        selectedNoteIds = if (selectedNoteIds.contains(note.id)) {
                                            selectedNoteIds - note.id
                                        } else {
                                            selectedNoteIds + note.id
                                        }
                                    },
                                    onDragStart = { startInRoot ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val payload = DragPayload.NoteItem(note)
                                        activeDrag = payload
                                        dragPointerInRoot = startInRoot
                                        dropTargetResult = resolveDropTarget(payload, startInRoot)
                                    },
                                    onDragMove = { pointerInRoot ->
                                        dragPointerInRoot = pointerInRoot
                                        activeDrag?.let { payload ->
                                            dropTargetResult = resolveDropTarget(payload, pointerInRoot)
                                        }
                                    },
                                    onDragEnd = { finishDrag() },
                                    onDragCancel = {
                                        activeDrag = null
                                        dropTargetResult = DropTargetResult.None
                                    },
                                    onClick = { onSelectNote(note) }
                                )
                            }

                            is FileTreeRow.EmptyFolderHintRow -> {
                                SidebarEmptyFolderHintRow(depth = row.depth)
                            }
                        }
                    }
                }

                // Contextual Multi-Select Batch Action Bar
                AnimatedVisibility(visible = isSelectMode) {
                    val allVisibleIds = filteredNotes.map { it.id }.toSet()
                    val allSelected = allVisibleIds.isNotEmpty() && selectedNoteIds.containsAll(allVisibleIds)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EspressoCard)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("sidebar_batch_action_bar")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = {
                                    selectedNoteIds = if (allSelected) emptySet() else allVisibleIds
                                },
                                modifier = Modifier.testTag("batch_select_all_toggle")
                            ) {
                                Text(
                                    text = stringResource(
                                        if (allSelected) R.string.batch_clear_selection
                                        else R.string.batch_select_all
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AmberGlow
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { onRequestBatchMoveNotes(selectedNoteIds) },
                                    enabled = selectedNoteIds.isNotEmpty(),
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = AmberPrimary,
                                        disabledContentColor = UmberMuted.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.testTag("batch_move_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.batch_move),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                TextButton(
                                    onClick = { onRequestBatchDeleteNotes(selectedNoteIds) },
                                    enabled = selectedNoteIds.isNotEmpty(),
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = TerracottaError,
                                        disabledContentColor = UmberMuted.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.testTag("batch_delete_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.batch_delete),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                // Tucked Vault Tools Footer
                HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    TuckedToolChip(
                        label = "Health",
                        icon = Icons.Filled.HealthAndSafety,
                        selected = state.destination == WorkspaceDestination.HEALTH,
                        badge = state.healthReport.totalActionableIssues.takeIf { it > 0 }?.toString(),
                        testTag = "drawer_nav_health",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(WorkspaceDestination.HEALTH) }
                    )
                    TuckedToolChip(
                        label = "Trash",
                        icon = Icons.Filled.DeleteOutline,
                        selected = state.destination == WorkspaceDestination.TRASH,
                        badge = state.trashItems.size.takeIf { it > 0 }?.toString(),
                        testTag = "drawer_nav_trash",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(WorkspaceDestination.TRASH) }
                    )
                }

                // Active Vault Switcher Footer
                HorizontalDivider(color = EspressoHairline.copy(alpha = 0.45f))
                val activeVault = state.activeVault
                Surface(
                    onClick = onOpenVaultSwitcher,
                    color = EspressoSidebar,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("drawer_vault_switcher_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmberContainer)
                        ) {
                            Text(
                                text = activeVault?.initials() ?: "UT",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = AmberGlow
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeVault?.name ?: "Uteku",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ParchmentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (activeVault?.isLinked == true) SageSuccess else UmberMuted.copy(alpha = 0.6f))
                                )
                                Text(
                                    text = "${activeVault?.noteCount ?: state.notes.size} note${if ((activeVault?.noteCount ?: state.notes.size) == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = UmberMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (state.vaults.size > 1) {
                                    Text(
                                        text = "· ${state.vaults.size} vaults",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = UmberMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.UnfoldMore,
                            contentDescription = stringResource(R.string.vault_switcher_cd),
                            tint = TaupeSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Floating Drag Ghost Pill (note or folder + valid / blocked cycle indicator)
            val ghost = activeDrag
            if (ghost != null) {
                val liftPx = with(density) { 42.dp.roundToPx() }
                val xOffset = with(density) { 16.dp.roundToPx() }
                val relativeY = (dragPointerInRoot.y - drawerRootOrigin.y).roundToInt() - liftPx
                val clampedY = relativeY.coerceAtLeast(with(density) { 48.dp.roundToPx() })
                val isBlocked = dropTargetResult is DropTargetResult.BlockedCycle
                val destinationLabel = (dropTargetResult as? DropTargetResult.Valid)?.targetParentPath?.let { target ->
                    if (target.isEmpty()) "Root" else FolderTreeEngine.leafName(target)
                }
                val ghostBorderColor = when {
                    isBlocked -> TerracottaError
                    destinationLabel != null -> AmberPrimary
                    else -> EspressoHairline
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EspressoElevated,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .offset { IntOffset(xOffset, clampedY) }
                        .zIndex(10f)
                        .padding(end = 16.dp)
                        .border(
                            width = 1.dp,
                            color = ghostBorderColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isBlocked -> Icons.Filled.Block
                                ghost is DragPayload.FolderItem -> Icons.Filled.Folder
                                else -> Icons.AutoMirrored.Outlined.Article
                            },
                            contentDescription = null,
                            tint = if (isBlocked) TerracottaError else AmberPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = ghost.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = ParchmentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            when {
                                isBlocked -> Text(
                                    text = stringResource(R.string.move_blocked_cycle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TerracottaError
                                )
                                destinationLabel != null -> Text(
                                    text = "Move to $destinationLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberPrimary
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
private fun DrawerNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badge: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = if (selected) AmberContainer else Color.Transparent
    val iconColor = if (selected) AmberGlow else TaupeSecondary
    val textColor = if (selected) ParchmentPrimary else TaupeSecondary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) AmberPrimary else UmberMuted
            )
        }
    }
}

@Composable
private fun TuckedToolChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badge: String?,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) AmberContainer else EspressoCard.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) AmberGlow else TaupeSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (badge != null) "$label $badge" else label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) AmberGlow else TaupeSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
