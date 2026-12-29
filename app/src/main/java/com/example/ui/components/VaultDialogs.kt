package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.parser.TemplateItem
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    confirmText: String,
    initialValue: String = "",
    secondaryLabel: String? = null,
    secondaryInitialValue: String = "",
    supportingNote: String? = null,
    templates: List<TemplateItem> = emptyList(),
    onConfirmWithTemplate: ((primary: String, secondary: String, template: TemplateItem?) -> Unit)? = null,
    onConfirm: (primary: String, secondary: String) -> Unit,
    onDismiss: () -> Unit
) {
    var primary by remember(initialValue) { mutableStateOf(initialValue) }
    var secondary by remember(secondaryInitialValue) { mutableStateOf(secondaryInitialValue) }
    var chosenTemplate by remember { mutableStateOf<TemplateItem?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AmberPrimary,
        unfocusedBorderColor = EspressoHairline,
        focusedLabelColor = AmberPrimary,
        unfocusedLabelColor = TaupeSecondary,
        focusedTextColor = ParchmentPrimary,
        unfocusedTextColor = ParchmentPrimary,
        cursorColor = AmberPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoCard,
        titleContentColor = ParchmentPrimary,
        textContentColor = TaupeSecondary,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = primary,
                    onValueChange = { primary = it },
                    label = { Text(label) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_primary_input")
                )
                if (secondaryLabel != null) {
                    OutlinedTextField(
                        value = secondary,
                        onValueChange = { secondary = it },
                        label = { Text(secondaryLabel) },
                        singleLine = true,
                        placeholder = { Text("e.g. Notes or Projects") },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_secondary_input")
                    )
                }
                if (templates.isNotEmpty() && onConfirmWithTemplate != null) {
                    Text(
                        text = "Template (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = TaupeSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = chosenTemplate == null,
                            onClick = { chosenTemplate = null },
                            label = { Text("Blank") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberContainer,
                                selectedLabelColor = AmberGlow,
                                containerColor = EspressoSidebar,
                                labelColor = TaupeSecondary
                            ),
                            border = null
                        )
                        templates.forEach { tpl ->
                            FilterChip(
                                selected = chosenTemplate?.id == tpl.id,
                                onClick = { chosenTemplate = tpl },
                                label = { Text(tpl.title) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberContainer,
                                    selectedLabelColor = AmberGlow,
                                    containerColor = EspressoSidebar,
                                    labelColor = TaupeSecondary
                                ),
                                border = null
                            )
                        }
                    }
                }
                if (supportingNote != null) {
                    Text(
                        text = supportingNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = TaupeSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (primary.isNotBlank()) {
                        if (onConfirmWithTemplate != null) {
                            onConfirmWithTemplate(primary.trim(), secondary.trim(), chosenTemplate)
                        } else {
                            onConfirm(primary.trim(), secondary.trim())
                        }
                    }
                },
                enabled = primary.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = OnAmber
                ),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoCard,
        titleContentColor = ParchmentPrimary,
        textContentColor = TaupeSecondary,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) TerracottaError else AmberPrimary,
                    contentColor = OnAmber
                ),
                modifier = Modifier.testTag("confirm_dialog_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}

@Composable
fun MoveNoteToFolderDialog(
    noteTitle: String,
    currentFolderPath: String,
    folders: List<String>,
    onSelectFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    MoveDestinationPickerDialog(
        title = "Move note",
        subtitle = "Choose a folder for \"$noteTitle\"",
        currentFolderPath = currentFolderPath,
        folders = folders,
        blockedSubtreePath = null,
        onSelectFolder = onSelectFolder,
        onDismiss = onDismiss
    )
}

@Composable
fun MoveDestinationPickerDialog(
    title: String,
    subtitle: String,
    currentFolderPath: String,
    folders: List<String>,
    blockedSubtreePath: String? = null,
    onSelectFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val entries = remember(folders, currentFolderPath, blockedSubtreePath) {
        com.example.data.storage.FolderTreeEngine.buildFolderPickerEntries(
            folders = folders,
            currentFolderPath = currentFolderPath,
            blockedSubtreePath = blockedSubtreePath
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoCard,
        titleContentColor = ParchmentPrimary,
        textContentColor = TaupeSecondary,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TaupeSecondary
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    items(entries, key = { it.path.ifEmpty { "__root__" } }) { entry ->
                        val cappedDepth = entry.depth.coerceAtMost(4)
                        val startPadding = (10 + cappedDepth * 14).dp
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !entry.isBlocked) {
                                    onSelectFolder(entry.path)
                                }
                                .padding(start = startPadding, end = 10.dp)
                                .testTag(
                                    if (entry.path.isEmpty()) "move_target_root"
                                    else "move_target_${entry.path.replace('/', '_')}"
                                )
                        ) {
                            Icon(
                                imageVector = if (entry.path.isEmpty()) Icons.Outlined.Home else Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = when {
                                    entry.isBlocked -> TaupeSecondary.copy(alpha = 0.35f)
                                    entry.isCurrent -> AmberPrimary
                                    else -> CopperSecondary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        entry.isBlocked -> TaupeSecondary.copy(alpha = 0.45f)
                                        entry.isCurrent -> AmberPrimary
                                        else -> ParchmentPrimary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.isBlocked) {
                                    Text(
                                        text = "Can't move into itself",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TaupeSecondary.copy(alpha = 0.45f),
                                        maxLines = 1
                                    )
                                }
                            }
                            if (entry.isCurrent && !entry.isBlocked) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Current folder",
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}

@Composable
fun DeleteFolderChoiceDialog(
    folderPath: String,
    noteCount: Int,
    onMoveNotesToTrash: () -> Unit,
    onKeepNotesInRoot: () -> Unit,
    onDismiss: () -> Unit
) {
    val displayName = folderPath.substringAfterLast('/')
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoCard,
        titleContentColor = ParchmentPrimary,
        textContentColor = TaupeSecondary,
        title = {
            Text(
                text = "Delete \"$displayName\"?",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (noteCount == 1) {
                        "This folder contains 1 note. What would you like to do with it?"
                    } else {
                        "This folder contains $noteCount notes. What would you like to do with them?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TaupeSecondary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onMoveNotesToTrash,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TerracottaError,
                            contentColor = OnAmber
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_folder_move_to_trash")
                    ) {
                        Text(
                            text = if (noteCount == 1) "Move 1 note to Trash" else "Move $noteCount notes to Trash",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onKeepNotesInRoot,
                        border = androidx.compose.foundation.BorderStroke(1.dp, EspressoHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_folder_keep_in_root")
                    ) {
                        Text(
                            text = "Keep notes in root",
                            color = ParchmentPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}
