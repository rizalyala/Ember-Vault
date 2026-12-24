package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NoteEntity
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
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted

@Composable
fun SidebarDrawerContent(
    state: VaultUiState,
    onNavigate: (WorkspaceDestination) -> Unit,
    onSelectNote: (NoteEntity) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectTag: (String) -> Unit,
    onRequestNewFolder: () -> Unit,
    onRequestNewNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }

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

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(304.dp)
            .border(width = 1.dp, color = EspressoHairline),
        color = EspressoSidebar
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Atmospheric Vault Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(EspressoCanvas)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_parchment_constellation_1798080990692),
                    contentDescription = stringResource(R.string.cd_vault_emblem),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.85f
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    EspressoSidebar.copy(alpha = 0.86f),
                                    EspressoSidebar
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = ParchmentPrimary
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(EspressoCard.copy(alpha = 0.9f))
                            .clickable { onNavigate(WorkspaceDestination.SYNC) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.syncSettings.folderUri != null) SageSuccess else UmberMuted
                                )
                        )
                        Text(
                            text = if (state.syncSettings.folderName != null) {
                                "Sync: ${state.syncSettings.folderName}"
                            } else {
                                "${state.notes.size} local notes"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = TaupeSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary Navigation
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                DrawerNavItem(
                    label = stringResource(R.string.nav_notes),
                    icon = if (state.destination == WorkspaceDestination.NOTES || state.destination == WorkspaceDestination.EDITOR) {
                        Icons.Filled.LibraryBooks
                    } else Icons.Outlined.LibraryBooks,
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
                    label = stringResource(R.string.nav_snippets),
                    icon = if (state.destination == WorkspaceDestination.SNIPPETS) Icons.Filled.Palette else Icons.Outlined.Palette,
                    selected = state.destination == WorkspaceDestination.SNIPPETS,
                    testTag = "drawer_nav_snippets",
                    onClick = { onNavigate(WorkspaceDestination.SNIPPETS) }
                )
                DrawerNavItem(
                    label = stringResource(R.string.nav_health),
                    icon = if (state.destination == WorkspaceDestination.HEALTH) Icons.Filled.HealthAndSafety else Icons.Outlined.HealthAndSafety,
                    selected = state.destination == WorkspaceDestination.HEALTH,
                    badge = state.healthReport.totalActionableIssues.takeIf { it > 0 }?.toString(),
                    testTag = "drawer_nav_health",
                    onClick = { onNavigate(WorkspaceDestination.HEALTH) }
                )
                DrawerNavItem(
                    label = stringResource(R.string.nav_trash),
                    icon = if (state.destination == WorkspaceDestination.TRASH) Icons.Filled.DeleteOutline else Icons.Outlined.DeleteOutline,
                    selected = state.destination == WorkspaceDestination.TRASH,
                    badge = state.trashItems.size.takeIf { it > 0 }?.toString(),
                    testTag = "drawer_nav_trash",
                    onClick = { onNavigate(WorkspaceDestination.TRASH) }
                )
                DrawerNavItem(
                    label = stringResource(R.string.nav_copilot),
                    icon = if (state.destination == WorkspaceDestination.COPILOT) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                    selected = state.destination == WorkspaceDestination.COPILOT,
                    badge = if (state.copilot.config.isReadyToRun) null else "Key",
                    testTag = "drawer_nav_copilot",
                    onClick = { onNavigate(WorkspaceDestination.COPILOT) }
                )
                DrawerNavItem(
                    label = stringResource(R.string.nav_sync),
                    icon = if (state.destination == WorkspaceDestination.SYNC) Icons.Filled.Sync else Icons.Outlined.Sync,
                    selected = state.destination == WorkspaceDestination.SYNC,
                    testTag = "drawer_nav_sync",
                    onClick = { onNavigate(WorkspaceDestination.SYNC) }
                )
            }

            HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))

            // Sidebar Search Input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EspressoCard)
                    .padding(horizontal = 12.dp)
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
                            text = "Filter vault…",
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
                    .padding(start = 16.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "VAULT FILES",
                    style = MaterialTheme.typography.labelMedium,
                    color = UmberMuted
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

            // Collapsible Folder & Note Tree
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                // Root notes directly at top
                val rootNotes = groupedByFolder[""].orEmpty()
                items(rootNotes, key = { "root_${it.id}" }) { note ->
                    SidebarNoteRow(
                        note = note,
                        isActive = state.destination == WorkspaceDestination.EDITOR && state.activeNote?.id == note.id,
                        indentDp = 8,
                        onClick = { onSelectNote(note) }
                    )
                }

                // Folders
                val folders = groupedByFolder.keys.filter { it.isNotEmpty() }.sortedBy { it.lowercase() }
                folders.forEach { folder ->
                    val folderNotes = groupedByFolder[folder].orEmpty()
                    val isExpanded = expandedFolders[folder] ?: true
                    item(key = "folder_$folder") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expandedFolders[folder] = !isExpanded }
                                .padding(horizontal = 8.dp)
                                .testTag("sidebar_folder_${folder.replace('/', '_')}")
                        ) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = UmberMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isExpanded) Icons.Outlined.FolderOpen else Icons.Filled.Folder,
                                contentDescription = null,
                                tint = CopperSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = folder.substringAfterLast('/'),
                                style = MaterialTheme.typography.titleSmall,
                                color = ParchmentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = folderNotes.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = UmberMuted
                            )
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
                                        modifier = Modifier.padding(start = 42.dp, top = 4.dp, bottom = 8.dp)
                                    )
                                } else {
                                    folderNotes.forEach { note ->
                                        SidebarNoteRow(
                                            note = note,
                                            isActive = state.destination == WorkspaceDestination.EDITOR && state.activeNote?.id == note.id,
                                            indentDp = 28,
                                            onClick = { onSelectNote(note) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick tags at bottom of drawer
                if (state.tags.isNotEmpty() && state.searchQuery.isBlank()) {
                    item(key = "drawer_tags_header") {
                        Column(modifier = Modifier.padding(top = 12.dp, bottom = 16.dp, start = 8.dp, end = 8.dp)) {
                            HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(bottom = 10.dp))
                            Text(
                                text = "TOP TAGS",
                                style = MaterialTheme.typography.labelMedium,
                                color = UmberMuted,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                state.tags.take(3).forEach { tagCount ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(AmberContainer.copy(alpha = 0.7f))
                                            .clickable { onSelectTag(tagCount.tag) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "#${tagCount.tag}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AmberGlow,
                                            maxLines = 1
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
private fun SidebarNoteRow(
    note: NoteEntity,
    isActive: Boolean,
    indentDp: Int,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) AmberContainer.copy(alpha = 0.72f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = indentDp.dp, end = 10.dp)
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
    }
}
