package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.storage.FileTreeRow
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

internal const val MAX_VISUAL_TREE_DEPTH = 4
internal const val TREE_INDENT_STEP_DP = 12

private fun Modifier.treeDepthGuides(depth: Int, guideColor: Color): Modifier = this.drawBehind {
    val capped = depth.coerceAtMost(MAX_VISUAL_TREE_DEPTH)
    if (capped <= 0) return@drawBehind
    val stepPx = TREE_INDENT_STEP_DP.dp.toPx()
    val basePx = 12.dp.toPx()
    for (level in 0 until capped) {
        val x = basePx + level * stepPx
        drawLine(
            color = guideColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1.dp.toPx()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SidebarFolderRow(
    row: FileTreeRow.FolderRow,
    isDragging: Boolean,
    isDropHovered: Boolean,
    isDropBlocked: Boolean,
    isSelectMode: Boolean,
    selectionState: ToggleableState,
    isMenuOpen: Boolean,
    onBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit,
    onToggleExpand: () -> Unit,
    onToggleSelectSubtree: () -> Unit,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onNewNoteHere: () -> Unit,
    onNewSubfolder: () -> Unit,
    onMoveFolder: () -> Unit,
    onRenameFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    var handleOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val cappedDepth = row.depth.coerceAtMost(MAX_VISUAL_TREE_DEPTH)
    val startPadding = (6 + cappedDepth * TREE_INDENT_STEP_DP).dp
    val backgroundColor = when {
        isDropBlocked -> TerracottaError.copy(alpha = 0.14f)
        isDropHovered -> AmberContainer
        else -> Color.Transparent
    }
    val borderColor = when {
        isDropBlocked -> TerracottaError
        isDropHovered -> AmberPrimary
        else -> null
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .alpha(if (isDragging) 0.38f else 1f)
                .onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
                .clip(RoundedCornerShape(10.dp))
                .background(backgroundColor)
                .then(
                    if (borderColor != null) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(10.dp)
                        )
                    } else Modifier
                )
                .treeDepthGuides(row.depth, EspressoHairline.copy(alpha = 0.55f))
                .combinedClickable(
                    onClick = {
                        if (isSelectMode) {
                            if (row.descendantNoteIds.isNotEmpty()) onToggleSelectSubtree()
                        } else {
                            onToggleExpand()
                        }
                    },
                    onLongClick = {
                        if (!isSelectMode) onOpenMenu()
                    }
                )
                .padding(start = startPadding, end = 0.dp)
                .testTag("sidebar_folder_${row.path.replace('/', '_')}")
        ) {
            Icon(
                imageVector = if (row.isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = when {
                    isDropBlocked -> TerracottaError
                    isDropHovered -> AmberGlow
                    else -> UmberMuted
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = when {
                    isDropBlocked -> Icons.Filled.Block
                    row.isExpanded -> Icons.Outlined.FolderOpen
                    else -> Icons.Filled.Folder
                },
                contentDescription = null,
                tint = when {
                    isDropBlocked -> TerracottaError
                    isDropHovered -> AmberPrimary
                    else -> CopperSecondary
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = row.name,
                style = MaterialTheme.typography.titleSmall,
                color = when {
                    isDropBlocked -> TerracottaError
                    isDropHovered -> AmberGlow
                    else -> ParchmentPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = row.recursiveNoteCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isDropBlocked -> TerracottaError
                    isDropHovered -> AmberPrimary
                    else -> UmberMuted
                }
            )
            if (isSelectMode) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp)
                ) {
                    TriStateCheckbox(
                        state = selectionState,
                        onClick = if (row.descendantNoteIds.isNotEmpty()) onToggleSelectSubtree else null,
                        enabled = row.descendantNoteIds.isNotEmpty(),
                        colors = CheckboxDefaults.colors(
                            checkedColor = AmberPrimary,
                            uncheckedColor = UmberMuted,
                            checkmarkColor = OnAmber,
                            disabledUncheckedColor = UmberMuted.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.testTag("sidebar_folder_checkbox_${row.path.replace('/', '_')}")
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .onGloballyPositioned { handleOriginInRoot = it.positionInRoot() }
                        .semantics { contentDescription = "Drag folder ${row.name} to another folder" }
                        .pointerInput(row.path) {
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    onDragStart(handleOriginInRoot + startOffset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    onDragMove(handleOriginInRoot + change.position)
                                },
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel
                            )
                        }
                        .testTag("sidebar_folder_drag_handle_${row.path.replace('/', '_')}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = null,
                        tint = UmberMuted.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = onDismissMenu,
            containerColor = EspressoElevated
        ) {
            DropdownMenuItem(
                text = { Text("New note here", color = ParchmentPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.NoteAdd,
                        contentDescription = null,
                        tint = AmberPrimary
                    )
                },
                onClick = onNewNoteHere,
                modifier = Modifier.testTag("folder_menu_new_note")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.folder_menu_new_subfolder), color = ParchmentPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        tint = CopperSecondary
                    )
                },
                onClick = onNewSubfolder,
                modifier = Modifier.testTag("folder_menu_new_subfolder")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.folder_menu_move), color = ParchmentPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                        contentDescription = null,
                        tint = TaupeSecondary
                    )
                },
                onClick = onMoveFolder,
                modifier = Modifier.testTag("folder_menu_move")
            )
            DropdownMenuItem(
                text = { Text("Rename folder", color = ParchmentPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DriveFileRenameOutline,
                        contentDescription = null,
                        tint = TaupeSecondary
                    )
                },
                onClick = onRenameFolder,
                modifier = Modifier.testTag("folder_menu_rename")
            )
            DropdownMenuItem(
                text = { Text("Delete folder", color = TerracottaError) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = TerracottaError
                    )
                },
                onClick = onDeleteFolder,
                modifier = Modifier.testTag("folder_menu_delete")
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SidebarNoteRow(
    note: NoteEntity,
    depth: Int,
    isActive: Boolean,
    isDragging: Boolean,
    isSelectMode: Boolean,
    isSelected: Boolean,
    isMenuOpen: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onMoveToFolderRequest: () -> Unit,
    onDuplicateRequest: () -> Unit,
    onDeleteRequest: () -> Unit,
    onToggleSelect: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onClick: () -> Unit
) {
    var handleOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val cappedDepth = depth.coerceAtMost(MAX_VISUAL_TREE_DEPTH)
    val startPadding = (if (depth == 0) 8 else 14 + cappedDepth * TREE_INDENT_STEP_DP).dp
    val bgColor = when {
        isSelectMode && isSelected -> AmberContainer.copy(alpha = 0.85f)
        isActive -> AmberContainer.copy(alpha = 0.72f)
        else -> Color.Transparent
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .alpha(if (isDragging) 0.4f else 1f)
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .treeDepthGuides(depth, EspressoHairline.copy(alpha = 0.45f))
                .combinedClickable(
                    onClick = { if (isSelectMode) onToggleSelect() else onClick() },
                    onLongClick = { if (!isSelectMode) onOpenMenu() }
                )
                .padding(start = startPadding, end = 0.dp)
                .testTag("sidebar_note_${note.id}")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Article,
                contentDescription = null,
                tint = if (isActive || (isSelectMode && isSelected)) AmberPrimary else UmberMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = note.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isActive || (isSelectMode && isSelected)) AmberPrimary else ParchmentPrimary.copy(alpha = 0.88f),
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
            if (isSelectMode) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp)
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = AmberPrimary,
                            uncheckedColor = UmberMuted,
                            checkmarkColor = OnAmber
                        ),
                        modifier = Modifier.testTag("sidebar_note_checkbox_${note.id}")
                    )
                }
            } else {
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
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel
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
        }

        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = onDismissMenu,
            containerColor = EspressoElevated
        ) {
            DropdownMenuItem(
                text = { Text("Move to folder", color = ParchmentPrimary) },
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
                text = { Text(stringResource(R.string.note_menu_duplicate), color = ParchmentPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = CopperSecondary
                    )
                },
                onClick = onDuplicateRequest,
                modifier = Modifier.testTag("note_menu_duplicate")
            )
            DropdownMenuItem(
                text = { Text("Delete note", color = TerracottaError) },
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

@Composable
internal fun SidebarEmptyFolderHintRow(
    depth: Int
) {
    val cappedDepth = depth.coerceAtMost(MAX_VISUAL_TREE_DEPTH)
    Text(
        text = stringResource(R.string.empty_folder_label),
        style = MaterialTheme.typography.bodySmall,
        color = UmberMuted,
        modifier = Modifier
            .fillMaxWidth()
            .treeDepthGuides(depth, EspressoHairline.copy(alpha = 0.45f))
            .padding(start = (18 + cappedDepth * TREE_INDENT_STEP_DP).dp, top = 4.dp, bottom = 8.dp)
    )
}
