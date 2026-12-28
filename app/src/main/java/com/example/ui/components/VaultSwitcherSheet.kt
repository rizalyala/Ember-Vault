package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.storage.VaultImportState
import com.example.data.storage.VaultProfile
import com.example.data.storage.VaultStorageMode
import com.example.ui.theme.EmberTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultSwitcherSheet(
    vaults: List<VaultProfile>,
    activeVaultId: String?,
    onSelectVault: (String) -> Unit,
    onNewVaultClick: () -> Unit,
    onImportObsidianClick: () -> Unit,
    onManageVaultsClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sortedVaults = remember(vaults, activeVaultId) {
        vaults.sortedWith(
            compareByDescending<VaultProfile> { it.id == activeVaultId }
                .thenByDescending { it.lastOpenedAt }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.elevated,
        contentColor = palette.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.vault_switcher_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${vaults.size} vault${if (vaults.size == 1) "" else "s"} on this device",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted
                    )
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onManageVaultsClick()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_switcher_manage_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.vault_action_manage),
                        color = palette.primaryInk,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sortedVaults, key = { it.id }) { profile ->
                    val isActive = profile.id == activeVaultId
                    Surface(
                        onClick = {
                            onDismiss()
                            onSelectVault(profile.id)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isActive) palette.primaryContainer.copy(alpha = 0.7f) else palette.card.copy(alpha = 0.65f),
                        border = BorderStroke(
                            width = if (isActive) 1.dp else 0.75.dp,
                            color = if (isActive) palette.primary.copy(alpha = 0.55f) else palette.hairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .testTag("vault_switcher_item_${profile.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            VaultMonogramAvatar(
                                initials = profile.initials(),
                                isActive = isActive,
                                isLinked = profile.isLinked
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isActive) palette.primaryInk else palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    VaultStorageChip(isLinked = profile.isLinked)
                                    Text(
                                        text = "${profile.noteCount} note${if (profile.noteCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkMuted
                                    )
                                }
                            }
                            if (isActive) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(palette.primary)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = stringResource(R.string.vault_active_cd),
                                        tint = palette.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(
                color = palette.hairline,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onNewVaultClick()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_switcher_new_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.vault_action_new),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onImportObsidianClick()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.outlineStrong),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_switcher_import_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DriveFolderUpload,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.vault_action_import),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun VaultMonogramAvatar(
    initials: String,
    isActive: Boolean,
    isLinked: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isActive -> palette.primary
                    isLinked -> palette.secondaryContainer
                    else -> palette.card
                }
            )
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = when {
                isActive -> palette.onPrimary
                isLinked -> palette.secondary
                else -> palette.inkPrimary
            }
        )
    }
}

@Composable
fun VaultStorageChip(
    isLinked: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isLinked) palette.successContainer else palette.card,
        border = BorderStroke(0.5.dp, if (isLinked) palette.success.copy(alpha = 0.35f) else palette.hairline),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = if (isLinked) Icons.Outlined.Sync else Icons.Outlined.Lock,
                contentDescription = null,
                tint = if (isLinked) palette.success else palette.inkSecondary,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = stringResource(if (isLinked) R.string.vault_storage_synced else R.string.vault_storage_private),
                style = MaterialTheme.typography.labelSmall,
                color = if (isLinked) palette.primaryInk else palette.inkSecondary
            )
        }
    }
}

