package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.NoteEntity
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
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
    onRequestNewNoteInFolder: (String) -> Unit = {},
    onRequestRenameFolder: (String) -> Unit = {},
    onRequestDeleteFolder: (String, Int) -> Unit = { _, _ -> },
    onRequestMoveNoteDialog: (NoteEntity) -> Unit = {},
    onRequestDeleteNote: (NoteEntity) -> Unit = {},
    onOpenVaultSwitcher: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }
    val folderBounds = remember { mutableStateMapOf<String, Rect>() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var drawerRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootDropBounds by remember { mutableStateOf<Rect?>(null) }
    var draggingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var dragPointerInRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredDropTarget by remember { mutableStateOf<String?>(null) }

    var folderMenuTarget by remember { mutableStateOf<String?>(null) }
    var noteMenuTargetId by remember { mutableStateOf<String?>(null) }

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

    val groupedByFolder = remember(filteredNotes, state.folders, state.searchQuery) {
        val map = linkedMapOf<String, MutableList<NoteEntity>>()
        if (state.searchQuery.isBlank()) {
            state.folders.forEach { folder -> map[folder] = mutableListOf() }
        }
        filteredNotes.forEach { note ->
            map.getOrPut(note.folderPath) { mutableListOf() }.add(note)
        }
        map
    }

    val folders = remember(groupedByFolder) {
        groupedByFolder.keys.filter { it.isNotEmpty() }.sortedBy { it.lowercase() }
    }

    fun resolveDropTarget(note: NoteEntity, pointerInRoot: Offset): String? {
        if (note.folderPath.isNotEmpty() && rootDropBounds?.contains(pointerInRoot) == true) {
            return ""
        }
        return folders.firstOrNull { folder ->
            folder != note.folderPath && folderBounds[folder]?.contains(pointerInRoot) == true
        }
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
            // Soft Obsidian-style Vault Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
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

            // Vault Explorer Section Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (draggingNote != null) "Drop on a folder" else "Files",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (draggingNote != null) AmberPrimary else UmberMuted
                )
                Row {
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

            // Fixed Root Drop Zone (outside LazyColumn so dragging never shifts folder rows)
            val activeDrag = draggingNote
            AnimatedVisibility(visible = activeDrag != null && activeDrag.folderPath.isNotEmpty()) {
                val isRootHovered = hoveredDropTarget == ""
                DisposableEffect(Unit) {
                    onDispose { rootDropBounds = null }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .height(44.dp)
                        .onGloballyPositioned { rootDropBounds = it.boundsInRoot() }
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isRootHovered) AmberContainer else EspressoCard.copy(alpha = 0.7f)
                        )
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
                        text = "Move to root (no folder)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRootHovered) AmberGlow else TaupeSecondary
                    )
                }
            }

            // Collapsible Folder & Note Tree
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                val rootNotes = groupedByFolder[""].orEmpty()
                items(rootNotes, key = { "root_${it.id}" }) { note ->
                    SidebarNoteRow(
                        note = note,
                        isActive = state.destination == WorkspaceDestination.EDITOR && state.activeNote?.id == note.id,
                        isDragging = draggingNote?.id == note.id,
                        indentDp = 8,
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
                        onDeleteRequest = {
                            noteMenuTargetId = null
                            onRequestDeleteNote(note)
                        },
                        onDragStart = { startInRoot ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggingNote = note
                            dragPointerInRoot = startInRoot
                            hoveredDropTarget = resolveDropTarget(note, startInRoot)
                        },
                        onDragMove = { pointerInRoot ->
                            dragPointerInRoot = pointerInRoot
                            draggingNote?.let { active ->
                                hoveredDropTarget = resolveDropTarget(active, pointerInRoot)
                            }
                        },
                        onDragEnd = {
                            val active = draggingNote
                            val target = hoveredDropTarget
                            draggingNote = null
                            hoveredDropTarget = null
                            if (active != null && target != null && target != active.folderPath) {
                                onMoveNoteToFolder(active, target)
                            }
                        },
                        onDragCancel = {
                            draggingNote = null
                            hoveredDropTarget = null
                        },
                        onClick = { onSelectNote(note) }
                    )
                }

                folders.forEach { folder ->
                    val folderNotes = groupedByFolder[folder].orEmpty()
                    val isExpanded = expandedFolders[folder] ?: true
                    val depth = folder.count { it == '/' }
                    val totalFolderNoteCount = state.notes.count {
                        it.folderPath == folder || it.folderPath.startsWith("$folder/")
                    }
                    item(key = "folder_$folder") {
                        val isHovered = hoveredDropTarget == folder && draggingNote?.folderPath != folder
                        DisposableEffect(folder) {
                            onDispose { folderBounds.remove(folder) }
                        }
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .onGloballyPositioned { folderBounds[folder] = it.boundsInRoot() }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isHovered) AmberContainer else Color.Transparent)
                                    .then(
                                        if (isHovered) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = AmberPrimary,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                        } else Modifier
                                    )
                                    .combinedClickable(
                                        onClick = { expandedFolders[folder] = !isExpanded },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            folderMenuTarget = folder
                                        }
                                    )
                                    .padding(start = (8 + depth * 12).dp, end = 10.dp)
                                    .testTag("sidebar_folder_${folder.replace('/', '_')}")
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = if (isHovered) AmberGlow else UmberMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Outlined.FolderOpen else Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = if (isHovered) AmberPrimary else CopperSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = folder.substringAfterLast('/'),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isHovered) AmberGlow else ParchmentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = folderNotes.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isHovered) AmberPrimary else UmberMuted
                                )
                            }

                            DropdownMenu(
                                expanded = folderMenuTarget == folder,
                                onDismissRequest = { folderMenuTarget = null },
                                containerColor = EspressoElevated
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "New note here",
                                            color = ParchmentPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.NoteAdd,
                                            contentDescription = null,
                                            tint = AmberPrimary
                                        )
                                    },
                                    onClick = {
                                        folderMenuTarget = null
                                        onRequestNewNoteInFolder(folder)
                                    },
                                    modifier = Modifier.testTag("folder_menu_new_note")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Rename folder",
                                            color = ParchmentPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DriveFileRenameOutline,
                                            contentDescription = null,
                                            tint = TaupeSecondary
                                        )
                                    },
                                    onClick = {
                                        folderMenuTarget = null
                                        onRequestRenameFolder(folder)
                                    },
                                    modifier = Modifier.testTag("folder_menu_rename")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Delete folder",
                                            color = TerracottaError
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = TerracottaError
                                        )
                                    },
                                    onClick = {
                                        folderMenuTarget = null
                                        onRequestDeleteFolder(folder, totalFolderNoteCount)
                                    },
                                    modifier = Modifier.testTag("folder_menu_delete")
                                )
                            }
                        }
                    }
                    item(key = "folder_items_$folder") {
                        AnimatedVisibility(visible = isExpanded) {
                            Column {
                                if (folderNotes.isEmpty()) {
                                    Text(
                                        text = "Empty folder",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = UmberMuted,
                                        modifier = Modifier.padding(start = (42 + depth * 12).dp, top = 4.dp, bottom = 8.dp)
                                    )
                                } else {
                                    folderNotes.forEach { note ->
                                        SidebarNoteRow(
                                            note = note,
                                            isActive = state.destination == WorkspaceDestination.EDITOR && state.activeNote?.id == note.id,
                                            isDragging = draggingNote?.id == note.id,
                                            indentDp = 28 + depth * 12,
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
                                            onDeleteRequest = {
                                                noteMenuTargetId = null
                                                onRequestDeleteNote(note)
                                            },
                                            onDragStart = { startInRoot ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingNote = note
                                                dragPointerInRoot = startInRoot
                                                hoveredDropTarget = resolveDropTarget(note, startInRoot)
                                            },
                                            onDragMove = { pointerInRoot ->
                                                dragPointerInRoot = pointerInRoot
                                                draggingNote?.let { active ->
                                                    hoveredDropTarget = resolveDropTarget(active, pointerInRoot)
                                                }
                                            },
                                            onDragEnd = {
                                                val active = draggingNote
                                                val target = hoveredDropTarget
                                                draggingNote = null
                                                hoveredDropTarget = null
                                                if (active != null && target != null && target != active.folderPath) {
                                                    onMoveNoteToFolder(active, target)
                                                }
                                            },
                                            onDragCancel = {
                                                draggingNote = null
                                                hoveredDropTarget = null
                                            },
                                            onClick = { onSelectNote(note) }
                                        )
                                    }
                                }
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
                    label = "CSS",
                    icon = Icons.Filled.Palette,
                    selected = state.destination == WorkspaceDestination.SNIPPETS,
                    badge = null,
                    testTag = "drawer_nav_snippets",
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(WorkspaceDestination.SNIPPETS) }
                )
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

            // Obsidian-style Active Vault Switcher Footer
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

            // Floating Drag Ghost Pill
            val activeGhostNote = draggingNote
            if (activeGhostNote != null) {
                val liftPx = with(density) { 42.dp.roundToPx() }
                val xOffset = with(density) { 16.dp.roundToPx() }
                val relativeY = (dragPointerInRoot.y - drawerRootOrigin.y).roundToInt() - liftPx
                val clampedY = relativeY.coerceAtLeast(with(density) { 48.dp.roundToPx() })
                val destinationLabel = hoveredDropTarget?.let { target ->
                    if (target.isEmpty()) "Root" else target.substringAfterLast('/')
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
                            color = if (destinationLabel != null) AmberPrimary else EspressoHairline,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Article,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = activeGhostNote.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = ParchmentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (destinationLabel != null) {
                                Text(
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SidebarNoteRow(
    note: NoteEntity,
    isActive: Boolean,
    isDragging: Boolean,
    indentDp: Int,
    isMenuOpen: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onMoveToFolderRequest: () -> Unit,
    onDeleteRequest: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onClick: () -> Unit
) {
    var handleOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .alpha(if (isDragging) 0.4f else 1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isActive) AmberContainer.copy(alpha = 0.72f) else Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onOpenMenu
                )
                .padding(start = indentDp.dp, end = 0.dp)
                .testTag("sidebar_note_${note.id}")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Article,
                contentDescription = null,
                tint = if (isActive) AmberPrimary else UmberMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = note.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isActive) AmberPrimary else ParchmentPrimary.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (note.isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Pinned",
                    tint = CopperSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .onGloballyPositioned { handleOriginInRoot = it.positionInRoot() }
                    .semantics { contentDescription = "Drag ${note.title} to a folder" }
                    .pointerInput(note.id) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                onDragStart(handleOriginInRoot + startOffset)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                onDragMove(handleOriginInRoot + change.position)
                            },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragCancel() }
                        )
                    }
                    .testTag("sidebar_drag_handle_${note.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = null,
                    tint = UmberMuted.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = onDismissMenu,
            containerColor = EspressoElevated
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Move to folder",
                        color = ParchmentPrimary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                        contentDescription = null,
                        tint = AmberPrimary
                    )
                },
                onClick = onMoveToFolderRequest,
                modifier = Modifier.testTag("note_menu_move")
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Delete note",
                        color = TerracottaError
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = TerracottaError
                    )
                },
                onClick = onDeleteRequest,
                modifier = Modifier.testTag("note_menu_delete")
            )
        }
    }
}