@Composable
fun CreateVaultDialog(
    selectedFolderUri: Uri?,
    selectedFolderName: String?,
    onPickFolder: () -> Unit,
    onCreate: (name: String, mode: VaultStorageMode, seedStarterNotes: Boolean, folderUri: Uri?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    var name by remember { mutableStateOf("") }
    var storageMode by remember(selectedFolderUri) {
        mutableStateOf(if (selectedFolderUri != null) VaultStorageMode.LINKED_FOLDER else VaultStorageMode.PRIVATE)
    }
    var seedStarter by remember { mutableStateOf(true) }

    val canCreate = name.trim().isNotEmpty() &&
        (storageMode == VaultStorageMode.PRIVATE || selectedFolderUri != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.elevated,
        titleContentColor = palette.inkPrimary,
        textContentColor = palette.inkPrimary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.vault_create_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.vault_name_label)) },
                    placeholder = { Text(stringResource(R.string.vault_name_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_vault_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.vault_storage_heading),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkSecondary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        VaultModeOptionCard(
                            title = stringResource(R.string.vault_storage_private),
                            subtitle = stringResource(R.string.vault_storage_private_desc),
                            selected = storageMode == VaultStorageMode.PRIVATE,
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (storageMode == VaultStorageMode.PRIVATE) palette.primaryInk else palette.inkSecondary
                                )
                            },
                            onClick = { storageMode = VaultStorageMode.PRIVATE },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_vault_mode_private")
                        )
                        VaultModeOptionCard(
                            title = stringResource(R.string.vault_storage_device),
                            subtitle = stringResource(R.string.vault_storage_device_desc),
                            selected = storageMode == VaultStorageMode.LINKED_FOLDER,
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (storageMode == VaultStorageMode.LINKED_FOLDER) palette.primaryInk else palette.inkSecondary
                                )
                            },
                            onClick = { storageMode = VaultStorageMode.LINKED_FOLDER },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_vault_mode_linked")
                        )
                    }
                }

                if (storageMode == VaultStorageMode.LINKED_FOLDER) {
                    Surface(
                        onClick = onPickFolder,
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedFolderUri != null) palette.successContainer.copy(alpha = 0.65f) else palette.card,
                        border = BorderStroke(
                            1.dp,
                            if (selectedFolderUri != null) palette.success.copy(alpha = 0.45f) else palette.outlineStrong
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("create_vault_pick_folder_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedFolderUri != null) Icons.Outlined.CloudDone else Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = if (selectedFolderUri != null) palette.success else palette.inkSecondary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedFolderName ?: stringResource(R.string.vault_pick_folder_prompt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (selectedFolderUri != null) {
                                        stringResource(R.string.vault_tap_to_change_folder)
                                    } else {
                                        stringResource(R.string.vault_saf_permission_hint)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkMuted
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.vault_seed_starter_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = stringResource(R.string.vault_seed_starter_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = seedStarter,
                        onCheckedChange = { seedStarter = it },
                        modifier = Modifier.testTag("create_vault_seed_switch")
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), color = palette.inkSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, storageMode, seedStarter, selectedFolderUri) },
                enabled = canCreate,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("create_vault_confirm_button")
            ) {
                Text(stringResource(R.string.vault_create_confirm))
            }
        }
    )
}

@Composable
private fun VaultModeOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.primaryContainer else palette.card.copy(alpha = 0.7f),
        border = BorderStroke(
            width = if (selected) 1.25.dp else 0.75.dp,
            color = if (selected) palette.primary else palette.hairline
        ),
        modifier = modifier.defaultMinSize(minHeight = 68.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            icon()
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) palette.primaryInk else palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObsidianImportPreviewDialog(
    state: VaultImportState,
    onConfirmImport: (vaultName: String, linkAndSync: Boolean) -> Unit,
    onOpenExistingVault: (vaultId: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (state is VaultImportState.Idle) return
    val palette = EmberTheme.palette

    when (state) {
        is VaultImportState.Scanning -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = palette.elevated,
                shape = RoundedCornerShape(24.dp),
                title = { Text(stringResource(R.string.vault_import_scanning_title)) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(color = palette.primary, modifier = Modifier.size(28.dp))
                        Text(
                            text = "Scanning \"${state.folderName}\" for notes, folders, and .obsidian CSS snippets…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                },
                confirmButton = {}
            )
        }

        is VaultImportState.Importing -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = palette.elevated,
                shape = RoundedCornerShape(24.dp),
                title = { Text(stringResource(R.string.vault_import_progress_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LinearProgressIndicator(
                            color = palette.primary,
                            trackColor = palette.card,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Text(
                            text = state.statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                },
                confirmButton = {}
            )
        }

        is VaultImportState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = palette.elevated,
                shape = RoundedCornerShape(24.dp),
                icon = {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = palette.error)
                },
                title = { Text(stringResource(R.string.vault_import_error_title)) },
                text = {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }

        is VaultImportState.ReadyToConfirm -> {
            val preview = state.preview
            var vaultName by remember(preview.treeUri) { mutableStateOf(preview.suggestedName) }
            var linkAndSync by remember(preview.treeUri) { mutableStateOf(true) }

            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = palette.elevated,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = stringResource(R.string.vault_import_preview_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (preview.duplicateExistingVaultId != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.warningContainer,
                                border = BorderStroke(0.75.dp, palette.warning.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = palette.warning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Already connected as \"${preview.duplicateExistingVaultName}\"",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = stringResource(R.string.vault_import_duplicate_hint),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenExistingVault(preview.duplicateExistingVaultId)
                                        },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.vault_action_open), color = palette.primaryInk)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = vaultName,
                            onValueChange = { vaultName = it },
                            label = { Text(stringResource(R.string.vault_name_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_vault_name_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ImportStatBadge(
                                icon = Icons.Outlined.Description,
                                label = "${preview.markdownCount} note${if (preview.markdownCount == 1) "" else "s"}"
                            )
                            ImportStatBadge(
                                icon = Icons.Outlined.Folder,
                                label = "${preview.folderCount} folder${if (preview.folderCount == 1) "" else "s"}"
                            )
                            ImportStatBadge(
                                icon = Icons.Outlined.Code,
                                label = "${preview.cssSnippetFiles.size} CSS snippet${if (preview.cssSnippetFiles.size == 1) "" else "s"}"
                            )
                        }

                        if (preview.cssSnippetFiles.isNotEmpty()) {
                            val enabledMatches = preview.cssSnippetFiles.count { file ->
                                val stem = file.removeSuffix(".css").removeSuffix(".CSS")
                                preview.enabledSnippetNames.any {
                                    it.equals(stem, ignoreCase = true) || it.equals(file, ignoreCase = true)
                                }
                            }
                            Text(
                                text = "From .obsidian/snippets: ${preview.cssSnippetFiles.take(3).joinToString(", ")}" +
                                    (if (preview.cssSnippetFiles.size > 3) " +${preview.cssSnippetFiles.size - 3} more" else "") +
                                    " ($enabledMatches enabled)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            VaultModeOptionCard(
                                title = stringResource(R.string.vault_import_mode_link),
                                subtitle = stringResource(R.string.vault_import_mode_link_desc),
                                selected = linkAndSync,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Sync,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (linkAndSync) palette.primaryInk else palette.inkSecondary
                                    )
                                },
                                onClick = { linkAndSync = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_vault_mode_link")
                            )
                            VaultModeOptionCard(
                                title = stringResource(R.string.vault_import_mode_copy),
                                subtitle = stringResource(R.string.vault_import_mode_copy_desc),
                                selected = !linkAndSync,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (!linkAndSync) palette.primaryInk else palette.inkSecondary
                                    )
                                },
                                onClick = { linkAndSync = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_vault_mode_copy")
                            )
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel), color = palette.inkSecondary)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirmImport(vaultName, linkAndSync) },
                        enabled = vaultName.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("import_vault_confirm_button")
                    ) {
                        Text(stringResource(R.string.vault_import_confirm))
                    }
                }
            )
        }

        VaultImportState.Idle -> Unit
    }
}

@Composable
private fun ImportStatBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    val palette = EmberTheme.palette
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = palette.card,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = palette.inkPrimary
            )
        }
    }
}

@Composable
fun RenameVaultDialog(
    profile: VaultProfile,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    var text by remember(profile.id) { mutableStateOf(profile.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.elevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.vault_rename_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.vault_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_vault_input")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.action_cancel), color = palette.inkSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = { onRename(text) },
                enabled = text.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("rename_vault_confirm_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    )
}

@Composable
fun DeleteVaultConfirmDialog(
    profile: VaultProfile,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    val isLinked = profile.isLinked

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.elevated,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = if (isLinked) Icons.Outlined.FolderOpen else Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = if (isLinked) palette.warning else palette.error
            )
        },
        title = {
            Text(
                text = if (isLinked) "Remove \"${profile.name}\"?" else "Delete \"${profile.name}\"?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = if (isLinked) {
                    "This removes the vault shortcut and app index. Your original Markdown files in \"${profile.syncDisplayName ?: "your device folder"}\" will stay untouched."
                } else {
                    "This permanently deletes this app-private vault, its ${profile.noteCount} note${if (profile.noteCount == 1) "" else "s"}, Trash, version snapshots, and CSS snippets from this device."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.action_cancel), color = palette.inkSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLinked) palette.primary else palette.error,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("delete_vault_confirm_button")
            ) {
                Text(if (isLinked) stringResource(R.string.vault_action_remove) else stringResource(R.string.vault_action_delete))
            }
        }
    )
}
